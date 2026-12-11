package com.sapuseven.untis.core.data.service

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/** MEGA Untis: Seitenzahl für weit entfernte Wochen (Statistik „Schuljahr“, Sprung zu einem Datum) */
class WeekLogicServiceImplTest {
	private val friday = object : Clock {
		override fun now() = Instant.parse("2026-12-11T12:00:00Z")
	}
	private val service = WeekLogicServiceImpl(friday, TimeZone.UTC)

	@Test
	fun schoolYearStartIsSeventeenWeeksBack() {
		// 10.08.2026 (Mo) bis Woche vom 07.12.2026 = 17 Wochen
		assertEquals(-17, service.pageIndexForDate(LocalDate(2026, 8, 10), defaultToNext = false))
		assertEquals(LocalDate(2026, 8, 10), service.dateRangeForPageIndex(-17).first)
	}

	@Test
	fun nearAndFarWeeks() {
		assertEquals(0, service.pageIndexForDate(LocalDate(2026, 12, 7), defaultToNext = false))
		assertEquals(-1, service.pageIndexForDate(LocalDate(2026, 12, 2), defaultToNext = false))
		assertEquals(-8, service.pageIndexForDate(LocalDate(2026, 10, 14), defaultToNext = false))
		assertEquals(4, service.pageIndexForDate(LocalDate(2027, 1, 4), defaultToNext = false))
	}
}
