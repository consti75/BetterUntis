package com.sapuseven.untis.feature.notifications.lateness

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.lateness.TeacherLateness
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessCalculator
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.notifications.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MEGA Untis: fragt zu Beginn einer Stunde per Benachrichtigung „Ist die Lehrkraft schon da?“.
 * Ein Tipp auf „Jetzt da“ speichert, wie viele Minuten nach Stundenbeginn sie gekommen ist.
 *
 * Bei jeder Stunde (Einstellung „Bei jeder Stunde nachfragen“) oder nur für Lehrkräfte,
 * die man in den Einstellungen oder in den Stunden-Details ausgewählt hat.
 * Ausfälle, ausgeblendete Fächer und die zweite Hälfte einer Doppelstunde werden übersprungen.
 */
@Singleton
class TeacherLatenessPromptEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val timetableRepository: TimetableRepository,
	private val repository: TeacherLatenessRepository,
) {
	companion object {
		private const val TAG = "TeacherLateness"
		const val CHANNEL = "mega_teacher_lateness"
		const val ACTION_PROMPT = "com.sapuseven.untis.TEACHER_LATENESS_PROMPT"
		const val ACTION_ARRIVED = "com.sapuseven.untis.TEACHER_LATENESS_ARRIVED"
		const val ACTION_SKIP = "com.sapuseven.untis.TEACHER_LATENESS_SKIP"
		const val EXTRA_USER = "userId"
		const val EXTRA_PERIOD = "periodId"
		private const val REQUEST_BASE = 7_700_000
		private const val NOTIFICATION_BASE = 7_800_000
		private const val DAYS_AHEAD = 7
	}

	@Serializable
	private data class Teacher(val id: Long, val name: String)

	@Serializable
	private data class Prompt(
		val periodId: Long,
		val start: String,
		val end: String,
		val subject: String,
		val teachers: List<Teacher>,
	)

	@Serializable
	private data class Stored(
		val next: Prompt? = null,
		val active: Prompt? = null,
	)

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val zone get() = TimeZone.currentSystemDefault()
	private val dir get() = File(context.filesDir, "teacher_lateness_prompt").apply { mkdirs() }
	private fun file(userId: Long) = File(dir, "$userId.json")

	fun setupChannel() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val nm = context.getSystemService(NotificationManager::class.java) ?: return
		// Leise: man sitzt dabei im Unterricht
		val channel = NotificationChannel(
			CHANNEL,
			context.getString(R.string.feature_notifications_mega_lateness_channel),
			NotificationManager.IMPORTANCE_DEFAULT
		).apply {
			description = context.getString(R.string.feature_notifications_mega_lateness_channel_desc)
			setSound(null, null)
			enableVibration(false)
		}
		nm.createNotificationChannel(channel)
	}

	/** Nachfragen aller Profile neu planen */
	suspend fun rescheduleAll(loadTimeoutMillis: Long = 10_000) {
		val users = userRepository.observeAllUsers().first()
		val ids = users.map { it.id }.toSet()
		dir.listFiles()?.forEach { f ->
			val id = f.nameWithoutExtension.toLongOrNull() ?: return@forEach
			if (id !in ids) {
				cancelAlarm(id)
				f.delete()
			}
		}
		users.forEach { user ->
			runCatching { reschedule(user, loadTimeoutMillis) }
				.onFailure { Log.w(TAG, "Nachfragen für Profil ${user.id} konnten nicht geplant werden", it) }
		}
	}

	suspend fun reschedule(userId: Long, loadTimeoutMillis: Long = 10_000) {
		val user = userRepository.observeAllUsers().first().firstOrNull { it.id == userId } ?: return
		reschedule(user, loadTimeoutMillis)
	}

	private suspend fun reschedule(user: User, loadTimeoutMillis: Long) = mutex.withLock {
		val data = repository.observe(user.id).first()
		val settings = userSettingsDataSource.getSettings(user.id).first()
		val askAll = settings.teacherLatenessAskAll
		val element = user.element
		val stored = read(user.id)
		if ((!askAll && data.askTeachers.isEmpty()) || user.isAnonymous || element == null) {
			cancelAlarm(user.id)
			write(user.id, stored.copy(next = null))
			return@withLock
		}
		val now = Clock.System.now().toLocalDateTime(zone)
		val params = TimetableRepository.TimetableParams(
			elementId = element.id,
			elementType = element.type,
			startDate = now.date,
			endDate = now.date.plus(DatePeriod(days = DAYS_AHEAD)),
		)
		val periods = withTimeoutOrNull(loadTimeoutMillis) {
			runCatching { timetableRepository.getTimetable(user, params, FromCache.IF_FAILED).firstOrNull() }.getOrNull()
		}?.periods ?: runCatching { timetableRepository.getTimetable(user, params, FromCache.ONLY).firstOrNull() }.getOrNull()?.periods
		if (periods == null) {
			Log.w(TAG, "Kein Stundenplan für Profil ${user.id}; Nachfragen bleiben unverändert")
			return@withLock
		}
		val hidden = settings.hiddenSubjectsList
		val recorded = data.entries.map { it.periodId }.toSet()
		val next = TeacherLatenessCalculator.nextPrompt(
			periods.filter { it.id !in recorded }, now, data.askTeachers, hidden, zone, askAll
		)
		if (next == null) {
			cancelAlarm(user.id)
			write(user.id, stored.copy(next = null))
			return@withLock
		}
		val prompt = next.toPrompt(data.askTeachers)
		setAlarm(user.id, next.startDateTime.toInstant(zone).toEpochMilliseconds())
		write(user.id, stored.copy(next = prompt))
		Log.i(TAG, "Profil ${user.id}: nächste Nachfrage um ${next.startDateTime}")
	}

	/** Stunde beginnt: Benachrichtigung zeigen, danach die nächste Stunde planen */
	suspend fun onPrompt(userId: Long) {
		val prompt = mutex.withLock {
			val stored = read(userId)
			val prompt = stored.next ?: return@withLock null
			write(userId, Stored(next = null, active = prompt))
			prompt
		}
		if (prompt != null) showPrompt(userId, prompt)
		reschedule(userId, loadTimeoutMillis = 6_000)
	}

	/** „Jetzt da“: Minuten seit Stundenbeginn speichern */
	suspend fun onArrived(userId: Long, periodId: Long) {
		val prompt = mutex.withLock {
			val stored = read(userId)
			stored.active?.takeIf { it.periodId == periodId }?.also { write(userId, stored.copy(active = null)) }
		} ?: return cancelNotification(userId)
		val start = LocalDateTime.parse(prompt.start)
		val end = LocalDateTime.parse(prompt.end)
		val now = Clock.System.now().toLocalDateTime(zone)
		val minutes = TeacherLatenessCalculator.minutesLate(start, end, now, zone)
		if (minutes == null) {
			cancelNotification(userId)
			return
		}
		repository.record(userId, prompt.teachers.map {
			TeacherLateness(periodId, it.id, it.name, prompt.subject, start, minutes)
		})
		val average = repository.observe(userId).first().let { data ->
			TeacherLatenessCalculator.statsFor(data.entries, prompt.teachers.first().id)?.averageRounded
		}
		showSaved(userId, minutes, average)
	}

	fun onSkip(userId: Long) {
		cancelNotification(userId)
		runCatching { write(userId, read(userId).copy(active = null)) }
	}

	private fun Period.toPrompt(ask: Set<Long>): Prompt {
		val teachers = TeacherLatenessCalculator.activeTeachers(this)
		return Prompt(
			periodId = id,
			start = startDateTime.toString(),
			end = endDateTime.toString(),
			subject = TeacherLatenessCalculator.subjectName(this),
			// erst die Lehrkräfte, nach denen gefragt werden soll
			teachers = teachers.sortedByDescending { it.id in ask }
				.map { Teacher(it.id, TeacherLatenessCalculator.teacherName(it)) },
		)
	}

	private fun canNotify(): Boolean =
		Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
				ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

	private fun showPrompt(userId: Long, prompt: Prompt) {
		if (!canNotify()) return
		setupChannel()
		val startMillis = LocalDateTime.parse(prompt.start).toInstant(zone).toEpochMilliseconds()
		val endMillis = LocalDateTime.parse(prompt.end).toInstant(zone).toEpochMilliseconds()
		val names = prompt.teachers.joinToString(", ") { it.name }
		val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(startMillis))
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(context.getString(R.string.feature_notifications_mega_lateness_title, names))
			.setContentText(
				context.getString(
					R.string.feature_notifications_mega_lateness_text,
					prompt.subject.ifBlank { time }, time
				)
			)
			.setCategory(NotificationCompat.CATEGORY_REMINDER)
			.setPriority(NotificationCompat.PRIORITY_DEFAULT)
			.setSilent(true)
			.setOnlyAlertOnce(true)
			// Uhr in der Benachrichtigung: Minuten seit Stundenbeginn
			.setWhen(startMillis)
			.setShowWhen(true)
			.setUsesChronometer(true)
			.setTimeoutAfter((endMillis - System.currentTimeMillis()).coerceAtLeast(60_000L))
			.setContentIntent(openApp())
			.addAction(0, context.getString(R.string.feature_notifications_mega_lateness_arrived), action(ACTION_ARRIVED, userId, prompt.periodId))
			.addAction(0, context.getString(R.string.feature_notifications_mega_lateness_skip), action(ACTION_SKIP, userId, prompt.periodId))
			.setDeleteIntent(action(ACTION_SKIP, userId, prompt.periodId))
			.build()
		runCatching { NotificationManagerCompat.from(context).notify(notificationId(userId), notification) }
	}

	private fun showSaved(userId: Long, minutes: Int, average: Int?) {
		if (!canNotify()) return
		val text = if (minutes == 0) context.getString(R.string.feature_notifications_mega_lateness_saved_on_time)
		else context.resources.getQuantityString(R.plurals.feature_notifications_mega_lateness_saved, minutes, minutes)
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(text)
			.apply {
				average?.let { setContentText(context.getString(R.string.feature_notifications_mega_lateness_average, it)) }
			}
			.setSilent(true)
			.setAutoCancel(true)
			.setTimeoutAfter(15_000L)
			.setContentIntent(openApp())
			.build()
		runCatching { NotificationManagerCompat.from(context).notify(notificationId(userId), notification) }
	}

	private fun cancelNotification(userId: Long) {
		NotificationManagerCompat.from(context).cancel(notificationId(userId))
	}

	private fun notificationId(userId: Long) = NOTIFICATION_BASE + (userId % 99_999).toInt()

	private fun openApp(): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
		PendingIntent.getActivity(context, REQUEST_BASE + 199_999, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	}

	private fun action(action: String, userId: Long, periodId: Long): PendingIntent = PendingIntent.getBroadcast(
		context,
		REQUEST_BASE + (if (action == ACTION_ARRIVED) 100_000 else 200_000) + (userId % 99_999).toInt(),
		Intent(context, TeacherLatenessPromptReceiver::class.java)
			.setAction(action)
			.putExtra(EXTRA_USER, userId)
			.putExtra(EXTRA_PERIOD, periodId),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	private fun alarmIntent(userId: Long): PendingIntent = PendingIntent.getBroadcast(
		context,
		REQUEST_BASE + (userId % 99_999).toInt(),
		Intent(context, TeacherLatenessPromptReceiver::class.java).setAction(ACTION_PROMPT).putExtra(EXTRA_USER, userId),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	private fun setAlarm(userId: Long, millis: Long) {
		val am = context.getSystemService(AlarmManager::class.java) ?: return
		try {
			if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms())
				am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent(userId))
			else
				am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent(userId))
		} catch (e: SecurityException) {
			am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent(userId))
		}
	}

	private fun cancelAlarm(userId: Long) {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(userId))
	}

	private fun read(userId: Long): Stored = file(userId).takeIf { it.exists() }?.let {
		runCatching { json.decodeFromString(Stored.serializer(), it.readText()) }.getOrNull()
	} ?: Stored()

	private fun write(userId: Long, stored: Stored) {
		if (stored.next == null && stored.active == null) {
			file(userId).delete()
			return
		}
		val tmp = File(dir, "$userId.json.tmp")
		tmp.writeText(json.encodeToString(Stored.serializer(), stored))
		tmp.renameTo(file(userId))
	}
}
