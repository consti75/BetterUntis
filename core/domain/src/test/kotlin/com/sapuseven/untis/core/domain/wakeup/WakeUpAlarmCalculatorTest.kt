package com.sapuseven.untis.core.domain.wakeup

import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WakeUpAlarmCalculatorTest {
	private val zone = TimeZone.UTC
	private var nextId = 1L

	private fun period(day: Int, hour: Int, minute: Int = 0, subject: String = "M", cancelled: Boolean = false) = Period(
		id = nextId++, lessonId = 1,
		startDateTime = LocalDateTime(2026, 12, day, hour, minute),
		endDateTime = LocalDateTime(2026, 12, day, hour + 1, minute),
		foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
		elements = listOf(Element(subject.hashCode().toLong(), ElementType.SUBJECT, subject, subject, timetableAllowed = true)),
		states = if (cancelled) listOf(PeriodState.CANCELLED) else emptyList(),
	)

	@Test
	fun wakesBeforeFirstLessonOfNextDay() {
		// Do 10.12., 20:00 → Fr 11.12., erste Stunde 8:00, 60 Minuten vorher
		val result = WakeUpAlarmCalculator.next(
			listOf(period(11, 9), period(11, 8), period(10, 8)),
			LocalDateTime(2026, 12, 10, 20, 0), 60, emptySet(), zone
		)
		assertEquals(LocalDateTime(2026, 12, 11, 7, 0), result?.first)
	}

	@Test
	fun skipsCancelledAndHiddenFirstLessons() {
		val result = WakeUpAlarmCalculator.next(
			listOf(period(11, 8, cancelled = true), period(11, 8, 50, subject = "REL"), period(11, 9, 45)),
			LocalDateTime(2026, 12, 10, 20, 0), 30, setOf("REL"), zone
		)
		assertEquals(LocalDateTime(2026, 12, 11, 9, 15), result?.first)
	}

	@Test
	fun skipsDaysWithoutLessons() {
		// Freitag fällt komplett aus, Wochenende frei → Montag
		val result = WakeUpAlarmCalculator.next(
			listOf(period(11, 8, cancelled = true), period(14, 7, 55)),
			LocalDateTime(2026, 12, 10, 20, 0), 45, emptySet(), zone
		)
		assertEquals(LocalDateTime(2026, 12, 14, 7, 10), result?.first)
	}

	@Test
	fun todayOnlyWhenAlarmStillAhead() {
		val periods = listOf(period(10, 8), period(11, 8))
		assertEquals(
			LocalDateTime(2026, 12, 10, 7, 0),
			WakeUpAlarmCalculator.next(periods, LocalDateTime(2026, 12, 10, 6, 0), 60, emptySet(), zone)?.first
		)
		assertEquals(
			LocalDateTime(2026, 12, 11, 7, 0),
			WakeUpAlarmCalculator.next(periods, LocalDateTime(2026, 12, 10, 7, 30), 60, emptySet(), zone)?.first
		)
	}

	@Test
	fun noAlarmWithoutLessons() {
		assertNull(WakeUpAlarmCalculator.next(emptyList(), LocalDateTime(2026, 12, 10, 20, 0), 60, emptySet(), zone))
	}
}
