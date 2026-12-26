package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.holiday.HolidayRepository
import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import javax.inject.Inject

/** Ein Halbjahr: Schuljahr (Jahr des Beginns im Sommer) und 1 oder 2 */
data class HalfYearPeriod(val schoolYear: Int, val half: Int) : Comparable<HalfYearPeriod> {
	override fun compareTo(other: HalfYearPeriod) = compareValuesBy(this, other, { it.schoolYear }, { it.half })
	val key: Int get() = schoolYear * 10 + half
}

/**
 * Alles, was man zum Einteilen in Halbjahre braucht (MEGA Untis).
 *
 * @property state gültiges Bundesland (selbst gewählt oder erkannt), `null` = keins
 * @property detected automatisch erkanntes Bundesland
 * @property override selbst gewählter Tag des Halbjahreszeugnisses
 */
data class HalfYearInfo(
	val state: GermanState?,
	val detected: GermanState?,
	val holidays: List<SchoolHoliday>,
	val override: LocalDate?,
	/** Einstellung „1. Halbjahr in der Jahresnote“ ("" = je nach Bundesland) */
	val weightingSetting: String = "",
) {
	/** Wie das 1. Halbjahr in die Jahresnote zählt */
	val weighting: com.sapuseven.untis.core.domain.grades.HalfYearWeighting
		get() = com.sapuseven.untis.core.domain.grades.HalfYearWeighting.resolve(weightingSetting, state)

	/** Tag des Halbjahreszeugnisses; [custom] = selbst gewählt */
	data class Report(val date: LocalDate, val official: Boolean, val custom: Boolean)

	fun report(schoolYear: Int): Report {
		override?.takeIf { HalfYearCalendar.schoolYearOf(it) == schoolYear }?.let { return Report(it, official = false, custom = true) }
		val day = HalfYearCalendar.reportDay(state, schoolYear, holidays)
		return Report(day.date, day.official, custom = false)
	}

	fun periodOf(date: LocalDate): HalfYearPeriod {
		val year = HalfYearCalendar.schoolYearOf(date)
		val start = report(year).date.plus(DatePeriod(days = 1))
		return HalfYearPeriod(year, if (date < start) 1 else 2)
	}
}

/** Halbjahr zu [date]; solange die Schuldaten noch laden, ungefähr nach dem Kalender */
fun HalfYearInfo?.periodOrGuess(date: LocalDate): HalfYearPeriod = this?.periodOf(date)
	?: HalfYearPeriod(HalfYearCalendar.schoolYearOf(date), if (date.month.ordinal in 1..6) 2 else 1)

class HalfYearUseCase @Inject constructor(
	private val region: SchoolRegionRepository,
	private val holidays: HolidayRepository,
	private val settings: UserSettingsDataSource,
) {
	operator fun invoke(user: User): Flow<HalfYearInfo> =
		settings.getSettings(user.id)
			.map { Triple(it.schoolState, it.halfYearReportOverride, it.halfYearWeighting) }
			.distinctUntilChanged()
			.map { (_, override, weighting) ->
				HalfYearInfo(
					state = runCatching { region.state(user) }.getOrNull(),
					detected = runCatching { region.detectedState(user) }.getOrNull(),
					holidays = runCatching { holidays.getHolidays(user) }.getOrDefault(emptyList()),
					override = override.takeIf { it != 0L }?.let { LocalDate.fromEpochDays(it.toInt()) },
					weightingSetting = weighting,
				)
			}
}
