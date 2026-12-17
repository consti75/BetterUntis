package com.sapuseven.untis.core.ui.mega

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MegaSeasonTest {
	@Test
	fun christmasOnlyOn24To26December() {
		assertNull(MegaSeasons.at(12, 23, 20))
		assertEquals(MegaSeason.CHRISTMAS, MegaSeasons.at(12, 24, 0))
		assertEquals(MegaSeason.CHRISTMAS, MegaSeasons.at(12, 26, 23))
		assertNull(MegaSeasons.at(12, 27, 8))
	}

	@Test
	fun newYearOnSilvesterAndNewYearsNight() {
		assertNull(MegaSeasons.at(12, 30, 23))
		assertEquals(MegaSeason.NEW_YEAR, MegaSeasons.at(12, 31, 0))
		assertEquals(MegaSeason.NEW_YEAR, MegaSeasons.at(12, 31, 23))
		assertEquals(MegaSeason.NEW_YEAR, MegaSeasons.at(1, 1, 5))
		assertNull(MegaSeasons.at(1, 1, 6))
		assertNull(MegaSeasons.at(1, 2, 0))
	}

	@Test
	fun nothingOtherwise() {
		assertNull(MegaSeasons.at(10, 31, 20))
		assertNull(MegaSeasons.at(6, 15, 12))
	}
}
