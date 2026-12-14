package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionTest {
	@Test
	fun detectsStateFromPostalCode() {
		assertEquals(GermanState.HE, GermanStateDetector.detect("Kalterer Str. 4, 64625 Bensheim"))
		assertEquals(GermanState.BE, GermanStateDetector.detect("10115 Berlin"))
		assertEquals(GermanState.BY, GermanStateDetector.detect("Musterweg 1, 80331 München"))
		assertEquals(GermanState.NW, GermanStateDetector.detect("50667 Köln"))
		assertEquals(GermanState.SN, GermanStateDetector.detect("01067 Dresden"))
		assertEquals(GermanState.HH, GermanStateDetector.detect("20095 Hamburg"))
		assertEquals(GermanState.BW, GermanStateDetector.detect("70173 Stuttgart"))
	}

	@Test
	fun detectsStateFromNames() {
		assertEquals(GermanState.ST, GermanStateDetector.detect("Gymnasium, Magdeburg, Sachsen-Anhalt"))
		assertEquals(GermanState.SN, GermanStateDetector.detect("Sachsen"))
		assertEquals(GermanState.HE, GermanStateDetector.detect("Frankfurt am Main"))
		assertEquals(GermanState.BE, GermanStateDetector.detect("Berlin"))
	}

	@Test
	fun foreignAndEmptyAreUnknown() {
		assertNull(GermanStateDetector.detect("Hauptplatz 1, 1010 Wien, Österreich"))
		assertNull(GermanStateDetector.detect(""))
		assertNull(GermanStateDetector.detect(null))
	}

	@Test
	fun stateHolidays() {
		fun names(state: GermanState, year: Int) = StateHolidays.forYear(state, year).associate { it.name to it.start }
		assertEquals(LocalDate(2027, 5, 27), names(GermanState.HE, 2027)["Fronleichnam"])
		assertFalse("Fronleichnam" in names(GermanState.BE, 2027))
		assertEquals(LocalDate(2027, 3, 8), names(GermanState.BE, 2027)["Internationaler Frauentag"])
		assertEquals(LocalDate(2026, 11, 18), names(GermanState.SN, 2026)["Buß- und Bettag"])
		assertEquals(LocalDate(2027, 11, 17), names(GermanState.SN, 2027)["Buß- und Bettag"])
		assertTrue("Reformationstag" in names(GermanState.NI, 2027))
		assertTrue("Allerheiligen" in names(GermanState.BY, 2027))
		assertTrue("Weltkindertag" in names(GermanState.TH, 2027))
		assertEquals(LocalDate(2027, 3, 28), StateHolidays.easterSunday(2027))
	}

	@Test
	fun reportDays() {
		// Hessen: letzter Schultag vor dem ersten Montag im Februar
		assertEquals(LocalDate(2027, 1, 29), HalfYearCalendar.reportDay(GermanState.HE, 2026).date)
		assertEquals(LocalDate(2028, 2, 4), HalfYearCalendar.reportDay(GermanState.HE, 2027).date)
		assertEquals(LocalDate(2026, 1, 30), HalfYearCalendar.reportDay(GermanState.HE, 2025).date)
		// amtliche Termine
		assertEquals(HalfYearCalendar.ReportDay(LocalDate(2027, 2, 12), true), HalfYearCalendar.reportDay(GermanState.NW, 2026))
		assertEquals(LocalDate(2029, 1, 31), HalfYearCalendar.reportDay(GermanState.NI, 2028).date)
		assertEquals(LocalDate(2027, 2, 19), HalfYearCalendar.reportDay(GermanState.BY, 2026).date)
		// Bayern nach Regel: Freitag der 2. vollen Schulwoche im Februar (Frühjahrsferien zählen nicht)
		val bavarianBreak = listOf(SchoolHoliday("Frühjahrsferien", LocalDate(2027, 2, 8), LocalDate(2027, 2, 12)))
		assertEquals(LocalDate(2027, 2, 19), HalfYearCalendar.reportDay(GermanState.BY, 2026, bavarianBreak).date)
		// Berlin 2028/29: letzter Schultag vor den Winterferien (29.1.–3.2.2029)
		val winter = listOf(SchoolHoliday("Winterferien", LocalDate(2029, 1, 29), LocalDate(2029, 2, 3)))
		assertEquals(LocalDate(2029, 1, 26), HalfYearCalendar.reportDay(GermanState.BE, 2028, winter).date)
		// Regel: letzter Freitag im Januar
		assertEquals(LocalDate(2027, 1, 29), HalfYearCalendar.reportDay(GermanState.RP, 2026).date)
	}

	@Test
	fun halves() {
		assertEquals(1, HalfYearCalendar.halfOf(LocalDate(2027, 1, 29), GermanState.HE))
		assertEquals(2, HalfYearCalendar.halfOf(LocalDate(2027, 2, 1), GermanState.HE))
		assertEquals(1, HalfYearCalendar.halfOf(LocalDate(2026, 9, 1), GermanState.HE))
		assertEquals(2026, HalfYearCalendar.schoolYearOf(LocalDate(2027, 3, 1)))
		assertEquals(2026, HalfYearCalendar.schoolYearOf(LocalDate(2026, 8, 1)))
		// eigenes Datum hat Vorrang
		assertEquals(1, HalfYearCalendar.halfOf(LocalDate(2027, 2, 3), GermanState.HE, override = LocalDate(2027, 2, 5)))
	}
}
