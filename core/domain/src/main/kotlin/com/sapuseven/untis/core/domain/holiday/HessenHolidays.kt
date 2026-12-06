package com.sapuseven.untis.core.domain.holiday

import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Gesetzliche Feiertage in Hessen (berechnet, gilt für jedes Jahr). */
object HessenHolidays {
	fun forYear(year: Int): List<SchoolHoliday> {
		val easter = easterSunday(year)
		fun e(days: Int) = easter.plus(DatePeriod(days = days))
		fun day(name: String, date: LocalDate) = SchoolHoliday(name, date, date)
		return listOf(
			day("Neujahr", LocalDate(year, 1, 1)),
			day("Karfreitag", e(-2)),
			day("Ostermontag", e(1)),
			day("Tag der Arbeit", LocalDate(year, 5, 1)),
			day("Christi Himmelfahrt", e(39)),
			day("Pfingstmontag", e(50)),
			day("Fronleichnam", e(60)),
			day("Tag der Deutschen Einheit", LocalDate(year, 10, 3)),
			day("1. Weihnachtstag", LocalDate(year, 12, 25)),
			day("2. Weihnachtstag", LocalDate(year, 12, 26)),
		)
	}

	/** Ostersonntag nach der Gaußschen Osterformel (gregorianisch, anonyme Variante) */
	fun easterSunday(year: Int): LocalDate {
		val a = year % 19
		val b = year / 100
		val c = year % 100
		val d = b / 4
		val e = b % 4
		val f = (b + 8) / 25
		val g = (b - f + 1) / 3
		val h = (19 * a + b - d - g + 15) % 30
		val i = c / 4
		val k = c % 4
		val l = (32 + 2 * e + 2 * i - h - k) % 7
		val m = (a + 11 * h + 22 * l) / 451
		val month = (h + l - 7 * m + 114) / 31
		val day = ((h + l - 7 * m + 114) % 31) + 1
		return LocalDate(year, month, day)
	}
}
