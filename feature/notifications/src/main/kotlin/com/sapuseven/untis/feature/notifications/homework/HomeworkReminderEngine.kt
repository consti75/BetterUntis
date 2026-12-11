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
import com.sapuseven.untis.core.domain.infocenter.GetExamsUseCase
import com.sapuseven.untis.core.domain.grades.GradeBookRepository
import com.sapuseven.untis.core.model.grades.GradeType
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
 * Erinnerungen an Hausaufgaben und Prüfungen (beides getrennt schaltbar).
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
	private val getExams: GetExamsUseCase,
	private val gradeBook: GradeBookRepository,
) {
	companion object {
		private const val TAG = "HomeworkReminder"
		const val CHANNEL = "mega_homework_reminders"
		const val CHANNEL_EXAMS = "mega_exam_reminders"
		const val KIND_HOMEWORK = "homework"
		const val KIND_EXAM = "exam"
		const val KIND_OWN_EXAM = "own_exam"
		private const val EXAM_NOTIFICATION_BASE = 7_300_000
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
		val kind: String = KIND_HOMEWORK,
		/** Bei Prüfungen: Art oder Name der Prüfung */
		val title: String? = null,
	) {
		val isExam get() = kind != KIND_HOMEWORK
	}

	/** Erinnerungszeiten eines Nutzers; leer = ausgeschaltet */
	private data class UserTimes(
		val user: User,
		val homework: List<ReminderTime>,
		val exams: List<ReminderTime>,
		/** Ausgeblendete Fächer (Kürzel): dafür gibt es keine Erinnerungen */
		val hiddenSubjects: Set<String> = emptySet(),
	) {
		fun timesFor(entry: Entry) = when {
			entry.subjectShort != null && entry.subjectShort in hiddenSubjects -> emptyList()
			entry.isExam -> exams
			else -> homework
		}
	}

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val zone get() = TimeZone.currentSystemDefault()
	private val dir get() = File(context.filesDir, "homework_reminders").apply { mkdirs() }
	private val snapshotFile get() = File(dir, "homework.json")
	private val notifiedFile get() = File(dir, "notified.json")

	/** Nutzer mit eingeschalteten Erinnerungen und eigenem Stundenplan */
	private suspend fun enabledUsers(): List<UserTimes> =
		userRepository.observeAllUsers().first().filter { !it.isAnonymous && it.element != null }.mapNotNull { user ->
			val settings = userSettingsDataSource.getSettings(user.id).first()
			val homework = if (!settings.homeworkReminderEnable) emptyList()
			else if (settings.homeworkRemindersCustomized)
				settings.homeworkRemindersList.map { ReminderTime(it.daysBefore, it.minuteOfDay) }
			else ReminderTime.DEFAULT
			val exams = if (!settings.examReminderEnable) emptyList()
			else if (settings.examRemindersCustomized)
				settings.examRemindersList.map { ReminderTime(it.daysBefore, it.minuteOfDay) }
			else ReminderTime.EXAM_DEFAULT
			if (homework.isEmpty() && exams.isEmpty()) null else UserTimes(user, homework, exams, settings.hiddenSubjectsList.toSet())
		}

	/** Hausaufgaben und Prüfungen neu laden (mit Zeitlimit), fällige Erinnerungen zeigen, nächsten Wecker stellen */
	suspend fun run(loadTimeoutMillis: Long = 20_000) = mutex.withLock {
		val users = enabledUsers()
		if (users.isEmpty()) {
			cancelAlarm()
			return@withLock
		}
		val byId = users.associateBy { it.user.id }
		withTimeoutOrNull(loadTimeoutMillis) { reload(users) }
		applyOwnExams(users)
		applyOwnCompletion()
		dismissCompleted()
		notifyDue(byId)
		scheduleNext(byId)
	}

	/**
	 * Lädt alles neu. Klappt das Laden für einen Nutzer nicht, bleiben seine bisherigen Einträge
	 * erhalten – so gehen keine Erinnerungen verloren, nur weil das Internet kurz weg war.
	 */
	private suspend fun reload(users: List<UserTimes>) {
		val old = snapshot()
		val result = mutableListOf<Entry>()
		users.forEach { times ->
			val user = times.user
			fun keep(kind: String) = old.filter { it.userId == user.id && it.kind == kind }

			if (times.homework.isNotEmpty()) {
				val homework = runCatching { getHomework(user, includeOwnCompletion = false).toList().lastOrNull { it.isSuccess }?.getOrNull() }
					.onFailure { Log.w(TAG, "Hausaufgaben konnten nicht geladen werden (Nutzer ${user.id})", it) }
					.getOrNull()
				result += homework?.map { hw ->
					Entry(user.id, hw.id, hw.subject?.shortName, hw.subject?.longName, hw.text, hw.endDate.toString(), hw.completed)
				} ?: keep(KIND_HOMEWORK)
			}

			if (times.exams.isNotEmpty()) {
				val exams = runCatching { getExams(user).toList().lastOrNull { it.isSuccess }?.getOrNull() }
					.onFailure { Log.w(TAG, "Prüfungen konnten nicht geladen werden (Nutzer ${user.id})", it) }
					.getOrNull()
				result += exams?.map { exam ->
					Entry(
						userId = user.id,
						id = exam.id,
						subjectShort = exam.subject?.shortName,
						subjectLong = exam.subject?.longName,
						text = listOfNotNull(exam.text?.takeIf { it.isNotBlank() }).joinToString(),
						due = exam.startDateTime.date.toString(),
						completed = false,
						kind = KIND_EXAM,
						title = exam.name?.takeIf { it.isNotBlank() } ?: exam.type?.takeIf { it.isNotBlank() }
					)
				} ?: keep(KIND_EXAM)
			}
		}
		result += old.filter { it.kind == KIND_OWN_EXAM }
		runCatching { snapshotFile.writeText(json.encodeToString(ListSerializer(Entry.serializer()), result)) }
	}

	/** Selbst eingetragene Prüfungen kommen vom Handy und sind immer aktuell */
	private suspend fun applyOwnExams(users: List<UserTimes>) {
		val own = users.filter { it.exams.isNotEmpty() }.flatMap { times ->
			gradeBook.observe(times.user.id).first().ownExams.map { exam ->
				Entry(
					userId = times.user.id,
					id = exam.id,
					subjectShort = exam.subject,
					subjectLong = exam.subjectLong.ifBlank { null },
					text = exam.note,
					due = exam.date.toString(),
					completed = false,
					kind = KIND_OWN_EXAM,
					title = ownExamTitle(exam.type)
				)
			}
		}
		val entries = snapshot().filter { it.kind != KIND_OWN_EXAM } + own
		runCatching { snapshotFile.writeText(json.encodeToString(ListSerializer(Entry.serializer()), entries)) }
	}

	private fun ownExamTitle(type: GradeType) = when (type) {
		GradeType.WRITTEN -> "Klassenarbeit / Test"
		GradeType.SHORT_TEST -> "Kurztest / Ex"
		GradeType.VOCAB -> "Vokabeltest"
		GradeType.PRESENTATION -> "Referat"
		GradeType.ORAL -> "Mündliche Abfrage"
		GradeType.OTHER -> "Prüfung"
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

	private fun key(entry: Entry, time: ReminderTime): String {
		// Hausaufgaben behalten das alte Format, damit nach dem Update nichts doppelt kommt
		val id = when (entry.kind) {
			KIND_EXAM -> "e${entry.id}"
			KIND_OWN_EXAM -> "o${entry.id}"
			else -> entry.id.toString()
		}
		return "${entry.userId}|$id|${entry.due}|${time.daysBefore}|${time.minuteOfDay}"
	}

	private fun notifyDue(timesByUser: Map<Long, UserTimes>) {
		val now = Clock.System.now()
		val sent = notified()
		val today = Clock.System.todayIn(zone)
		snapshot().filter { !it.completed }.forEach { entry ->
			val due = runCatching { LocalDate.parse(entry.due) }.getOrNull() ?: return@forEach
			timesByUser[entry.userId]?.timesFor(entry).orEmpty().forEach { time ->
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
		val patched = entries.map { e -> if (e.isExam) e else own[e.userId]?.get(e.id)?.let { e.copy(completed = it) } ?: e }
		if (patched != entries) runCatching {
			snapshotFile.writeText(json.encodeToString(ListSerializer(Entry.serializer()), patched))
		}
	}

	/** Erinnerungen zu inzwischen abgehakten Hausaufgaben wieder entfernen */
	private fun dismissCompleted() {
		val manager = NotificationManagerCompat.from(context)
		snapshot().filter { it.completed && !it.isExam }.forEach { manager.cancel(notificationId(it)) }
	}

	private fun notificationId(entry: Entry) =
		(if (entry.isExam) EXAM_NOTIFICATION_BASE else NOTIFICATION_BASE) + (entry.id % 100_000).toInt()

	private fun scheduleNext(timesByUser: Map<Long, UserTimes>) {
		val now = Clock.System.now()
		val next = snapshot().filter { !it.completed }.flatMap { entry ->
			val due = runCatching { LocalDate.parse(entry.due) }.getOrNull() ?: return@flatMap emptyList()
			timesByUser[entry.userId]?.timesFor(entry).orEmpty().map { reminderInstant(due, it) }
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
		Log.i(TAG, "Nächste Prüfung der Erinnerungen: $at")
	}

	private fun cancelAlarm() {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent())
	}

	fun setupChannel() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val manager = context.getSystemService(NotificationManager::class.java) ?: return
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL, "Hausaufgaben-Erinnerungen", NotificationManager.IMPORTANCE_HIGH).apply {
				description = "Erinnert an Hausaufgaben vor dem Fälligkeitstag"
			}
		)
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL_EXAMS, "Prüfungs-Erinnerungen", NotificationManager.IMPORTANCE_HIGH).apply {
				description = "Erinnert vor Klassenarbeiten, Tests und anderen Prüfungen"
			}
		)
	}

	@SuppressLint("MissingPermission")
	fun show(entry: Entry, daysLeft: Int) {
		if (!ChangeNotifier.canPost(context)) return
		setupChannel()
		val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
			?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
			?.let { PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }

		val title: String
		val text: String
		if (entry.isExam) {
			val subject = entry.subjectLong?.takeIf { it.isNotBlank() } ?: entry.subjectShort ?: "Prüfung"
			val whenText = when {
				daysLeft <= 0 -> "heute"
				daysLeft == 1 -> "morgen"
				else -> "in $daysLeft Tagen"
			}
			title = "📝 $subject – ${entry.title ?: "Prüfung"} $whenText"
			text = entry.text.trim().ifBlank { "Viel Erfolg beim Lernen!" }
		} else {
			val subject = entry.subjectLong?.takeIf { it.isNotBlank() } ?: entry.subjectShort ?: "Hausaufgabe"
			val whenText = when {
				daysLeft <= 0 -> "heute fällig"
				daysLeft == 1 -> "morgen fällig"
				else -> "fällig in $daysLeft Tagen"
			}
			title = "📚 $subject – $whenText"
			text = entry.text.trim().ifBlank { "Keine Beschreibung" }
		}
		val notification = NotificationCompat.Builder(context, if (entry.isExam) CHANNEL_EXAMS else CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(title)
			.setContentText(text)
			.setStyle(NotificationCompat.BigTextStyle().bigText(text))
			.setPriority(NotificationCompat.PRIORITY_HIGH)
			.setCategory(NotificationCompat.CATEGORY_REMINDER)
			.setAutoCancel(true)
			.setContentIntent(open)
			.build()
		NotificationManagerCompat.from(context).notify(notificationId(entry), notification)
	}
}
