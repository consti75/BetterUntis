package com.sapuseven.untis.feature.timetable.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.infocenter.GetCurrentSchoolYearUseCase
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.statistics.StatisticsRange
import com.sapuseven.untis.core.domain.statistics.TimetableStatistics
import com.sapuseven.untis.core.domain.statistics.TimetableStatisticsResult
import com.sapuseven.untis.core.model.timetable.Period
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/** Zustand der Statistik-Seite */
sealed interface StatisticsState {
	/** Lädt Woche [loaded] von [total] */
	data class Loading(val loaded: Int, val total: Int) : StatisticsState
	data class Ready(val result: TimetableStatisticsResult, val missingWeeks: Int) : StatisticsState
	data object NoTimetable : StatisticsState
}

/**
 * Statistik über den eigenen Stundenplan (MEGA Untis): lädt die vergangenen Wochen
 * (zuerst aus dem Speicher, sonst vom Schul-Server – nur lesen) und rechnet auf dem Handy.
 */
@HiltViewModel
class StatisticsViewModel @Inject constructor(
	private val userRepository: UserRepository,
	private val userSettings: UserSettingsDataSource,
	private val timetableRepository: TimetableRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase,
	private val weekLogic: com.sapuseven.untis.core.domain.timetable.WeekLogicService,
) : ViewModel() {
	private val _range = MutableStateFlow(StatisticsRange.MONTH)
	val range: StateFlow<StatisticsRange> = _range.asStateFlow()

	private val _state = MutableStateFlow<StatisticsState>(StatisticsState.Loading(0, 0))
	val state: StateFlow<StatisticsState> = _state.asStateFlow()

	/** Bereits geladene Wochen (Montag → Stunden), damit ein Wechsel des Zeitraums nicht neu lädt */
	private val weeks = HashMap<LocalDate, List<Period>?>()
	private var job: Job? = null

	init {
		load()
	}

	fun setRange(range: StatisticsRange) {
		if (range == _range.value && _state.value is StatisticsState.Ready) return
		_range.value = range
		load()
	}

	private fun load() {
		job?.cancel()
		job = viewModelScope.launch {
			val user = runCatching { userRepository.getActiveUser() }.getOrNull()
			val element = user?.element
			if (user == null || element == null) {
				_state.value = StatisticsState.NoTimetable
				return@launch
			}
			val zone = TimeZone.currentSystemDefault()
			val now = Clock.System.now().toLocalDateTime(zone)
			val today = now.date
			val schoolYear = runCatching { getCurrentSchoolYear(user) }.getOrNull()
			val from = TimetableStatistics.rangeStart(_range.value, today, schoolYear)
			val hidden = runCatching { userSettings.getSettings().first().hiddenSubjectsList.toSet() }.getOrDefault(emptySet())

			// Dieselben Wochen wie im Stundenplan, damit schon geladene Wochen aus dem Speicher kommen
			val firstPage = runCatching { weekLogic.pageIndexForDate(from, defaultToNext = false) }.getOrDefault(0).coerceAtMost(0)
			val ranges = (firstPage..0).map { weekLogic.dateRangeForPageIndex(it) }.filter { it.first <= today }
			val mondays = ranges.map { it.first }
			var loaded = 0
			_state.value = StatisticsState.Loading(0, ranges.size)

			ranges.forEach { (start, end) ->
				if (weeks[start] == null) {
					// Die letzten zwei Wochen frisch laden (Vertretungen werden oft nachgetragen), ältere aus dem Speicher
					val recent = start.daysUntil(today) < 14
					weeks[start] = loadWeek(user, element, start, end, if (recent) FromCache.IF_FAILED else FromCache.IF_HAVE)
				}
				loaded++
				_state.value = StatisticsState.Loading(loaded, ranges.size)
			}

			val periods = mondays.flatMap { weeks[it].orEmpty() }
			_state.value = StatisticsState.Ready(
				result = TimetableStatistics.compute(periods, from, now, hidden),
				missingWeeks = mondays.count { weeks[it] == null },
			)
		}
	}

	private suspend fun loadWeek(
		user: com.sapuseven.untis.core.model.user.User,
		element: com.sapuseven.untis.core.model.timetable.Element,
		start: LocalDate,
		end: LocalDate,
		fromCache: FromCache,
	): List<Period>? = try {
		withTimeoutOrNull(20_000) {
			timetableRepository.getTimetable(
				user,
				TimetableRepository.TimetableParams(element.id, element.type, start, end),
				fromCache
			).firstOrNull()?.periods
		}
	} catch (e: CancellationException) {
		throw e
	} catch (e: Exception) {
		null
	}
}
