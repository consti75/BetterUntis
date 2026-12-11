package com.sapuseven.untis.wear

import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearLessonState
import com.sapuseven.untis.core.model.wear.WearPayload
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import android.content.Context
import android.text.format.DateFormat
import java.util.Locale

/** Hilfsfunktionen rund um Tage und Stunden auf der Uhr */
object Schedule {

	fun WearDay.localDate(): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()
	fun WearLesson.startTime(): LocalTime? = runCatching { LocalTime.parse(start) }.getOrNull()
	fun WearLesson.endTime(): LocalTime? = runCatching { LocalTime.parse(end) }.getOrNull()

	/** Index des Tages, der beim Öffnen gezeigt wird: heute oder der nächste Tag mit Daten */
	fun initialPage(days: List<WearDay>, today: LocalDate = LocalDate.now()): Int {
		val index = days.indexOfFirst { (it.localDate() ?: LocalDate.MIN) >= today }
		return if (index >= 0) index else (days.size - 1).coerceAtLeast(0)
	}

	data class Upcoming(val day: WearDay, val date: LocalDate, val lesson: WearLesson, val running: Boolean)

	/** Laufende oder nächste Stunde (ohne Ausfälle) */
	fun WearPayload.upcoming(now: LocalDateTime = LocalDateTime.now()): Upcoming? {
		days.forEach { day ->
			val date = day.localDate() ?: return@forEach
			if (date < now.toLocalDate()) return@forEach
			day.lessons
				.filter { it.state != WearLessonState.CANCELLED }
				.sortedBy { it.start }
				.forEach { lesson ->
					val start = lesson.startTime()?.let { date.atTime(it) } ?: return@forEach
					val end = lesson.endTime()?.let { date.atTime(it) } ?: return@forEach
					if (end > now) return Upcoming(day, date, lesson, running = start <= now)
				}
		}
		return null
	}

	/** "Heute", "Morgen", "Gestern" oder z. B. "Mo., 07.12." – in der Sprache der Uhr */
	fun dayLabel(context: Context, date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
		today -> context.getString(R.string.wear_today)
		today.plusDays(1) -> context.getString(R.string.wear_tomorrow)
		today.minusDays(1) -> context.getString(R.string.wear_yesterday)
		else -> shortDate(date)
	}

	/** Kurzes Datum mit Wochentag im Format der Sprache, z. B. „Mo., 07.12.“ / „Mon, 12/07“ */
	fun shortDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
		date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEddMM"), locale))

	fun stateLabel(context: Context, state: WearLessonState): String? = when (state) {
		WearLessonState.NORMAL -> null
		WearLessonState.CANCELLED -> context.getString(R.string.wear_state_cancelled)
		WearLessonState.IRREGULAR -> context.getString(R.string.wear_state_irregular)
		WearLessonState.EXAM -> context.getString(R.string.wear_state_exam)
		WearLessonState.TEACHER_ABSENT -> context.getString(R.string.wear_state_teacher_absent)
		WearLessonState.PREVIEW -> context.getString(R.string.wear_state_preview)
	}

	/** Lesbare Textfarbe (schwarz/weiß) auf einer Hintergrundfarbe */
	fun onColor(argb: Int): Int {
		val r = (argb shr 16 and 0xFF) / 255.0
		val g = (argb shr 8 and 0xFF) / 255.0
		val b = (argb and 0xFF) / 255.0
		fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
		val luminance = 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
		return if (luminance > 0.45) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
	}
}
