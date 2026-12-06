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
}
