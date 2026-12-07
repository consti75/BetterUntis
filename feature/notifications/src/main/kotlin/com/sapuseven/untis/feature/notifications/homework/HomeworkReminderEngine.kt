package com.sapuseven.untis.feature.notifications.homework

import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.homework.ReminderTime
import com.sapuseven.untis.core.domain.infocenter.GetHomeworkUseCase
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.notifications.R
import com.sapuseven.untis.feature.notifications.changes.ChangeNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours

/**
 * Erinnerungen an Hausaufgaben.
 *
 * Ablauf: Hausaufgaben laden und als Datei merken → nächsten Zeitpunkt berechnen →
 * Wecker (AlarmManager) stellen → beim Wecken fällige Erinnerungen anzeigen und neu planen.
 * Spätestens alle 6 Stunden wird neu geladen, damit neue Hausaufgaben nicht verpasst werden.
 */
@Singleton
class HomeworkReminderEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val getHomework: GetHomeworkUseCase,
	private val completion: HomeworkCompletionRepository,
) {
	companion object {
		private const val TAG = "HomeworkReminder"
		const val CHANNEL = "mega_homework_reminders"
		const val ACTION_ALARM = "com.sapuseven.untis.HOMEWORK_REMINDER"
		private const val REQUEST_CODE = 7_100_001
		private const val NOTIFICATION_BASE = 7_200_000

		/** Erinnerungen, deren Zeitpunkt länger her ist (z. B. Handy war aus), werden nicht mehr gezeigt */
		private val LATE_LIMIT = 12.hours

		/** So oft wird mindestens neu geladen */
		private val REFRESH_INTERVAL = 6.hours
	}

	@Serializable
	data class Entry(
		val userId: Long,
		val id: Long,
		val subjectShort: String?,
		val subjectLong: String?,
		val text: String,
		val due: String, // yyyy-MM-dd
		val completed: Boolean,
	)

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val zone get() = TimeZone.currentSystemDefault()
	private val dir get() = File(context.filesDir, "homework_reminders").apply { mkdirs() }
	private val snapshotFile get() = File(dir, "homework.json")
	private val notifiedFile get() = File(dir, "notified.json")

	/** Nutzer mit eingeschalteten Erinnerungen und eigenem Stundenplan */
	private suspend fun enabledUsers(): List<Pair<User, List<ReminderTime>>> =
		userRepository.observeAllUsers().first().filter { !it.isAnonymous && it.element != null }.mapNotNull { user ->
			val settings = userSettingsDataSource.getSettings(user.id).first()
			if (!settings.homeworkReminderEnable) return@mapNotNull null
			val times = if (settings.homeworkRemindersCustomized)
				settings.homeworkRemindersList.map { ReminderTime(it.daysBefore, it.minuteOfDay) }
			else ReminderTime.DEFAULT
			if (times.isEmpty()) null else user to times
		}

	/** Hausaufgaben neu laden (mit Zeitlimit), fällige Erinnerungen zeigen, nächsten Wecker stellen */
	suspend fun run(loadTimeoutMillis: Long = 20_000) = mutex.withLock {
		val users = enabledUsers()
		if (users.isEmpty()) {
			cancelAlarm()
			return@withLock
		}
		withTimeoutOrNull(loadTimeoutMillis) { reload(users.map { it.first }) }
		applyOwnCompletion()
		dismissCompleted()
		notifyDue(users.toMap().mapKeys { it.key.id })
		scheduleNext(users.toMap().mapKeys { it.key.id })
	}

	private suspend fun reload(users: List<User>) {
		val loaded = mutableListOf<Entry>()
		var anySuccess = false
		users.forEach { user ->
			// Letztes erfolgreiches Ergebnis (zuerst kommt evtl. der Zwischenspeicher, dann die frischen Daten)
			val result = runCatching { getHomework(user).toList().lastOrNull { it.isSuccess }?.getOrNull() }
				.onFailure { Log.w(TAG, "Hausaufgaben konnten nicht geladen werden (Nutzer ${user.id})", it) }
				.getOrNull() ?: return@forEach
			anySuccess = true
			loaded += result.map { hw ->
				Entry(user.id, hw.id, hw.subject?.shortName, hw.subject?.longName, hw.text, hw.endDate.toString(), hw.completed)
			}
		}
		if (anySuccess) snapshotFile.writeText(json.encodeToString(ListSerializer(Entry.serializer()), loaded))
	}

	private fun snapshot(): List<Entry> = runCatching {
		json.decodeFromString(ListSerializer(Entry.serializer()), snapshotFile.readText())
	}.getOrDefault(emptyList())

	private fun notified(): MutableSet<String> = runCatching {
		json.decodeFromString(SetSerializer(String.serializer()), notifiedFile.readText()).toMutableSet()
	}.getOrDefault(mutableSetOf())

	private fun reminderInstant(due: LocalDate, time: ReminderTime): Instant =
		LocalDateTime(due.minus(DatePeriod(days = time.daysBefore)), LocalTime.fromSecondOfDay(time.minuteOfDay.coerceIn(0, 1439) * 60))
			.toInstant(zone)

	private fun key(entry: Entry, time: ReminderTime) = "${entry.userId}|${entry.id}|${entry.due}|${time.daysBefore}|${time.minuteOfDay}"

	private fun notifyDue(timesByUser: Map<Long, List<ReminderTime>>) {
		val now = Clock.System.now()
		val sent = notified()
		val today = Clock.System.todayIn(zone)
		snapshot().filter { !it.completed }.forEach { entry ->
			val due = runCatching { LocalDate.parse(entry.due) }.getOrNull() ?: return@forEach
			timesByUser[entry.userId].orEmpty().forEach { time ->
				val at = reminderInstant(due, time)
				val k = key(entry, time)
				if (at <= now && now - at < LATE_LIMIT && k !in sent) {
					show(entry, today.daysUntil(due))
					sent += k
				}
			}
		}
		// Alte Einträge vergessen
		val cutoff = today.minus(DatePeriod(days = 30)).toString()
		sent.removeAll { it.split("|").getOrNull(2)?.let { d -> d < cutoff } ?: true }
		runCatching { notifiedFile.writeText(json.encodeToString(SetSerializer(String.serializer()), sent)) }
	}

	/** Selbst gesetzte Haken übernehmen – auch wenn das Neuladen gerade nicht geklappt hat */
	private suspend fun applyOwnCompletion() {
		val entries = snapshot()
		if (entries.isEmpty()) return
		val own = entries.map { it.userId }.distinct().associateWith { completion.observe(it).first() }
		val patched = entries.map { e -> own[e.userId]?.get(e.id)?.let { e.copy(completed = it) } ?: e }
		if (patched != entries) runCatching {
			snapshotFile.writeText(json.encodeToString(ListSerializer(Entry.serializer()), patched))
		}
	}

	/** Erinnerungen zu inzwischen abgehakten Hausaufgaben wieder entfernen */
	private fun dismissCompleted() {
		val manager = NotificationManagerCompat.from(context)
		snapshot().filter { it.completed }.forEach { manager.cancel(notificationId(it.id)) }
	}

	private fun notificationId(homeworkId: Long) = NOTIFICATION_BASE + (homeworkId % 100_000).toInt()

	private fun scheduleNext(timesByUser: Map<Long, List<ReminderTime>>) {
		val now = Clock.System.now()
		val next = snapshot().filter { !it.completed }.flatMap { entry ->
			val due = runCatching { LocalDate.parse(entry.due) }.getOrNull() ?: return@flatMap emptyList()
			timesByUser[entry.userId].orEmpty().map { reminderInstant(due, it) }
		}.filter { it > now }.minOrNull()
		val refreshAt = now + REFRESH_INTERVAL
		setAlarm(if (next != null && next < refreshAt) next else refreshAt)
	}

	private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
		context, REQUEST_CODE,
		Intent(context, HomeworkReminderReceiver::class.java).setAction(ACTION_ALARM),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	@SuppressLint("MissingPermission")
	private fun setAlarm(at: Instant) {
		val am = context.getSystemService(AlarmManager::class.java) ?: return
		val millis = at.toEpochMilliseconds()
		try {
			if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms())
				am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent())
			else
				am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent())
		} catch (e: SecurityException) {
			am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent())
		}
		Log.i(TAG, "Nächste Prüfung: $at")
	}

	private fun cancelAlarm() {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent())
	}

	fun setupChannel() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
			NotificationChannel(CHANNEL, "Hausaufgaben-Erinnerungen", NotificationManager.IMPORTANCE_HIGH).apply {
				description = "Erinnert an Hausaufgaben vor dem Fälligkeitstag"
			}
		)
	}

	@SuppressLint("MissingPermission")
	fun show(entry: Entry, daysLeft: Int) {
		if (!ChangeNotifier.canPost(context)) return
		setupChannel()
		val subject = entry.subjectLong?.takeIf { it.isNotBlank() } ?: entry.subjectShort ?: "Hausaufgabe"
		val whenText = when {
			daysLeft <= 0 -> "heute fällig"
			daysLeft == 1 -> "morgen fällig"
			else -> "fällig in $daysLeft Tagen"
		}
		val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
			?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
			?.let { PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
		val text = entry.text.trim().ifBlank { "Keine Beschreibung" }
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle("📚 $subject – $whenText")
			.setContentText(text)
			.setStyle(NotificationCompat.BigTextStyle().bigText(text))
			.setPriority(NotificationCompat.PRIORITY_HIGH)
			.setCategory(NotificationCompat.CATEGORY_REMINDER)
			.setAutoCancel(true)
			.setContentIntent(open)
			.build()
		NotificationManagerCompat.from(context).notify(notificationId(entry.id), notification)
	}
}
