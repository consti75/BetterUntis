package com.sapuseven.untis.glance

import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearPayload
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDaySelectorTest {
	private fun lesson(start: String, end: String, title: String) = WearLesson(start = start, end = end, title = title)

	private val payload = WearPayload(
		generatedAt = 0,
		days = listOf(
			WearDay("2026-12-10", lessons = listOf(lesson("08:00", "08:45", "D"), lesson("08:45", "09:30", "M"), lesson("09:50", "10:35", "E"))),
			WearDay("2026-12-11", lessons = listOf(lesson("08:00", "08:45", "BIO"))),
			WearDay("2026-12-23", holiday = "Weihnachtsferien"),
		)
	)

	private fun at(date: String, time: String) = LocalDateTime(LocalDate.parse(date), LocalTime.parse(time))

	@Test
	fun showsRemainingLessonsOfToday() {
		val day = WidgetDaySelector.select(payload, at("2026-12-10", "09:11"))!!
		assertTrue(day.isToday)
		assertEquals(listOf("M", "E"), day.lessons.map { it.lesson.title })
		assertTrue(day.lessons[0].isCurrent)
		assertFalse(day.lessons[1].isCurrent)
	}

	@Test
	fun switchesToNextSchoolDayAfterLastLesson() {
		val day = WidgetDaySelector.select(payload, at("2026-12-10", "10:40"))!!
		assertFalse(day.isToday)
		assertEquals(LocalDate(2026, 12, 11), day.date)
		assertEquals(listOf("BIO"), day.lessons.map { it.lesson.title })
	}

	@Test
	fun showsHolidays() {
		val day = WidgetDaySelector.select(payload, at("2026-12-12", "12:00"))!!
		assertEquals("Weihnachtsferien", day.holiday)
	}

	@Test
	fun nothingLeft() {
		assertNull(WidgetDaySelector.select(payload, at("2026-12-24", "12:00")))
	}
}
