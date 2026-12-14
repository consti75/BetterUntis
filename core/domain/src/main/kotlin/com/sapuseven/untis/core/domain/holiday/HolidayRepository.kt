package com.sapuseven.untis.core.domain.holiday

import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import com.sapuseven.untis.core.model.user.User

interface HolidayRepository {
	/** Ferien und Feiertage der Schule (von Untis), ergänzt um die gesetzlichen Feiertage des Bundeslands der Schule. */
	suspend fun getHolidays(user: User): List<SchoolHoliday>
}
