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
import com.sapuseven.untis.core.ui.utils.AppLanguage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/**
 * Wie die Stunden gezählt werden – genau wie im Stundenplan (Einstellung „Stundenbereich“).
 * @param range angezeigter Bereich, z. B. 2 bis 10, wenn die 0. Stunde ausgeblendet ist
 * @param restartAtOne Nummerierung beginnt beim ersten angezeigten Stundenblock wieder bei 1
 */
data class HourNumbering(val range: Pair<Int, Int>? = null, val restartAtOne: Boolean = false) {
	companion object {
		/** „2-10“ → (2, 10); leer oder ungültig → kein Bereich */
		fun parseRange(text: String?): Pair<Int, Int>? {
			val parts = text?.split('-')?.mapNotNull { it.trim().toIntOrNull() } ?: return null
			return if (parts.size == 2 && parts[0] in 1..parts[1]) parts[0] to parts[1] else null
		}
	}
}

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
		val c = AppLanguage.localized(context)
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL_CHANGES, c.getString(R.string.feature_notifications_mega_channel_changes), NotificationManager.IMPORTANCE_HIGH).apply {
				description = c.getString(R.string.feature_notifications_mega_channel_changes_desc)
				enableVibration(true)
			}
		)
		manager.createNotificationChannel(
			NotificationChannel(CHANNEL_SERVICE, c.getString(R.string.feature_notifications_mega_channel_change_service), NotificationManager.IMPORTANCE_MIN).apply {
				description = c.getString(R.string.feature_notifications_mega_channel_change_service_desc)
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
	fun notifyChanges(context: Context, userId: Long, changes: List<LessonChange>, timeGrid: TimeGrid?, now: LocalDateTime, numbering: HourNumbering = HourNumbering()) {
		if (changes.isEmpty() || !canPost(context)) return
		setupChannels(context)
		val nm = NotificationManagerCompat.from(context)
		val texts = ChangeTexts.from(context)
		val c = AppLanguage.localized(context)

		changes.forEach { change ->
			val title = title(change, timeGrid, now.date, texts, numbering)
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
				.setContentTitle(c.getString(R.string.feature_notifications_mega_changes_summary_title))
				.setContentText(c.resources.getQuantityString(R.plurals.feature_notifications_mega_changes_summary, changes.size, changes.size))
				.setStyle(NotificationCompat.InboxStyle().also { style ->
					changes.take(6).forEach { style.addLine(title(it, timeGrid, now.date, texts, numbering) + " – " + it.headline) }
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
			.setContentTitle(AppLanguage.localized(context).getString(R.string.feature_notifications_mega_change_service_title))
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

	/** z. B. "Morgen, 3. Std · Geschichte" oder "Heute, 1.–2. Std · Kunst" */
	fun title(change: LessonChange, timeGrid: TimeGrid?, today: LocalDate, texts: ChangeTexts = ChangeTexts.GERMAN, numbering: HourNumbering = HourNumbering()): String {
		val l = change.lesson
		val subject = l.subjectLong.ifBlank { l.subject }.ifBlank { texts.lesson }
		return "${dayLabel(l.start.date, today, texts)}, ${hourLabel(l.start, l.end, timeGrid, texts, numbering)} · $subject"
	}

	/** z. B. "Fällt aus" oder "Vertretung · Lehrkraft: MÜL → SCH" */
	fun text(change: LessonChange): String =
		(listOf(change.headline.replaceFirstChar { it.uppercase() }) + change.details).joinToString(" · ")

	fun dayLabel(date: LocalDate, today: LocalDate, texts: ChangeTexts = ChangeTexts.GERMAN): String = when (date) {
		today -> texts.today
		today.plus(DatePeriod(days = 1)) -> texts.tomorrow
		today.plus(DatePeriod(days = 2)) -> texts.dayAfterTomorrow
		else -> texts.dateLabel(date)
	}

	/**
	 * "3. Std" oder bei Doppelstunden "1.–2. Std", passend zum Stundenraster der Schule.
	 * Hat die Schule ihre Stunden nicht nummeriert, wird einfach durchgezählt.
	 * Passt die Zeit gar nicht ins Raster, steht die Uhrzeit da.
	 */
	fun hourLabel(start: LocalDateTime, end: LocalDateTime? = null, timeGrid: TimeGrid?, texts: ChangeTexts = ChangeTexts.GERMAN, numbering: HourNumbering = HourNumbering()): String {
		// dieselbe Stundenliste wie im Stundenplan (der Tag mit den meisten Stunden)
		val units = timeGrid?.days?.maxByOrNull { it.units.size }?.units.orEmpty()
		val first = units.indexOfFirst { it.startTime == start.time }
			.takeIf { it >= 0 } ?: units.indexOfFirst { start.time >= it.startTime && start.time < it.endTime }
		if (first < 0) return start.time.hhmm()
		val last = end?.let { e ->
			units.indexOfLast { e.time > it.startTime && e.time <= it.endTime }
				.takeIf { it >= 0 } ?: units.indexOfLast { it.startTime < e.time }
		}?.coerceAtLeast(first) ?: first

		fun number(index: Int): String? {
			// Wie im Stundenplan: bei „neu bei 1 beginnen“ zählt der erste angezeigte Block als 1
			if (numbering.restartAtOne) return (index + 2 - (numbering.range?.first ?: 1)).toString()
			val label = units[index].label.trim()
			return when {
				label.isNotEmpty() && label.all { it.isDigit() } -> label
				label.isEmpty() -> (index + 1).toString()
				else -> null
			}
		}

		val a = number(first)
		val b = number(last)
		return when {
			first == last && a != null -> texts.period(a)
			first == last -> units[first].label.trim()
			a != null && b != null -> texts.periodRange(a, b)
			else -> "${units[first].label.trim()}–${units[last].label.trim()}"
		}
	}

	/** Alte Form (nur Beginn), z. B. für Aufrufer ohne Ende */
	fun hourLabel(start: LocalDateTime, timeGrid: TimeGrid?, texts: ChangeTexts = ChangeTexts.GERMAN): String =
		hourLabel(start, null, timeGrid, texts)

	private fun LocalTime.hhmm() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}
