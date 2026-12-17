package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.model.region.GermanState
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HalfYearWeightingTest {
	private fun g(type: GradeType, v: Double) = Grade(id = 0, subject = "M", type = type, value = v, date = LocalDate(2027, 3, 1))

	@Test
	fun defaultsPerState() {
		assertEquals(HalfYearWeighting.EQUAL, HalfYearWeighting.forState(GermanState.HE))
		assertEquals(HalfYearWeighting.EQUAL, HalfYearWeighting.forState(null))
		assertEquals(HalfYearWeighting.SECOND_DOUBLE, HalfYearWeighting.forState(GermanState.RP))
		assertEquals(HalfYearWeighting.SECOND_DOUBLE, HalfYearWeighting.forState(GermanState.BB))
		// eigene Wahl gewinnt
		assertEquals(HalfYearWeighting.SECOND_ONLY, HalfYearWeighting.resolve("SECOND_ONLY", GermanState.RP))
		assertEquals(HalfYearWeighting.SECOND_DOUBLE, HalfYearWeighting.resolve("", GermanState.RP))
	}

	@Test
	fun combine() {
		assertEquals(2.5, HalfYearWeighting.EQUAL.combine(2.0, 3.0), 1e-9)
		assertEquals(8.0 / 3.0, HalfYearWeighting.SECOND_DOUBLE.combine(2.0, 3.0), 1e-9)
		assertEquals(3.0, HalfYearWeighting.SECOND_ONLY.combine(2.0, 3.0), 1e-9)
		assertEquals(3.0, HalfYearWeighting.EQUAL.combine(null, 3.0), 1e-9)
	}

	@Test
	fun neededGradeIncludesFirstHalf() {
		// 2. Halbjahr bisher nur eine 3 (schriftlich), 1. Halbjahr Schnitt 1,0
		val grades = listOf(g(GradeType.WRITTEN, 3.0))
		val alone = GradeCalculator.neededGrade(grades, mainSubject = true, written = true, targetReport = 2)
		val withFirst = GradeCalculator.neededGrade(grades, mainSubject = true, written = true, targetReport = 2,
			mix = YearMix(1.0, HalfYearWeighting.EQUAL))
		// Mit dem guten 1. Halbjahr reicht eine schlechtere Note als ohne
		assertTrue(alone is NeededGrade.AtLeast && withFirst is NeededGrade.AtLeast || withFirst is NeededGrade.Always)
		val a = (alone as NeededGrade.AtLeast).value
		val b = (withFirst as? NeededGrade.AtLeast)?.value ?: 6.0
		assertTrue(b > a, "mit 1. Halbjahr $b, ohne $a")
	}
}
