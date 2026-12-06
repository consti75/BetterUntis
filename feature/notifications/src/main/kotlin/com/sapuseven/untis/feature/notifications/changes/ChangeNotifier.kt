package com.sapuseven.untis.feature.notifications.changes

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sapuseven.untis.core.model.timetable.TimeGrid
import com.sapuseven.untis.feature.notifications.R
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/**
 * Baut und verschickt die Benachrichtigungen des Echtzeit-Modus.
 */
object ChangeNotifier {
	const val CHANNEL_CHANGES = "mega_timetable_changes"
	const val CHANNEL_SERVICE = "mega_change_watch_service"
	private const val GROUP_CHANGES = "mega_timetable_changes_group"
	private const val SUMMARY_ID = 7_000_000

	fun setupChannels(context: Context) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val manager = context.getSystemService(NotificationManager::class.java) ?: return
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL_CHANGES, "Stundenplan-Änderungen", NotificationManager.IMPORTANCE_HIGH).apply {
				description = "Ausfall, Vertretung, Raumänderung, Prüfung …"
				enableVibration(true)
			}
		)
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL_SERVICE, "Echtzeit-Modus (Hintergrund)", NotificationManager.IMPORTANCE_MIN).apply {
				description = "Dauerhafte, stumme Anzeige, solange der Echtzeit-Modus läuft"
				setShowBadge(false)
				setSound(null, null)
				enableVibration(false)
			}
		)
	}

	fun canPost(context: Context): Boolean =
		Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
			ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

	private fun openAppIntent(context: Context): PendingIntent? {
		val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
			?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
			?: return null
		return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	}

	@SuppressLint("MissingPermission")
	fun notifyChanges(context: Context, userId: Long, changes: List<LessonChange>, timeGrid: TimeGrid?, now: LocalDateTime) {
		if (changes.isEmpty() || !canPost(context)) return
		setupChannels(context)
		val nm = NotificationManagerCompat.from(context)

		changes.forEach { change ->
			val title = title(change, timeGrid, now.date)
			val text = text(change)
			val notification = NotificationCompat.Builder(context, CHANNEL_CHANGES)
				.setSmallIcon(R.drawable.feature_notifications_clock)
				.setContentTitle(title)
				.setContentText(text)
				.setStyle(NotificationCompat.BigTextStyle().bigText(text))
				.setPriority(NotificationCompat.PRIORITY_HIGH)
				.setCategory(NotificationCompat.CATEGORY_EVENT)
				.setColor(colorFor(change.kind))
				.setGroup(GROUP_CHANGES)
				.setAutoCancel(true)
				.setContentIntent(openAppIntent(context))
				.build()
			nm.notify(notificationId(userId, change.lesson.key), notification)
		}

		if (changes.size > 1) {
			val summary = NotificationCompat.Builder(context, CHANNEL_CHANGES)
				.setSmallIcon(R.drawable.feature_notifications_clock)
				.setContentTitle("Stundenplan geändert")
				.setContentText("${changes.size} Änderungen")
				.setStyle(NotificationCompat.InboxStyle().also { style ->
					changes.take(6).forEach { style.addLine(title(it, timeGrid, now.date) + " – " + it.headline) }
				})
				.setGroup(GROUP_CHANGES)
				.setGroupSummary(true)
				.setAutoCancel(true)
				.setContentIntent(openAppIntent(context))
				.build()
			nm.notify(SUMMARY_ID, summary)
		}
	}

	fun buildServiceNotification(context: Context, status: String): android.app.Notification {
		setupChannels(context)
		return NotificationCompat.Builder(context, CHANNEL_SERVICE)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle("Echtzeit-Modus aktiv")
			.setContentText(status)
			.setOngoing(true)
			.setSilent(true)
			.setShowWhen(false)
			.setPriority(NotificationCompat.PRIORITY_MIN)
			.setCategory(NotificationCompat.CATEGORY_SERVICE)
			.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
			.setContentIntent(openAppIntent(context))
			.build()
	}

	private fun notificationId(userId: Long, key: String) = (userId.toString() + key).hashCode() and 0x3FFFFFFF

	private fun colorFor(kind: LessonChange.Kind): Int = when (kind) {
		LessonChange.Kind.CANCELLED, LessonChange.Kind.REMOVED -> 0xFFE53935.toInt()
		LessonChange.Kind.EXAM -> 0xFFF59E0B.toInt()
		LessonChange.Kind.TEACHER_ABSENT -> 0xFF43A047.toInt()
		else -> 0xFF8E24AA.toInt()
	}

	/** z. B. "Morgen, 3. Std · Geschichte" */
	fun title(change: LessonChange, timeGrid: TimeGrid?, today: LocalDate): String {
		val l = change.lesson
		val subject = l.subjectLong.ifBlank { l.subject }.ifBlank { "Stunde" }
		return "${dayLabel(l.start.date, today)}, ${hourLabel(l.start, timeGrid)} · $subject"
	}

	/** z. B. "Fällt aus" oder "Vertretung · Lehrkraft: MÜL → SCH" */
	fun text(change: LessonChange): String =
		(listOf(change.headline.replaceFirstChar { it.uppercase() }) + change.details).joinToString(" · ")

	fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
		today -> "Heute"
		today.plus(DatePeriod(days = 1)) -> "Morgen"
		today.plus(DatePeriod(days = 2)) -> "Übermorgen"
		else -> "${weekdayShort(date.dayOfWeek)} ${date.dayOfMonth.toString().padStart(2, '0')}.${date.monthNumber.toString().padStart(2, '0')}."
	}

	private fun weekdayShort(day: DayOfWeek) = when (day) {
		DayOfWeek.MONDAY -> "Mo"
		DayOfWeek.TUESDAY -> "Di"
		DayOfWeek.WEDNESDAY -> "Mi"
		DayOfWeek.THURSDAY -> "Do"
		DayOfWeek.FRIDAY -> "Fr"
		DayOfWeek.SATURDAY -> "Sa"
		else -> "So"
	}

	/** "3. Std" wenn die Startzeit im Stundenraster vorkommt, sonst die Uhrzeit */
	fun hourLabel(start: LocalDateTime, timeGrid: TimeGrid?): String {
		val unit = timeGrid?.days
			?.firstOrNull { it.dayOfWeek == start.dayOfWeek }
			?.units?.firstOrNull { it.startTime == start.time }
			?: timeGrid?.days?.flatMap { it.units }?.firstOrNull { it.startTime == start.time }
		val label = unit?.label?.trim().orEmpty()
		return when {
			label.isNotEmpty() && label.all { it.isDigit() } -> "$label. Std"
			label.isNotEmpty() -> label
			else -> start.time.hhmm()
		}
	}

	private fun LocalTime.hhmm() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}
