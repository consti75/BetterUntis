package com.sapuseven.untis.core.domain.infocenter

import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AbsenceLessonsTest {
	private fun at(h: Int, m: Int) = LocalDateTime(2026, 9, 9, h, m)

	private fun period(id: Long, from: LocalDateTime, to: LocalDateTime, cancelled: Boolean = false) = Period(
		id = id, lessonId = id, startDateTime = from, endDateTime = to,
		foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
		states = if (cancelled) listOf(PeriodState.CANCELLED) else emptyList(),
	)

	private fun absence(from: LocalDateTime, to: LocalDateTime) = Absence(
		id = 1, text = "", absentStudent = null, absentClass = null,
		startDateTime = from, endDateTime = to, owner = false, absenceReason = "EAZ", excuse = null,
	)

	private val day = listOf(
		period(1, at(8, 0), at(9, 35)),   // Doppelstunde 1+2
		period(2, at(9, 50), at(10, 35)),
		period(3, at(10, 35), at(11, 20), cancelled = true),
		period(4, at(11, 40), at(13, 15)),
	)

	@Test
	fun clipsToLastLesson() {
		val entry = GetSchoolYearAbsencesUseCase.lessonsFor(absence(at(9, 50), at(19, 45)), day)
		assertEquals(at(9, 50), entry.lessonStart)
		assertEquals(at(13, 15), entry.lessonEnd)
		// 9:50–10:35 (45) + 11:40–13:15 (95), ausgefallene Stunde zählt nicht
		assertEquals(140L, entry.minutes)
		assertEquals(3, entry.lessons) // ohne Stundenraster: 140/45 ≈ 3
	}

	@Test
	fun lateArrivalIsNotAWholeLesson() {
		val entry = GetSchoolYearAbsencesUseCase.lessonsFor(absence(at(8, 0), at(8, 5)), day)
		assertEquals(5L, entry.minutes)
		assertEquals(0, entry.lessons)
	}

	@Test
	fun noLessonsWhenEverythingCancelled() {
		val entry = GetSchoolYearAbsencesUseCase.lessonsFor(absence(at(10, 40), at(11, 0)), day)
		assertEquals(0, entry.lessons)
		assertEquals(0L, entry.minutes)
	}
}
