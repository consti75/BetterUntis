package com.sapuseven.untis.core.data.mapper

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarEntryDetailParserTest {
	private val start = LocalDateTime.parse("2026-12-01T08:00")
	private val end = LocalDateTime.parse("2026-12-01T08:45")

	@Test
	fun parsesTopicAndHomework() {
		val body = """
			{"calendarEntries":[{"id":4711,"startDateTime":"2026-12-01T08:00:00","endDateTime":"2026-12-01T08:45:00",
			"teachingContent":"Der Ohm´sche Widerstand","teachingContentFiles":[],"notesAll":null,
			"homeworks":[{"id":56281,"text":"AB Seite 3<br>Nr. 1&amp;2","remark":"","dateTime":"2026-12-01T00:00:00",
			"dueDateTime":"2026-12-08T23:59:00","completed":false,"attachments":[]}]}]}
		""".trimIndent()
		val details = CalendarEntryDetailParser.parse(body, 4711, start, end)
		assertEquals("Der Ohm´sche Widerstand", details.topic)
		assertEquals(1, details.homeworks.size)
		val hw = details.homeworks.single()
		assertEquals("AB Seite 3\nNr. 1&2", hw.text)
		assertNull(hw.remark)
		assertEquals(LocalDate(2026, 12, 1), hw.assigned)
		assertEquals(LocalDate(2026, 12, 8), hw.due)
	}

	@Test
	fun doubleLessonUsesMatchingSingleEntry() {
		val body = """
			{"calendarEntries":[{"id":1,"startDateTime":"2026-12-01T08:00:00","endDateTime":"2026-12-01T09:30:00",
			"teachingContent":"Gesamt","singleEntries":[
			 {"startDateTime":"2026-12-01T08:00:00","endDateTime":"2026-12-01T08:45:00","teachingContent":"Teil 1"},
			 {"startDateTime":"2026-12-01T08:45:00","endDateTime":"2026-12-01T09:30:00","teachingContent":"Teil 2"}]}]}
		""".trimIndent()
		val second = CalendarEntryDetailParser.parse(body, 99, LocalDateTime.parse("2026-12-01T08:45"), LocalDateTime.parse("2026-12-01T09:30"))
		assertEquals("Teil 2", second.topic)
	}

	@Test
	fun filtersParallelLessonsBySubject() {
		val body = """
			{"calendarEntries":[
			 {"startDateTime":"2026-12-01T08:00","endDateTime":"2026-12-01T08:45","subject":{"shortName":"PH"},"teachingContent":"Strom"},
			 {"startDateTime":"2026-12-01T08:00","endDateTime":"2026-12-01T08:45","subject":{"shortName":"CH"},"teachingContent":"Säuren"}]}
		""".trimIndent()
		assertEquals("Säuren", CalendarEntryDetailParser.parse(body, 5, start, end, setOf("CH")).topic)
	}

	@Test
	fun emptyOrBrokenBody() {
		assertNull(CalendarEntryDetailParser.parse("{}", 1, start, end).topic)
		assertTrue(CalendarEntryDetailParser.parse("kaputt", 1, start, end).homeworks.isEmpty())
		assertNull(CalendarEntryDetailParser.parse("""{"calendarEntries":[{"teachingContent":{"text":"<p> </p>"}}]}""", 1, start, end).topic)
	}
}
