package com.sapuseven.untis.core.data.repository

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class HolidayParseTest {
	@Test
	fun parsesAppDataHolidays() {
		val body = """{"currentSchoolYear":{},"holidays":[
			{"id":1,"name":"Weihn","longName":"Weihnachtsferien","start":"2026-12-21T00:00:00","end":"2027-01-09T23:59:59","bookable":false},
			{"id":2,"name":"Tag der Arbeit","startDate":"2027-05-01","endDate":"2027-05-01"},
			{"id":3,"name":"kaputt"}
		]}"""
		val result = HolidayRepositoryImpl.parseAppDataHolidays(body)
		assertEquals(2, result.size)
		assertEquals("Weihnachtsferien", result[0].name)
		assertEquals(LocalDate(2026, 12, 21), result[0].start)
		assertEquals(LocalDate(2027, 1, 9), result[0].end)
		assertEquals(LocalDate(2027, 5, 1), result[1].start)
	}

	private fun h(name: String, start: String, end: String, long: Boolean) =
		NamedHoliday(com.sapuseven.untis.core.model.timetable.SchoolHoliday(name, LocalDate.parse(start), LocalDate.parse(end)), long)

	@Test
	fun mergesDuplicateHolidays() {
		val result = HolidayRepositoryImpl.mergeDuplicates(
			listOf(
				h("Osterferiern", "2027-03-22", "2027-04-02", long = false),
				h("Osterferien", "2027-03-22", "2027-04-02", long = true),
				h("Tag nach Christi Him", "2027-05-07", "2027-05-07", long = false),
				h("Tag nach Christi Himmelfahrt", "2027-05-07", "2027-05-07", long = true),
				h("Tag nach Fronleichna", "2027-05-28", "2027-05-28", long = false),
				h("Tag nach Fronleichnam", "2027-05-28", "2027-05-28", long = false),
				h("Sommerferien", "2027-06-28", "2027-08-06", long = true),
				h("Sommerferien", "2027-06-26", "2027-08-08", long = false),
				h("Tag der Deutschen Einheit", "2027-10-03", "2027-10-03", long = true),
				h("Herbstferien", "2027-10-04", "2027-10-15", long = true),
			)
		)
		assertEquals(
			listOf("Osterferien", "Tag nach Christi Himmelfahrt", "Tag nach Fronleichnam", "Sommerferien", "Tag der Deutschen Einheit", "Herbstferien"),
			result.map { it.name }
		)
		assertEquals(LocalDate(2027, 6, 26), result[3].start)
		assertEquals(LocalDate(2027, 8, 8), result[3].end)
	}
}
