package com.sapuseven.untis.core.domain.infocenter

import com.sapuseven.untis.core.model.absences.Absence
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class AbsenceTotalsTest {
	private fun absence(id: Long, reason: String, from: Int, to: Int) = Absence(
		id = id, text = "", absentStudent = null, absentClass = null,
		startDateTime = LocalDateTime(2026, 12, 7, from, 0),
		endDateTime = LocalDateTime(2026, 12, 7, to, 0),
		owner = true, absenceReason = reason, excuse = null,
	)

	@Test
	fun sumsByReasonLargestFirst() {
		val totals = absenceTotalsByReason(
			listOf(
				AbsenceEntry(absence(1, "krank", 8, 10)),
				AbsenceEntry(absence(2, "Arzttermin", 8, 9)),
				AbsenceEntry(absence(3, " Krank", 10, 13)),
			),
			TimeZone.UTC
		)
		assertEquals(listOf("Krank", "Arzttermin"), totals.map { it.reason })
		assertEquals(300L, totals[0].minutes)
		assertEquals(2, totals[0].count)
		assertEquals(null, totals[0].lessons)
	}

	@Test
	fun prefersTimetableMinutesAndLessons() {
		val totals = absenceTotalsByReason(
			listOf(
				AbsenceEntry(absence(1, "", 8, 13), lessons = 4, minutes = 180),
				AbsenceEntry(absence(2, "", 8, 9), lessons = 1, minutes = 45),
			),
			TimeZone.UTC
		)
		assertEquals(1, totals.size)
		assertEquals("", totals[0].reason)
		assertEquals(225L, totals[0].minutes)
		assertEquals(5, totals[0].lessons)
	}

	@Test
	fun usesLongReasonName() {
		val totals = absenceTotalsByReason(
			listOf(
				AbsenceEntry(absence(1, "EAZ", 8, 10).copy(absenceReasonLong = "Entschuldigt/Abwesenheit zählt")),
				AbsenceEntry(absence(2, "EAZ", 10, 11)),
				AbsenceEntry(absence(3, "V", 8, 9)),
			)
		)
		assertEquals(listOf("Entschuldigt/Abwesenheit zählt", "V"), totals.map { it.name })
		assertEquals(2, totals.first().count)
	}
}
