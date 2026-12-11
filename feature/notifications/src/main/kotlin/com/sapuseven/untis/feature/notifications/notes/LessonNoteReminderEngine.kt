package com.sapuseven.untis.feature.notifications.notes

import com.sapuseven.untis.core.ui.utils.AppLanguage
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
import androidx.core.content.edit
import com.sapuseven.untis.core.domain.notes.LessonNoteRepository
import com.sapuseven.untis.core.domain.notes.LessonNotes
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.feature.notifications.R
import com.sapuseven.untis.feature.notifications.changes.ChangeNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toJavaLocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours

/**
 * Erinnerungen an eigene Notizen zu Stunden (MEGA Untis): stellt einen Wecker auf die nächste
 * Erinnerung und zeigt beim Wecken alle fälligen Notizen. Läuft nur auf dem Handy.
 */
@Singleton
class LessonNoteReminderEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val notes: LessonNoteRepository,
) {
	companion object {
		private const val TAG = "LessonNoteReminder"
		const val CHANNEL = "mega_lesson_notes"
		const val ACTION_ALARM = "com.sapuseven.untis.LESSON_NOTE_REMINDER"
		private const val REQUEST_CODE = 7_400_001
		private const val NOTIFICATION_BASE = 7_500_000
		private const val PREFS = "mega_lesson_note_reminders"
		private const val KEY_NOTIFIED = "notified"

		/** Verpasste Erinnerungen (Handy aus) werden höchstens so lange nachgeholt */
		private val CATCH_UP = 12.hours
	}

	private val mutex = Mutex()
	private val zone get() = TimeZone.currentSystemDefault()
	private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

	private data class Due(val userId: Long, val note: LessonNote, val at: Instant) {
		val id get() = "$userId|${note.key}|${note.reminder}|$at"
	}

	suspend fun run() = mutex.withLock {
		val now = Clock.System.now()
		val all = runCatching { userRepository.getAllUsers() }.getOrDefault(emptyList()).flatMap { user ->
			runCatching { notes.get(user.id) }.getOrDefault(emptyList()).mapNotNull { note ->
				LessonNotes.reminderTime(note)?.let { Due(user.id, note, it.toInstant(zone)) }
			}
		}
		val notified = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().toMutableSet()

		all.filter { it.at <= now && it.at > now - CATCH_UP && it.id !in notified }.forEach { due ->
			show(due.userId, due.note)
			notified += due.id
		}
		// Alte Einträge vergessen, damit die Liste klein bleibt
		val current = all.map { it.id }.toSet()
		prefs.edit { putStringSet(KEY_NOTIFIED, notified.filter { it in current }.toSet()) }

		val next = all.filter { it.at > now }.minOfOrNull { it.at }
		if (next != null) setAlarm(next) else cancelAlarm()
	}

	private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
		context, REQUEST_CODE,
		Intent(context, LessonNoteReminderReceiver::class.java).setAction(ACTION_ALARM),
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
		Log.i(TAG, "Nächste Notiz-Erinnerung: $at")
	}

	private fun cancelAlarm() {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent())
	}

	fun setupChannel() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val manager = context.getSystemService(NotificationManager::class.java) ?: return
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL, AppLanguage.localized(context).getString(R.string.feature_notifications_mega_channel_notes), NotificationManager.IMPORTANCE_HIGH).apply {
				description = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_channel_notes_desc)
			}
		)
	}

	@SuppressLint("MissingPermission")
	fun show(userId: Long, note: LessonNote) {
		if (!ChangeNotifier.canPost(context)) return
		setupChannel()
		val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
			?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
			?.let { PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
		val time = note.start.time.toJavaLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
		val title = "📌 " + AppLanguage.localized(context).getString(R.string.feature_notifications_mega_note_title, note.subjectName, time)
		val notification = NotificationCompat.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(title)
			.setContentText(note.text)
			.setStyle(NotificationCompat.BigTextStyle().bigText(note.text))
			.setPriority(NotificationCompat.PRIORITY_HIGH)
			.setCategory(NotificationCompat.CATEGORY_REMINDER)
			.setAutoCancel(true)
			.setContentIntent(open)
			.build()
		NotificationManagerCompat.from(context).notify(NOTIFICATION_BASE + (userId.toString() + note.key).hashCode() % 90_000, notification)
	}
}
