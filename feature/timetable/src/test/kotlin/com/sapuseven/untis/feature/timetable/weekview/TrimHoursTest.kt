package com.sapuseven.untis.feature.timetable.weekview

import com.sapuseven.untis.core.model.timetable.TimeGridUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal class TrimHoursTest {
	private val hours = (0 until 10).map {
		val start = LocalTime(7 + it, 0)
		TimeGridUnit("${it + 1}", start, LocalTime(7 + it, 45))
	}

	private fun event(start: String, end: String) = WeekViewEvent(
		id = 1,
		title = "M",
		eventStyle = EventStyle.ThemePrimary,
		start = LocalDateTime.parse(start),
		end = LocalDateTime.parse(end),
		data = "period",
	)

	@Test
	fun trimsEmptyHoursAtStartAndEnd() {
		val result = trimToUsedHours(
			hours,
			listOf(event("2026-12-07T08:00", "2026-12-07T08:45"), event("2026-12-08T11:00", "2026-12-08T12:45"))
		)
		assertEquals(listOf("2", "3", "4", "5", "6"), result.map { it.label })
	}

	@Test
	fun keepsListWhenAllHoursUsedOrNoEvents() {
		assertSame(hours, trimToUsedHours(hours, emptyList<WeekViewEvent<String>>()))
		assertSame(hours, trimToUsedHours(hours, listOf(event("2026-12-07T07:00", "2026-12-07T16:45"))))
	}
}
