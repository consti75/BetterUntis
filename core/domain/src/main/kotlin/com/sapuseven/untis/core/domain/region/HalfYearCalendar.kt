package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Halbjahre eines Schuljahres (MEGA Untis): Wann gibt es das Halbjahreszeugnis?
 * Alles nach diesem Tag gehört zum 2. Halbjahr.
 *
 * Quellen der festen Termine:
 * - Nordrhein-Westfalen: BASS 12-65 Nr. 1 (Ferienordnung, Stand RdErl. 14.10.2024)
 * - Niedersachsen: Ferienordnung 2024/25 bis 2029/30 (RdErl. 18.11.2022)
 * - Bayern, Berlin, Brandenburg, Sachsen, Sachsen-Anhalt: jeweilige Ferien- bzw. Schuljahresordnung
 * Sonst gilt die Regel des Landes (z. B. Hessen: letzter Schultag vor dem ersten Montag im Februar).
 */
object HalfYearCalendar {
	/**
	 * @property date Tag des Halbjahreszeugnisses
	 * @property official true = amtlicher Termin, false = nach der Regel des Landes berechnet
	 */
	data class ReportDay(val date: LocalDate, val official: Boolean)

	/** Schuljahr eines Datums: das Jahr, in dem es (ab August) beginnt */
	fun schoolYearOf(date: LocalDate): Int = if (date.month.ordinal >= Month.AUGUST.ordinal) date.year else date.year - 1

	private val official: Map<GermanState, Map<Int, LocalDate>> = mapOf(
		GermanState.NW to mapOf(
			2025 to LocalDate(2026, 2, 6), 2026 to LocalDate(2027, 2, 12), 2027 to LocalDate(2028, 2, 4),
			2028 to LocalDate(2029, 1, 26), 2029 to LocalDate(2030, 1, 25),
		),
		GermanState.NI to mapOf(
			2024 to LocalDate(2025, 1, 31), 2025 to LocalDate(2026, 1, 30), 2026 to LocalDate(2027, 1, 29),
			2027 to LocalDate(2028, 1, 28), 2028 to LocalDate(2029, 1, 31), 2029 to LocalDate(2030, 1, 30),
		),
		GermanState.BY to mapOf(2026 to LocalDate(2027, 2, 19), 2027 to LocalDate(2028, 2, 18)),
		GermanState.BE to mapOf(2026 to LocalDate(2027, 1, 29), 2027 to LocalDate(2028, 1, 28)),
		GermanState.BB to mapOf(2026 to LocalDate(2027, 1, 29)),
		GermanState.SN to mapOf(2026 to LocalDate(2027, 2, 5)),
		GermanState.ST to mapOf(2026 to LocalDate(2027, 1, 29), 2027 to LocalDate(2028, 2, 4)),
	)

	/** Länder, in denen direkt nach dem Halbjahreszeugnis Winter- oder Zeugnisferien beginnen */
	private val breakAfterReport = setOf(
		GermanState.BE, GermanState.BB, GermanState.HB, GermanState.HH, GermanState.MV,
		GermanState.NI, GermanState.SN, GermanState.ST, GermanState.TH,
	)

	/**
	 * Tag des Halbjahreszeugnisses im Schuljahr, das im Sommer [schoolYear] beginnt.
	 * [holidays] (Ferien der Schule aus Untis) helfen bei Ländern ohne festen Termin.
	 */
	fun reportDay(state: GermanState?, schoolYear: Int, holidays: List<SchoolHoliday> = emptyList()): ReportDay {
		official[state]?.get(schoolYear)?.let { return ReportDay(it, true) }
		val year = schoolYear + 1

		// Winter-/Zeugnisferien Ende Januar bis Februar: letzter Schultag davor
		if (state == null || state in breakAfterReport) {
			holidays
				.filter { it.end > it.start && it.start >= LocalDate(year, 1, 20) && it.start <= LocalDate(year, 2, 28) }
				.minByOrNull { it.start }
				?.let { winter -> return ReportDay(lastSchoolDayBefore(winter.start, holidays), false) }
		}

		val date = when (state) {
			GermanState.HE -> firstWeekdayOfFebruary(year, DayOfWeek.MONDAY).minus(DatePeriod(days = 3))
			GermanState.BY -> fullWeekInFebruary(year, 2, holidays)
			GermanState.BW, GermanState.NW, GermanState.SN, GermanState.MV -> firstWeekdayOfFebruary(year, DayOfWeek.FRIDAY)
			else -> lastFridayOfJanuary(year)
		}
		return ReportDay(date, false)
	}

	/** Beginn des 2. Halbjahres = Tag nach dem Halbjahreszeugnis */
	fun secondHalfStart(state: GermanState?, schoolYear: Int, holidays: List<SchoolHoliday> = emptyList(), override: LocalDate? = null): LocalDate {
		val report = override?.takeIf { schoolYearOf(it) == schoolYear } ?: reportDay(state, schoolYear, holidays).date
		return report.plus(DatePeriod(days = 1))
	}

	/** 1 oder 2: In welches Halbjahr gehört [date]? */
	fun halfOf(date: LocalDate, state: GermanState?, holidays: List<SchoolHoliday> = emptyList(), override: LocalDate? = null): Int {
		val start = secondHalfStart(state, schoolYearOf(date), holidays, override)
		return if (date < start) 1 else 2
	}

	private fun firstWeekdayOfFebruary(year: Int, day: DayOfWeek): LocalDate {
		var d = LocalDate(year, 2, 1)
		while (d.dayOfWeek != day) d = d.plus(DatePeriod(days = 1))
		return d
	}

	private fun lastFridayOfJanuary(year: Int): LocalDate {
		var d = LocalDate(year, 1, 31)
		while (d.dayOfWeek != DayOfWeek.FRIDAY) d = d.minus(DatePeriod(days = 1))
		return d
	}

	/** Freitag der [n]-ten vollen Schulwoche (Mo–Fr, ohne Ferien) im Februar (Regel in Bayern) */
	private fun fullWeekInFebruary(year: Int, n: Int, holidays: List<SchoolHoliday>): LocalDate {
		var monday = firstWeekdayOfFebruary(year, DayOfWeek.MONDAY)
		var count = 0
		while (monday.month == Month.FEBRUARY) {
			val friday = monday.plus(DatePeriod(days = 4))
			val free = holidays.any { it.start <= friday && it.end >= monday && it.end > it.start }
			if (friday.month == Month.FEBRUARY && !free && ++count == n) return friday
			monday = monday.plus(DatePeriod(days = 7))
		}
		return firstWeekdayOfFebruary(year, DayOfWeek.FRIDAY).plus(DatePeriod(days = 7 * (n - 1)))
	}

	private fun lastSchoolDayBefore(date: LocalDate, holidays: List<SchoolHoliday>): LocalDate {
		var d = date.minus(DatePeriod(days = 1))
		while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY || holidays.any { d in it.start..it.end }) {
			d = d.minus(DatePeriod(days = 1))
		}
		return d
	}
}
