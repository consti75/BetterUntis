package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.holiday.HolidayRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.Timetable
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import javax.inject.Inject

class GetTimetableUseCase @Inject constructor(
	private val timetableRepository: TimetableRepository,
	private val mergeTimetablePeriods: MergeTimetablePeriods,
	private val weekLogicService: WeekLogicService,
	private val holidayRepository: HolidayRepository,
) {
	companion object {
		/** Wie viele Wochen zurück nach dem regulären Plan gesucht wird */
		private const val PROJECTION_WEEKS_BACK = 4
	}

	operator fun invoke(
		user: User,
		element: Element,
		page: Int,
		fromCache: FromCache
	): Flow<Timetable> {
		val (startDate, endDate) = weekLogicService.dateRangeForPageIndex(page)

		return timetableRepository.getTimetable(
			user,
			TimetableRepository.TimetableParams(
				elementId = element.id,
				elementType = element.type,
				startDate = startDate,
				endDate = endDate
			),
			fromCache
		).map { timetable ->
			val projected = runCatching { projectionFor(user, element, page, timetable, fromCache) }.getOrDefault(emptyList())
			// TODO: Filter according to hideCancelled
			timetable.copy(periods = mergeTimetablePeriods(timetable.periods + projected, user.timeGrid.days))
		}
	}

	/** Vorschau-Stunden für Tage, die Untis noch nicht freigibt (siehe [TimetableProjection]) */
	private suspend fun projectionFor(user: User, element: Element, page: Int, timetable: Timetable, fromCache: FromCache): List<Period> {
		val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
		if (timetable.endDate <= today) return emptyList()

		val holidays = holidayRepository.getHolidays(user)
		val days = TimetableProjection.daysToFill(timetable.startDate, timetable.endDate, timetable.periods, holidays, today)
			// Wochenende nur, wenn dort überhaupt Unterricht stattfindet (Stundenraster)
			.filter { day -> user.timeGrid.days.any { it.dayOfWeek == day.dayOfWeek } }
		if (days.isEmpty()) return emptyList()

		val sources = (1..PROJECTION_WEEKS_BACK).associateWith { weeksBack ->
			val (start, end) = weekLogicService.dateRangeForPageIndex(page - weeksBack)
			runCatching {
				timetableRepository.getTimetable(
					user,
					TimetableRepository.TimetableParams(element.id, element.type, start, end),
					// „nur Gespeichertes“ gilt auch hier, sonst würde doch aufs Internet gewartet
					if (fromCache == FromCache.ONLY) FromCache.ONLY else FromCache.IF_HAVE
				).firstOrNull()?.periods
			}.getOrNull().orEmpty()
		}

		return TimetableProjection.project(
			targetStart = timetable.startDate,
			targetEnd = timetable.endDate,
			existing = timetable.periods,
			sources = sources,
			holidays = holidays,
			today = today,
		)
	}
}
