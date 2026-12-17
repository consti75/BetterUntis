package com.sapuseven.untis.core.domain.assistant

import com.sapuseven.untis.core.model.grades.GradeType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AssistantLogicTest {
	// Donnerstag, 17.12.2026
	private val today = LocalDate(2026, 12, 17)

	@Test
	fun days() {
		assertEquals(LocalDate(2026, 12, 18), GermanDates.parseDay("morgen", today))
		assertEquals(LocalDate(2026, 12, 19), GermanDates.parseDay("übermorgen", today))
		assertEquals(LocalDate(2026, 12, 24), GermanDates.parseDay("nächste Woche Donnerstag", today))
		assertEquals(LocalDate(2026, 12, 23), GermanDates.parseDay("nächsten Mittwoch", today))
		assertEquals(LocalDate(2026, 12, 24), GermanDates.parseDay("nächsten Donnerstag", today))
		assertEquals(LocalDate(2026, 12, 18), GermanDates.parseDay("Freitag", today))
		assertEquals(LocalDate(2026, 12, 14), GermanDates.parseDay("Montag", today, preferPast = true))
		assertEquals(LocalDate(2027, 1, 12), GermanDates.parseDay("12.1.", today))
		assertEquals(LocalDate(2027, 3, 3), GermanDates.parseDay("3. März", today))
		assertEquals(LocalDate(2026, 12, 31), GermanDates.parseDay("in zwei Wochen", today))
		assertEquals(LocalDate(2026, 12, 20), GermanDates.parseDay("in 3 Tagen", today))
		assertNull(GermanDates.parseDay("irgendwann", today))
	}

	@Test
	fun ranges() {
		assertEquals(LocalDate(2026, 12, 21)..LocalDate(2026, 12, 27), GermanDates.parseRange("nächste Woche", today))
		assertEquals(today..LocalDate(2026, 12, 20), GermanDates.parseRange("diese Woche", today))
		assertEquals(LocalDate(2026, 12, 18)..LocalDate(2026, 12, 18), GermanDates.parseRange("morgen", today))
		assertEquals(today..LocalDate(2026, 12, 22), GermanDates.parseRange("bis Dienstag", today))
	}

	@Test
	fun periods() {
		assertEquals(5..6, GermanDates.parsePeriods("5./6."))
		assertEquals(3..3, GermanDates.parsePeriods("3. Stunde"))
		assertEquals(5..5, GermanDates.parsePeriods("in der fünften"))
	}

	@Test
	fun grades() {
		assertEquals(1.75, GradeParser.parseValue("2+"))
		assertEquals(3.25, GradeParser.parseValue("3-"))
		assertEquals(3.25, GradeParser.parseValue("eine drei minus"))
		assertEquals(2.0, GradeParser.parseValue("zwei"))
		assertEquals(1.25, GradeParser.parseValue("13 Punkte"))
		assertEquals(2.5, GradeParser.parseValue("2,5"))
		assertNull(GradeParser.parseValue("gut"))
		assertEquals(GradeType.WRITTEN, GradeParser.parseType("Klassenarbeit", GradeType.ORAL))
		assertEquals(GradeType.VOCAB, GradeParser.parseType("Vokabeltest", GradeType.ORAL))
		assertEquals(GradeType.SHORT_TEST, GradeParser.parseType("Test", GradeType.ORAL))
	}

	@Test
	fun subjects() {
		val list = listOf(
			SubjectRef("M", "Mathematik"), SubjectRef("PoWi", "Politik und Wirtschaft"), SubjectRef("SPO", "Sport"),
			SubjectRef("REV", "Evangelische Religion"), SubjectRef("E", "Englisch"), SubjectRef("BIO", "Biologie"),
		)
		assertEquals("M", SubjectMatcher.match("Mathe", list)?.short)
		assertEquals("PoWi", SubjectMatcher.match("Politik und Wirtschaft", list)?.short)
		assertEquals("PoWi", SubjectMatcher.match("Powi", list)?.short)
		assertEquals("SPO", SubjectMatcher.match("Sport", list)?.short)
		assertEquals("E", SubjectMatcher.match("englisch", list)?.short)
		assertEquals("BIO", SubjectMatcher.match("Bio", list)?.short)
		assertNull(SubjectMatcher.match("Chemie", list))
	}
}
