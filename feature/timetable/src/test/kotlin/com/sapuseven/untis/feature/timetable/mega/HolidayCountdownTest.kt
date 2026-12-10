package com.sapuseven.untis.feature.timetable.mega

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HolidayCountdownTest {
	// Weihnachtsferien 2026: Mi 23.12. bis Di 5.1.2027
	private val christmas = LocalDate(2026, 12, 23)..LocalDate(2027, 1, 5)

	@Test
	fun countsOnlyWeekdays() {
		// Do 10.12. bis Di 22.12.: Do, Fr, Mo–Fr, Mo, Di = 9 Schultage
		assertEquals(9, schoolDaysUntil(LocalDate(2026, 12, 10), christmas.start, listOf(christmas)))
	}

	@Test
	fun skipsPublicHolidays() {
		val feiertag = LocalDate(2026, 12, 14)..LocalDate(2026, 12, 14)
		assertEquals(8, schoolDaysUntil(LocalDate(2026, 12, 10), christmas.start, listOf(christmas, feiertag)))
	}

	@Test
	fun weekendBeforeHolidaysIsZero() {
		val autumn = LocalDate(2026, 11, 2)..LocalDate(2026, 11, 6)
		assertEquals(0, schoolDaysUntil(LocalDate(2026, 10, 31), autumn.start, listOf(autumn)))
	}

	@Test
	fun backToSchoolAfterHolidays() {
		// Ferien enden Di 5.1. → Mi 6.1. ist wieder Schule
		assertEquals(LocalDate(2027, 1, 6), nextSchoolDay(christmas.endInclusive, listOf(christmas)))
		// Ferien enden Fr → Montag
		assertEquals(LocalDate(2026, 11, 9), nextSchoolDay(LocalDate(2026, 11, 6), emptyList()))
	}
}
