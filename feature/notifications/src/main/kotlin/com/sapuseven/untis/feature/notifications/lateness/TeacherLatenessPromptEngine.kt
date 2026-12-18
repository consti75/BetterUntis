package com.sapuseven.untis.feature.notifications.lateness

import com.sapuseven.untis.core.ui.utils.AppLanguage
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
import com.sapuseven.untis.core.model.wear.WearLatenessDone
import com.sapuseven.untis.core.model.wear.WearLatenessPrompt
import com.sapuseven.untis.feature.notifications.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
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
 *
 * Ist eine Uhr mit MEGA Untis verbunden, zeigt die Uhr-App die Nachfrage selbst (mit kurzem
 * Vibrieren); die Antwort von der Uhr wird hier gespeichert. Die Handy-Benachrichtigung bleibt
 * dann auf dem Handy, damit sie nicht doppelt auf der Uhr erscheint.
 */
@Singleton
class TeacherLatenessPromptEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val timetableRepository: TimetableRepository,
	private val repository: TeacherLatenessRepository,
	private val watch: TeacherLatenessWatch,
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
		private const val WATCH_TIMEOUT = 5_000L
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
			AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_channel),
			NotificationManager.IMPORTANCE_DEFAULT
		).apply {
			description = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_channel_desc)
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
		if (!settings.teacherLatenessEnabled || (!askAll && data.askTeachers.isEmpty()) || user.isAnonymous || element == null) {
			cancelAlarm(user.id)
			if (!settings.teacherLatenessEnabled) cancelNotification(user.id)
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
		coroutineScope {
			// Nächste Stunde planen, während die Uhr gefragt wird (ein Empfänger hat nur wenige Sekunden)
			val next = async { reschedule(userId, loadTimeoutMillis = 6_000) }
			if (prompt != null && canNotify()) {
				val onWatch = sendToWatch(userId, prompt)
				showPrompt(userId, prompt, localOnly = onWatch)
			}
			next.await()
		}
	}

	/** Die Uhr kann die Nachfrage nicht zeigen → Handy-Benachrichtigung doch auf die Uhr spiegeln */
	fun onWatchCannotShow(userId: Long, periodId: Long) {
		val prompt = runCatching { read(userId).active }.getOrNull()?.takeIf { it.periodId == periodId } ?: return
		showPrompt(userId, prompt, localOnly = false)
	}

	/**
	 * „Jetzt da“: Minuten seit Stundenbeginn speichern.
	 * [atMillis] = Zeitpunkt des Tippens (von der Uhr); sonst jetzt.
	 */
	suspend fun onArrived(userId: Long, periodId: Long, atMillis: Long? = null) {
		var otherActive = false
		val prompt = mutex.withLock {
			val stored = read(userId)
			otherActive = stored.active != null && stored.active.periodId != periodId
			stored.active?.takeIf { it.periodId == periodId }?.also { write(userId, stored.copy(active = null)) }
		}
		if (prompt == null) {
			// Schon beantwortet; eine neuere Nachfrage bleibt stehen
			if (!otherActive) cancelNotification(userId)
			sendDoneToWatch(WearLatenessDone(userId, periodId, saved = false))
			return
		}
		val start = LocalDateTime.parse(prompt.start)
		val end = LocalDateTime.parse(prompt.end)
		val now = (atMillis?.let { Instant.fromEpochMilliseconds(it) } ?: Clock.System.now()).toLocalDateTime(zone)
		val minutes = TeacherLatenessCalculator.minutesLate(start, end, now, zone)
		if (minutes == null) {
			cancelNotification(userId)
			sendDoneToWatch(WearLatenessDone(userId, periodId, saved = false))
			return
		}
		repository.record(userId, prompt.teachers.map {
			TeacherLateness(periodId, it.id, it.name, prompt.subject, start, minutes)
		})
		val average = repository.observe(userId).first().let { data ->
			TeacherLatenessCalculator.statsFor(data.entries, prompt.teachers.first().id)?.averageRounded
		}
		val title = savedText(minutes)
		val text = average?.let { AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_average, it) }.orEmpty()
		val onWatch = sendDoneToWatch(WearLatenessDone(userId, periodId, saved = true, title = title, text = text))
		showSaved(userId, title, text, localOnly = onWatch)
	}

	/** „Nicht erfassen“ oder weggewischt. [periodId] = zu welcher Stunde (null = die aktuelle) */
	suspend fun onSkip(userId: Long, periodId: Long? = null) {
		val active = runCatching { read(userId).active }.getOrNull()
		// Eine neuere Nachfrage nicht wegen einer alten Antwort entfernen
		if (periodId != null && active != null && active.periodId != periodId) return
		cancelNotification(userId)
		runCatching { write(userId, read(userId).copy(active = null)) }
		sendDoneToWatch(WearLatenessDone(userId, periodId ?: active?.periodId ?: -1, saved = false))
	}

	private suspend fun sendToWatch(userId: Long, prompt: Prompt): Boolean {
		val startMillis = LocalDateTime.parse(prompt.start).toInstant(zone).toEpochMilliseconds()
		val endMillis = LocalDateTime.parse(prompt.end).toInstant(zone).toEpochMilliseconds()
		val message = WearLatenessPrompt(
			userId = userId,
			periodId = prompt.periodId,
			startMillis = startMillis,
			endMillis = endMillis,
			title = promptTitle(prompt),
			text = promptText(prompt, startMillis),
			arrivedLabel = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_arrived),
			skipLabel = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_skip),
			savingText = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_saving),
		)
		return runCatching { withTimeoutOrNull(WATCH_TIMEOUT) { watch.sendPrompt(message) } }.getOrNull() == true
	}

	private suspend fun sendDoneToWatch(done: WearLatenessDone): Boolean =
		runCatching { withTimeoutOrNull(WATCH_TIMEOUT) { watch.sendDone(done) } }.getOrNull() == true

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

	private fun promptTitle(prompt: Prompt): String =
		AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_title, prompt.teachers.joinToString(", ") { it.name })

	private fun promptText(prompt: Prompt, startMillis: Long): String {
		val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(startMillis))
		return AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_text, prompt.subject.ifBlank { time }, time)
	}

	private fun savedText(minutes: Int): String =
		if (minutes == 0) AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_saved_on_time)
		else AppLanguage.localized(context).resources.getQuantityString(R.plurals.feature_notifications_mega_lateness_saved, minutes, minutes)

	/** [localOnly] = nicht auf die Uhr spiegeln (die Uhr-App zeigt die Nachfrage selbst) */
	private fun showPrompt(userId: Long, prompt: Prompt, localOnly: Boolean) {
		if (!canNotify()) return
		setupChannel()
		val startMillis = LocalDateTime.parse(prompt.start).toInstant(zone).toEpochMilliseconds()
		val endMillis = LocalDateTime.parse(prompt.end).toInstant(zone).toEpochMilliseconds()
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(promptTitle(prompt))
			.setContentText(promptText(prompt, startMillis))
			.setLocalOnly(localOnly)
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
			.addAction(0, AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_arrived), action(ACTION_ARRIVED, userId, prompt.periodId))
			.addAction(0, AppLanguage.localized(context).getString(R.string.feature_notifications_mega_lateness_skip), action(ACTION_SKIP, userId, prompt.periodId))
			.setDeleteIntent(action(ACTION_SKIP, userId, prompt.periodId))
			.build()
		runCatching { NotificationManagerCompat.from(context).notify(notificationId(userId), notification) }
	}

	private fun showSaved(userId: Long, title: String, text: String, localOnly: Boolean) {
		if (!canNotify()) return
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(title)
			.apply { if (text.isNotEmpty()) setContentText(text) }
			.setLocalOnly(localOnly)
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
