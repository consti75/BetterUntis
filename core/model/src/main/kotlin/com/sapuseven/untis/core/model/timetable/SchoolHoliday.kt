package com.sapuseven.untis.core.model.timetable

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** Ferien oder Feiertag (Start und Ende jeweils einschließlich). */
@Serializable
data class SchoolHoliday(
	val name: String,
	val start: LocalDate,
	val end: LocalDate,
) {
	operator fun contains(date: LocalDate) = date in start..end
}
