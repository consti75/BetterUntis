package com.sapuseven.untis.feature.notifications.wakeup

import com.sapuseven.untis.core.ui.utils.AppLanguage
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmCalculator
import com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmInfo
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.notifications.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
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
 * MEGA Untis: Wecker vor der ersten Stunde.
 *
 * Sucht die erste tatsächlich stattfindende Stunde (ohne Ausfälle und ausgeblendete Fächer)
 * der nächsten Tage und stellt X Minuten vorher einen echten Systemwecker
 * ([AlarmManager.setAlarmClock]). Ferien, Feiertage und freie Tage haben keine Stunden
 * und werden dadurch übersprungen.
 *
 * Idee nach UntisPlus (WakeUpAlarmReceiver, Commit 926bbb31), für MEGA Untis neu geschrieben.
 */
@Singleton
class WakeUpAlarmEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val timetableRepository: TimetableRepository,
) {
	companion object {
		private const val TAG = "WakeUpAlarm"
		const val CHANNEL = "mega_wake_up_alarm"
		const val ACTION_RING = "com.sapuseven.untis.WAKE_UP_ALARM"
		const val ACTION_SNOOZE = "com.sapuseven.untis.WAKE_UP_ALARM_SNOOZE"
		const val ACTION_DISMISS = "com.sapuseven.untis.WAKE_UP_ALARM_DISMISS"
		const val EXTRA_USER = "userId"
		const val EXTRA_TEST = "test"
		private const val REQUEST_BASE = 7_500_000
		const val NOTIFICATION_ID = 7_600_000
	}

	@Serializable
	private data class Stored(
		val userId: Long,
		val alarmMillis: Long,
		val lessonStart: String,
		val subject: String? = null,
		val snoozed: Boolean = false,
	)

	data class Sound(val sound: Boolean, val vibrate: Boolean, val snoozeMinutes: Int)

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val zone get() = TimeZone.currentSystemDefault()
	private val dir get() = File(context.filesDir, "wake_up_alarm").apply { mkdirs() }
	private fun file(userId: Long) = File(dir, "$userId.json")

	/** Wird bei jeder Änderung erhöht, damit die Einstellungen die Anzeige aktualisieren */
	private val version = MutableStateFlow(0L)

	fun setupChannel() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val nm = context.getSystemService(NotificationManager::class.java) ?: return
		// Der Ton kommt vom Wecker selbst (Weckerlautstärke), nicht vom Kanal
		val channel = NotificationChannel(
			CHANNEL,
			AppLanguage.localized(context).getString(R.string.feature_notifications_mega_wake_up_channel),
			NotificationManager.IMPORTANCE_HIGH
		).apply {
			description = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_wake_up_channel_desc)
			setSound(null, null)
			enableVibration(false)
			lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
		}
		nm.createNotificationChannel(channel)
	}

	suspend fun soundFor(userId: Long): Sound {
		val s = userSettingsDataSource.getSettings(userId).first()
		return Sound(s.wakeUpAlarmSound, s.wakeUpAlarmVibrate, s.wakeUpAlarmSnoozeMinutes.coerceIn(1, 60))
	}

	fun nextAlarm(userId: Long): Flow<WakeUpAlarmInfo?> = version.map { read(userId)?.toInfo() }

	fun current(userId: Long): WakeUpAlarmInfo? = read(userId)?.toInfo()

	/** Wecker aller Profile neu stellen */
	suspend fun rescheduleAll(loadTimeoutMillis: Long = 10_000) {
		val users = userRepository.observeAllUsers().first()
		// Wecker von gelöschten Profilen entfernen
		val ids = users.map { it.id }.toSet()
		dir.listFiles()?.forEach { f ->
			val id = f.nameWithoutExtension.toLongOrNull() ?: return@forEach
			if (id !in ids) cancel(id)
		}
		users.forEach { user ->
			runCatching { reschedule(user, loadTimeoutMillis) }
				.onFailure { Log.w(TAG, "Wecker für Profil ${user.id} konnte nicht gestellt werden", it) }
		}
	}

	suspend fun reschedule(userId: Long, loadTimeoutMillis: Long = 10_000) {
		val user = userRepository.observeAllUsers().first().firstOrNull { it.id == userId } ?: return cancel(userId)
		reschedule(user, loadTimeoutMillis)
	}

	private suspend fun reschedule(user: User, loadTimeoutMillis: Long) = mutex.withLock {
		val settings = userSettingsDataSource.getSettings(user.id).first()
		val element = user.element
		if (!settings.wakeUpAlarmEnable || user.isAnonymous || element == null) {
			cancel(user.id)
			return@withLock
		}

		// Geschlummerter Wecker bleibt, bis er geklingelt hat
		read(user.id)?.let { if (it.snoozed && it.alarmMillis > System.currentTimeMillis()) return@withLock }

		val now = Clock.System.now().toLocalDateTime(zone)
		val periods = loadPeriods(user, element.id, element.type, now, loadTimeoutMillis)
		if (periods == null) {
			// Nichts geladen (kein Netz, kein Speicher): bisherigen Wecker behalten, wenn er noch kommt
			Log.w(TAG, "Kein Stundenplan für Profil ${user.id}; Wecker bleibt unverändert")
			return@withLock
		}

		val next = WakeUpAlarmCalculator.next(
			periods, now, settings.wakeUpAlarmMinutes, settings.hiddenSubjectsList, zone
		)
		if (next == null) {
			Log.i(TAG, "Profil ${user.id}: keine Stunde in den nächsten ${WakeUpAlarmCalculator.DAYS_AHEAD} Tagen")
			cancel(user.id)
			return@withLock
		}
		val (alarmTime, period) = next
		val millis = alarmTime.toInstant(zone).toEpochMilliseconds()
		set(
			Stored(
				userId = user.id,
				alarmMillis = millis,
				lessonStart = period.startDateTime.toString(),
				subject = WakeUpAlarmCalculator.subjectName(period),
			)
		)
		Log.i(TAG, "Profil ${user.id}: Wecker gestellt auf $alarmTime (erste Stunde ${period.startDateTime})")
	}

	private suspend fun loadPeriods(
		user: User, elementId: Long, elementType: com.sapuseven.untis.core.model.timetable.ElementType,
		now: LocalDateTime, loadTimeoutMillis: Long,
	): List<Period>? {
		val params = TimetableRepository.TimetableParams(
			elementId = elementId,
			elementType = elementType,
			startDate = now.date,
			endDate = now.date.plus(DatePeriod(days = WakeUpAlarmCalculator.DAYS_AHEAD)),
		)
		val loaded = withTimeoutOrNull(loadTimeoutMillis) {
			runCatching { timetableRepository.getTimetable(user, params, FromCache.IF_FAILED).firstOrNull() }.getOrNull()
		} ?: runCatching { timetableRepository.getTimetable(user, params, FromCache.ONLY).firstOrNull() }.getOrNull()
		return loaded?.periods
	}

	/** Nach dem Klingeln: in [minutes] Minuten noch einmal wecken */
	suspend fun snooze(userId: Long, minutes: Int) = mutex.withLock {
		val old = read(userId)
		val millis = System.currentTimeMillis() + minutes * 60_000L
		set(
			Stored(
				userId = userId,
				alarmMillis = millis,
				lessonStart = old?.lessonStart ?: Clock.System.now().toLocalDateTime(zone).toString(),
				subject = old?.subject,
				snoozed = true,
			)
		)
	}

	/** Gespeicherte Angaben zum gerade klingelnden Wecker (für die Benachrichtigung) */
	fun ringing(userId: Long): WakeUpAlarmInfo? = read(userId)?.toInfo()

	/** Wecker hat geklingelt: Merker löschen, damit danach der nächste Tag gestellt werden kann */
	fun markRang(userId: Long) {
		read(userId)?.let { write(it.copy(snoozed = false, alarmMillis = 0)) }
	}

	fun cancel(userId: Long) {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(userId))
		file(userId).delete()
		version.value++
	}

	private fun set(stored: Stored) {
		val am = context.getSystemService(AlarmManager::class.java) ?: return
		val show = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
			PendingIntent.getActivity(context, REQUEST_BASE + 99_999, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		}
		try {
			if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms())
				am.setAlarmClock(AlarmManager.AlarmClockInfo(stored.alarmMillis, show), alarmIntent(stored.userId))
			else
				// Ohne Erlaubnis für genaue Wecker: so genau wie möglich (kann sich um einige Minuten verschieben)
				am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, stored.alarmMillis, alarmIntent(stored.userId))
		} catch (e: SecurityException) {
			Log.w(TAG, "Genauer Wecker nicht erlaubt", e)
			am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, stored.alarmMillis, alarmIntent(stored.userId))
		}
		write(stored)
	}

	private fun alarmIntent(userId: Long): PendingIntent = PendingIntent.getBroadcast(
		context,
		REQUEST_BASE + (userId % 99_999).toInt(),
		Intent(context, WakeUpAlarmReceiver::class.java).setAction(ACTION_RING).putExtra(EXTRA_USER, userId),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	private fun read(userId: Long): Stored? = file(userId).takeIf { it.exists() }?.let {
		runCatching { json.decodeFromString(Stored.serializer(), it.readText()) }.getOrNull()
	}

	private fun write(stored: Stored) {
		val tmp = File(dir, "${stored.userId}.json.tmp")
		tmp.writeText(json.encodeToString(Stored.serializer(), stored))
		tmp.renameTo(file(stored.userId))
		version.value++
	}

	private fun Stored.toInfo(): WakeUpAlarmInfo? {
		if (alarmMillis <= 0) return null
		val start = runCatching { LocalDateTime.parse(lessonStart) }.getOrNull() ?: return null
		return WakeUpAlarmInfo(userId, alarmMillis, start, subject, snoozed)
	}
}
