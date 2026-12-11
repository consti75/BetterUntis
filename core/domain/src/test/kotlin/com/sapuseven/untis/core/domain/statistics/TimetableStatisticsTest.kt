package com.sapuseven.untis.core.domain.statistics

import com.sapuseven.untis.core.model.masterdata.SchoolYear
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class TimetableStatisticsTest {
	private var pid = 1L
	private fun teacher(id: Long, name: String, replaced: Boolean = false) =
		Element(id, ElementType.TEACHER, name, "Frau $name", replaced = replaced, timetableAllowed = true)

	private fun subject(name: String) = Element(100, ElementType.SUBJECT, name, "Deutsch", timetableAllowed = true)

	private fun p(day: Int, hour: Int, teachers: List<Element>, states: List<PeriodState> = emptyList(), minutes: Int = 45) =
		Period(
			id = pid++, lessonId = 0,
			startDateTime = LocalDateTime(LocalDate(2026, 11, day), LocalTime(hour, 0)),
			endDateTime = LocalDateTime(LocalDate(2026, 11, day), LocalTime(hour + minutes / 60, minutes % 60)),
			foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
			elements = listOf(subject("D")) + teachers,
			states = states,
		)

	@Test
	fun countsMissedLessonsPerTeacher() {
		val periods = listOf(
			p(2, 8, listOf(teacher(1, "MÜL"))),
			p(3, 8, listOf(teacher(1, "MÜL")), listOf(PeriodState.CANCELLED)),
			p(4, 8, listOf(teacher(1, "MÜL", replaced = true), teacher(2, "SCH")), listOf(PeriodState.IRREGULAR)),
			p(5, 8, listOf(teacher(1, "MÜL")), listOf(PeriodState.TEACHER_ABSENT)),
			p(6, 8, listOf(teacher(1, "MÜL")), minutes = 90), // Doppelstunde
		)
		val result = TimetableStatistics.compute(periods, LocalDate(2026, 11, 1), LocalDateTime(2026, 11, 30, 0, 0))
		assertEquals(6, result.lessons)
		val mul = result.teachers.first { it.id == 1L }
		assertEquals(6, mul.lessons)
		assertEquals(1, mul.cancelled)
		assertEquals(1, mul.substituted)
		assertEquals(1, mul.absent)
		assertEquals(3, mul.missed)
		assertEquals(50, mul.missedPercent)
		val sch = result.teachers.first { it.id == 2L }
		assertEquals(0, sch.lessons) // nur Vertretung, keine eigenen Stunden
		assertEquals(1, sch.covered)
	}

	@Test
	fun futureLessonsAreIgnored() {
		val periods = listOf(p(2, 8, listOf(teacher(1, "MÜL"))), p(20, 8, listOf(teacher(1, "MÜL"))))
		val result = TimetableStatistics.compute(periods, LocalDate(2026, 11, 1), LocalDateTime(2026, 11, 10, 12, 0))
		assertEquals(1, result.lessons)
	}

	@Test
	fun rangeStarts() {
		val year = SchoolYear(1, "2026/27", LocalDate(2026, 9, 7), LocalDate(2027, 7, 30))
		assertEquals(LocalDate(2026, 9, 7), TimetableStatistics.rangeStart(StatisticsRange.HALF_YEAR, LocalDate(2026, 12, 11), year))
		assertEquals(LocalDate(2027, 2, 1), TimetableStatistics.rangeStart(StatisticsRange.HALF_YEAR, LocalDate(2027, 3, 1), year))
		assertEquals(LocalDate(2026, 11, 11), TimetableStatistics.rangeStart(StatisticsRange.MONTH, LocalDate(2026, 12, 11), year))
		assertEquals(LocalDate(2026, 9, 7), TimetableStatistics.rangeStart(StatisticsRange.MONTH, LocalDate(2026, 9, 20), year))
	}
}
