package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeCalculatorTest {
	private fun grade(value: Double, type: GradeType) =
		Grade(id = 0, subject = "E", type = type, value = value, date = LocalDate(2026, 10, 1))

	@Test
	fun guessesMainSubjects() {
		assertTrue(GradeCalculator.guessMainSubject("E", "Englisch"))
		assertTrue(GradeCalculator.guessMainSubject("M", ""))
		assertTrue(GradeCalculator.guessMainSubject("D", "Deutsch"))
		assertTrue(GradeCalculator.guessMainSubject("F", "Französisch"))
		assertFalse(GradeCalculator.guessMainSubject("Sp", "Sport"))
		assertFalse(GradeCalculator.guessMainSubject("Ku", "Kunst"))
		assertFalse(GradeCalculator.guessMainSubject("G", "Geschichte"))
	}

	@Test
	fun ownChoiceWinsOverGuess() {
		val book = GradeBook(mainSubjects = mapOf("E" to false, "Ph" to true))
		assertFalse(GradeCalculator.isMainSubject(book, "E", "Englisch"))
		assertTrue(GradeCalculator.isMainSubject(book, "Ph", "Physik"))
	}

	@Test
	fun mainSubjectIsHalfAndHalf() {
		val avg = GradeCalculator.average(listOf(grade(2.0, GradeType.WRITTEN), grade(3.0, GradeType.ORAL)), mainSubject = true)
		assertEquals(2.5, avg.total!!, 0.0001)
	}

	@Test
	fun sideSubjectIsSeventyPercentOral() {
		val avg = GradeCalculator.average(listOf(grade(1.0, GradeType.WRITTEN), grade(3.0, GradeType.ORAL)), mainSubject = false)
		// 30 % × 1 + 70 % × 3 = 2,4
		assertEquals(2.4, avg.total!!, 0.0001)
	}

	@Test
	fun vocabTestCountsAsOral() {
		val avg = GradeCalculator.average(
			listOf(grade(2.0, GradeType.ORAL), grade(4.0, GradeType.VOCAB), grade(1.0, GradeType.WRITTEN)),
			mainSubject = true
		)
		assertEquals(3.0, avg.oral!!, 0.0001)
		assertEquals(1.0, avg.written!!, 0.0001)
		assertEquals(2.0, avg.total!!, 0.0001)
	}

	@Test
	fun onlyOneKindUsesThatAverage() {
		val avg = GradeCalculator.average(listOf(grade(2.0, GradeType.ORAL), grade(3.0, GradeType.ORAL)), mainSubject = true)
		assertNull(avg.written)
		assertEquals(2.5, avg.total!!, 0.0001)
		assertNull(GradeCalculator.average(emptyList(), true).total)
	}

	@Test
	fun reportGradeRounding() {
		assertEquals("2", GradeCalculator.reportGrade(2.3))
		assertEquals("3", GradeCalculator.reportGrade(2.6))
		assertEquals("2–3", GradeCalculator.reportGrade(2.5))
		assertEquals("1", GradeCalculator.reportGrade(0.75))
	}

	@Test
	fun formatsTendencies() {
		assertEquals("2+", GradeCalculator.format(1.75))
		assertEquals("2-", GradeCalculator.format(2.25))
		assertEquals("3", GradeCalculator.format(3.0))
		// „zwischen 2 und 3“ – zählt als 2,5
		assertEquals("2–3", GradeCalculator.format(2.5))
		assertEquals("1–2", GradeCalculator.format(1.5))
		assertEquals("2,40", GradeCalculator.format(2.4))
	}

	@Test
	fun neededGradeForTarget() {
		// Nebenfach: mündlich 2, 2 – schriftlich 3 → Schnitt 2,3
		val grades = listOf(grade(2.0, GradeType.ORAL), grade(2.0, GradeType.ORAL), grade(3.0, GradeType.WRITTEN))
		assertEquals(NeededGrade.AtLeast(4.25), GradeCalculator.neededGrade(grades, mainSubject = false, written = true, targetReport = 2))
		assertEquals(NeededGrade.Always, GradeCalculator.neededGrade(grades, mainSubject = false, written = true, targetReport = 3))
		val impossible = GradeCalculator.neededGrade(grades, mainSubject = false, written = true, targetReport = 1)
		assertTrue(impossible is NeededGrade.Impossible)
		assertEquals(2.0, (impossible as NeededGrade.Impossible).bestAverage, 0.001)
		assertFalse(GradeCalculator.gradeSteps.any { kotlin.math.abs(it % 1.0 - 0.5) < 0.001 })
	}

	@Test
	fun neededGradeForWrittenAndOralTogether() {
		// Nebenfach (30 % schriftlich): schriftlich 4, mündlich 3 → Schnitt 3,3
		val grades = listOf(grade(4.0, GradeType.WRITTEN), grade(3.0, GradeType.ORAL))
		// Beide gleich: mit zwei Zweien → schriftl. 3, mündl. 2,5 → 2,65 → reicht nicht für eine 2
		val both = GradeCalculator.neededGradeBoth(grades, mainSubject = false, targetReport = 2)
		assertTrue(both is NeededGrade.AtLeast)
		val value = (both as NeededGrade.AtLeast).value
		assertTrue(GradeCalculator.averageWithBoth(grades, false, value, value) < 2.5)
		// Schlechter als „value“ reicht nicht mehr
		val next = GradeCalculator.gradeSteps.first { it > value }
		assertTrue(GradeCalculator.averageWithBoth(grades, false, next, next) >= 2.5)
		// Mit einer 1 in der Arbeit reicht mündlich eine schlechtere Note als mit einer 3
		val oralWith1 = GradeCalculator.neededOralWith(grades, false, 1.0, 3)
		val oralWith3 = GradeCalculator.neededOralWith(grades, false, 3.0, 3)
		assertTrue(oralWith1 is NeededGrade.AtLeast || oralWith1 == NeededGrade.Always)
		if (oralWith1 is NeededGrade.AtLeast && oralWith3 is NeededGrade.AtLeast) assertTrue(oralWith1.value >= oralWith3.value)
	}
}
