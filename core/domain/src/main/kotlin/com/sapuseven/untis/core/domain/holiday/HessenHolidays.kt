package com.sapuseven.untis.core.domain.holiday

import com.sapuseven.untis.core.domain.region.StateHolidays
import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.LocalDate

/** Gesetzliche Feiertage in Hessen – jetzt ein Sonderfall von [StateHolidays]. */
object HessenHolidays {
	fun forYear(year: Int): List<SchoolHoliday> = StateHolidays.forYear(GermanState.HE, year)

	fun easterSunday(year: Int): LocalDate = StateHolidays.easterSunday(year)
}
