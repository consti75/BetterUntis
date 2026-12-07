package com.sapuseven.untis.feature.timetable.weekview

import com.sapuseven.untis.feature.timetable.details.isSameText
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class LessonHighlightTest {
	private fun event(id: Long, start: String, end: String, cancelled: Boolean = false) = WeekViewEvent(
		id = id,
		title = "M",
		eventStyle = EventStyle.ThemePrimary,
		start = LocalDateTime.parse(start),
		end = LocalDateTime.parse(end),
		data = "period",
		cancelled = cancelled,
	)

	private val events = listOf(
		event(1, "2026-12-07T08:00", "2026-12-07T08:45"),
		event(2, "2026-12-07T08:50", "2026-12-07T09:35"),
		event(3, "2026-12-07T09:50", "2026-12-07T10:35", cancelled = true),
		event(4, "2026-12-07T10:40", "2026-12-07T11:25"),
		event(5, "2026-12-08T08:00", "2026-12-08T08:45"),
	)

	@Test
	fun duringLesson_marksCurrentAndNext() {
		val result = computeLessonHighlights(events, LocalDateTime.parse("2026-12-07T08:10"))
		assertEquals(mapOf(1L to LessonHighlight.NOW, 2L to LessonHighlight.NEXT), result)
	}

	@Test
	fun inBreak_skipsCancelledLesson() {
		val result = computeLessonHighlights(events, LocalDateTime.parse("2026-12-07T09:40"))
		assertEquals(mapOf(4L to LessonHighlight.NEXT), result)
	}

	@Test
	fun afterSchool_nothing() {
		assertTrue(computeLessonHighlights(events, LocalDateTime.parse("2026-12-07T13:00")).isEmpty())
	}

	@Test
	fun beforeSchool_firstLessonIsNext() {
		val result = computeLessonHighlights(events, LocalDateTime.parse("2026-12-07T07:00"))
		assertEquals(mapOf(1L to LessonHighlight.NEXT), result)
	}

	@Test
	fun teacherNote_isRecognisedAsDuplicate() {
		val note = "Liebe 10c, Ich bin heute auf einem Klassenausflug. Bitte bearbeitet S. 12."
		assertTrue(isSameText("<p>Liebe 10c,&nbsp;Ich bin heute auf einem Klassenausflug.</p> Bitte bearbeitet S. 12.", note))
		assertTrue(isSameText(note.uppercase(), note))
		assertFalse(isSameText("Vertretung für Frau Müller", note))
		assertFalse(isSameText("Raumänderung", null))
	}

	@Test
	fun demo_usesTodayOrNextSchoolDay() {
		// Wochenende/Ferien davor → nächster Schultag; nur eine Stunde am 8.12. → die erste
		val next = demoHighlightTime(events.drop(1).filter { it.start.date.dayOfMonth == 8 }, LocalDateTime.parse("2026-12-06T15:00"))
		assertEquals(LocalDateTime.parse("2026-12-08T08:05"), next)
		val sameDay = demoHighlightTime(events, LocalDateTime.parse("2026-12-07T15:00"))
		assertEquals(LocalDateTime.parse("2026-12-07T08:55"), sameDay)
		assertEquals(
			mapOf(2L to LessonHighlight.NOW, 4L to LessonHighlight.NEXT),
			computeLessonHighlights(events, sameDay!!)
		)
	}
}
