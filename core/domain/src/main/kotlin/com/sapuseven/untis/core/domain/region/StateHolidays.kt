package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.region.GermanState.BB
import com.sapuseven.untis.core.model.region.GermanState.BE
import com.sapuseven.untis.core.model.region.GermanState.BW
import com.sapuseven.untis.core.model.region.GermanState.BY
import com.sapuseven.untis.core.model.region.GermanState.HB
import com.sapuseven.untis.core.model.region.GermanState.HE
import com.sapuseven.untis.core.model.region.GermanState.HH
import com.sapuseven.untis.core.model.region.GermanState.MV
import com.sapuseven.untis.core.model.region.GermanState.NI
import com.sapuseven.untis.core.model.region.GermanState.NW
import com.sapuseven.untis.core.model.region.GermanState.RP
import com.sapuseven.untis.core.model.region.GermanState.SH
import com.sapuseven.untis.core.model.region.GermanState.SL
import com.sapuseven.untis.core.model.region.GermanState.SN
import com.sapuseven.untis.core.model.region.GermanState.ST
import com.sapuseven.untis.core.model.region.GermanState.TH
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Gesetzliche Feiertage je Bundesland (MEGA Untis), berechnet für jedes Jahr.
 * Nur landesweite Feiertage – solche, die nur in einzelnen Gemeinden gelten
 * (z. B. Mariä Himmelfahrt in Teilen Bayerns), fehlen absichtlich.
 */
object StateHolidays {
	fun forYear(state: GermanState, year: Int): List<SchoolHoliday> {
		val easter = easterSunday(year)
		fun e(days: Int) = easter.plus(DatePeriod(days = days))
		fun day(name: String, date: LocalDate) = SchoolHoliday(name, date, date)
		val list = mutableListOf(
			day("Neujahr", LocalDate(year, 1, 1)),
			day("Karfreitag", e(-2)),
			day("Ostermontag", e(1)),
			day("Tag der Arbeit", LocalDate(year, 5, 1)),
			day("Christi Himmelfahrt", e(39)),
			day("Pfingstmontag", e(50)),
			day("Tag der Deutschen Einheit", LocalDate(year, 10, 3)),
			day("1. Weihnachtstag", LocalDate(year, 12, 25)),
			day("2. Weihnachtstag", LocalDate(year, 12, 26)),
		)
		if (state in setOf(BW, BY, ST)) list += day("Heilige Drei Könige", LocalDate(year, 1, 6))
		if (state == BE && year >= 2019 || state == MV && year >= 2023) list += day("Internationaler Frauentag", LocalDate(year, 3, 8))
		if (state in setOf(BW, BY, HE, NW, RP, SL)) list += day("Fronleichnam", e(60))
		if (state == SL) list += day("Mariä Himmelfahrt", LocalDate(year, 8, 15))
		if (state == TH && year >= 2019) list += day("Weltkindertag", LocalDate(year, 9, 20))
		if (state in setOf(BB, MV, SN, ST, TH) || state in setOf(HB, HH, NI, SH) && year >= 2018) list += day("Reformationstag", LocalDate(year, 10, 31))
		if (state in setOf(BW, BY, NW, RP, SL)) list += day("Allerheiligen", LocalDate(year, 11, 1))
		if (state == SN) list += day("Buß- und Bettag", repentanceDay(year))
		return list.sortedBy { it.start }
	}

	/** Buß- und Bettag: der Mittwoch vor dem 23. November */
	fun repentanceDay(year: Int): LocalDate {
		var d = LocalDate(year, 11, 22)
		while (d.dayOfWeek != DayOfWeek.WEDNESDAY) d = d.minus(DatePeriod(days = 1))
		return d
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
		val day = (h + l - 7 * m + 114) % 31 + 1
		return LocalDate(year, month, day)
	}
}
