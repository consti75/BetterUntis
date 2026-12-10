package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenSubjectsTest {
	private fun subject(short: String, replaced: Boolean = false) =
		Element(short.hashCode().toLong(), ElementType.SUBJECT, short, short, replaced = replaced, timetableAllowed = true)

	private fun period(vararg elements: Element) = Period(
		id = 1, lessonId = 1,
		startDateTime = LocalDateTime(2026, 12, 10, 8, 0),
		endDateTime = LocalDateTime(2026, 12, 10, 8, 45),
		foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
		elements = elements.toList(),
	)

	@Test
	fun hidesLessonWhenAllSubjectsHidden() {
		assertTrue(period(subject("REL")).isHiddenBy(setOf("REL", "ETH")))
	}

	@Test
	fun keepsLessonWithVisibleSubject() {
		assertFalse(period(subject("REL"), subject("M")).isHiddenBy(setOf("REL")))
		assertFalse(period(subject("M")).isHiddenBy(emptySet()))
	}

	@Test
	fun keepsLessonsWithoutSubject() {
		assertFalse(period().isHiddenBy(setOf("REL")))
	}

	@Test
	fun usesCurrentSubjectOnSubstitution() {
		// Ausgeblendetes Fach wurde durch ein sichtbares ersetzt → Stunde bleibt sichtbar
		assertFalse(period(subject("REL", replaced = true), subject("M")).isHiddenBy(setOf("REL")))
		// Sichtbares Fach wurde durch ein ausgeblendetes ersetzt → ausgeblendet
		assertTrue(period(subject("M", replaced = true), subject("REL")).isHiddenBy(setOf("REL")))
	}
}
