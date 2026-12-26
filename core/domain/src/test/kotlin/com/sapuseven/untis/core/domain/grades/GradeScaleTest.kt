package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GradeScaleTest {
	private val points = GradeScale.POINTS

	private fun p(value: Double, type: GradeType = GradeType.ORAL) =
		Grade(1, "M", "Mathe", type, value, LocalDate(2026, 10, 1), points = true)

	private fun n(value: Double, type: GradeType = GradeType.ORAL) =
		Grade(1, "M", "Mathe", type, value, LocalDate(2026, 10, 1))

	@Test
	fun pointsMatchTheOfficialTable() {
		val expected = listOf("6", "5-", "5", "5+", "4-", "4", "4+", "3-", "3", "3+", "2-", "2", "2+", "1-", "1", "1+")
		assertEquals(expected, (0..15).map { GradeScale.noteOf(it) })
	}

	@Test
	fun everyPointSurvivesTheWayThereAndBack() =
		(0..15).forEach { assertEquals(it.toDouble(), GradeScale.notesToPoints(GradeScale.pointsToNotes(it.toDouble()))) }

	@Test
	fun notesBecomePoints() {
		assertEquals(12.0, points.valueOf(n(1.75)))
		assertEquals(11.0, points.valueOf(n(2.0)))
		assertEquals(10.0, points.valueOf(n(2.25)))
		assertEquals(9.5, points.valueOf(n(2.5)))
		assertEquals(14.0, points.valueOf(n(1.0)))
		assertEquals(0.0, points.valueOf(n(6.0)))
		assertEquals(2.5, GradeScale.NOTES.valueOf(p(9.5)))
		assertEquals(0.75, GradeScale.NOTES.valueOf(p(15.0)))
	}

	@Test
	fun writtenCountsHalfOrOneThird() {
		val grades = listOf(p(12.0, GradeType.WRITTEN), p(6.0))
		assertEquals(9.0, GradeCalculator.average(grades, true, points).total)
		val third = GradeCalculator.average(grades, false, points)
		assertEquals(8.0, third.total)
		assertEquals(33, third.writtenWeight)
		assertEquals(67, third.oralWeight)
	}

	@Test
	fun notesAreCalculatedAsBefore() {
		val grades = listOf(n(2.0, GradeType.WRITTEN), n(3.0))
		assertEquals(2.5, GradeCalculator.average(grades, true).total)
		assertEquals(2.7, GradeCalculator.average(grades, false).total!!, 0.0001)
	}

	@Test
	fun reportPointsAndNote() {
		assertEquals("11", points.report(11.33))
		assertEquals("10–11", points.report(10.5))
		assertEquals("0", points.report(0.2))
		assertEquals("2", GradeScale.noteOf(GradeScale.reportPoints(10.5)))
		assertEquals("2–3", GradeScale.noteOf(GradeScale.reportPoints(9.5)))
		assertEquals("9–10", points.format(9.5))
		assertEquals("11", points.format(11.0))
		assertEquals(2.0, points.asNote(11.0))
		assertEquals(1.0, points.asNote(15.0))
	}

	@Test
	fun neededPoints() {
		val grades = listOf(p(8.0, GradeType.WRITTEN), p(8.0))
		// (8 + x) / 2 schriftlich, die Hälfte zählt: für 9 Punkte muss der Schnitt über 8,5 liegen → x > 10
		assertEquals(NeededGrade.AtLeast(11.0), GradeCalculator.neededGrade(grades, true, written = true, targetReport = 9, scale = points))
		assertEquals(NeededGrade.Always, GradeCalculator.neededGrade(grades, true, written = true, targetReport = 5, scale = points))
		// selbst 15: (11,5 + 8) / 2 = 9,75
		assertEquals(NeededGrade.Impossible(9.75), GradeCalculator.neededGrade(grades, true, written = true, targetReport = 12, scale = points))
		assertEquals(NeededGrade.AtLeast(10.0), GradeCalculator.neededGradeBoth(grades, true, targetReport = 9, scale = points))
	}

	@Test
	fun scaleIsKeptPerSchoolYear() {
		val book = GradeBook().withScale(2026, points, currentYear = 2026)
		assertEquals(GradeScale.NOTES, book.scaleOf(2025))
		assertEquals(points, book.scaleOf(2026))
		// neues Schuljahr übernimmt die letzte Einstellung
		assertEquals(points, book.scaleOf(2027))
		// ein altes Jahr umstellen ändert die Jahre danach nicht
		val old = GradeBook().withScale(2024, points, currentYear = 2026)
		assertEquals(listOf(false, true, false, false), (2023..2026).map { old.scaleOf(it) == points })
		val back = book.withScale(2026, GradeScale.NOTES, currentYear = 2026)
		assertEquals(GradeScale.NOTES, back.scaleOf(2026))
	}

	@Test
	fun weightIsKeptPerHalfYear() {
		val e1 = HalfYearPeriod(2026, 1)
		val q1 = HalfYearPeriod(2027, 1)
		val book = GradeBook().withMain(points, q1, "PH", true)
		assertFalse(book.isMain(points, e1, "PH", "Physik"))
		assertTrue(book.isMain(points, q1, "PH", "Physik"))
		assertTrue(book.isMain(points, HalfYearPeriod(2027, 2), "PH", "Physik"))
		// Noten-Schuljahre merken davon nichts
		assertFalse(book.isMain(GradeScale.NOTES, q1, "PH", "Physik"))
	}

	@Test
	fun guessesCourses() {
		assertTrue(GradeCalculator.guessHalfWritten("PH-LK1", "Physik"))
		assertTrue(GradeCalculator.guessHalfWritten("BIO", "Biologie Leistungskurs"))
		assertTrue(GradeCalculator.guessHalfWritten("mGK2", "Mathematik"))
		assertFalse(GradeCalculator.guessHalfWritten("E-GK", "Englisch"))
		assertTrue(GradeCalculator.guessHalfWritten("E", "Englisch"))
		assertFalse(GradeCalculator.guessHalfWritten("G", "Geschichte"))
	}
}
