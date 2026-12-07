package com.sapuseven.untis.feature.timetable.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.timetable.Homework
import com.sapuseven.untis.core.model.timetable.LessonDetails
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.homework.isCompleted
import dagger.assisted.Assisted
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = PeriodDetailsViewModel.Factory::class)
class PeriodDetailsViewModel @AssistedInject constructor(
	@Assisted("id") private val id: Long,
	@Assisted("type") private val type: ElementType,
	@Assisted("page") private val page: Int,
	@Assisted("periodIds") private val periodIds: List<Long>,
	@Assisted("initialPeriod") private val initialPeriod: Int,
	private val userRepository: UserRepository,
	private val elementRepository: ElementRepository,
	private val getTimetable: GetTimetableUseCase,
	private val timetableRepository: TimetableRepository,
	private val infoCenterRepository: InfoCenterRepository,
	private val completion: HomeworkCompletionRepository,
	private val homeworkReminders: HomeworkReminderController,
) : ViewModel() {
	@AssistedFactory
	interface Factory {
		fun create(
			@Assisted("id") id: Long,
			@Assisted("type") type: ElementType,
			@Assisted("page") page: Int,
			@Assisted("periodIds") periodIds: List<Long>,
			@Assisted("initialPeriod") initialPeriod: Int
		): PeriodDetailsViewModel
	}

	private val _uiState = MutableStateFlow(
		PeriodDetailsUiState(
			periods = periodIds.map { null },
			initialPeriod = initialPeriod,
		)
	)
	val uiState: StateFlow<PeriodDetailsUiState> = _uiState

	init {
		viewModelScope.launch {
			val element = ElementKey(id, type).let { elementRepository.getElement(it) ?: Element.basic(it) }

			val timetable = getTimetable(
				user = userRepository.getActiveUser(),
				element = element,
				page = page,
				fromCache = FromCache.IF_HAVE
			).first()

			val periods = periodIds.map { periodId ->
				timetable.periods.find { it.id == periodId }
			}

			_uiState.update { it.copy(periods = periods) }
			loadLessonDetails(periods.filterNotNull())
		}
	}

	/** MEGA Untis: Lehrstoff + Hausaufgaben für jede Stunde laden */
	private suspend fun loadLessonDetails(periods: List<Period>) {
		if (periods.isEmpty()) return
		val user = userRepository.getActiveUser()
		_uiState.update { state -> state.copy(details = periods.associate { it.id to LessonDetailsState.Loading }) }

		// Hausaufgaben-Liste (wie im Hausaufgaben-Tab) – passend nach Fach und Datum zuordnen
		val homeworkList = viewModelScope.async {
			val dates = periods.map { it.startDateTime.date }
			val element = user.element ?: return@async emptyList()
			runCatching {
				withTimeoutOrNull(15_000) {
					infoCenterRepository.getHomework(
						user,
						InfoCenterRepository.EventsParams(
							element.id,
							element.type,
							dates.min().minus(HOMEWORK_RANGE_DAYS, DateTimeUnit.DAY),
							dates.max().plus(HOMEWORK_RANGE_DAYS, DateTimeUnit.DAY),
						)
					).first()
				}
			}.getOrNull().orEmpty()
		}

		coroutineScope {
			periods.forEach { period ->
				launch {
					val result = timetableRepository.getLessonDetails(user, period)
					val fromList = homeworkList.await()
						.filter { hw -> hw.matches(period) }
						.map { hw ->
							LessonHomework(hw.id, hw.text, hw.remark, hw.startDate, hw.endDate, hw.completed)
						}
					val state = result.fold(
						onSuccess = { details ->
							LessonDetailsState.Loaded(details.copy(homeworks = withOwnCompletion(user.id, merge(details.homeworks, fromList).onlyFor(period))))
						},
						onFailure = {
							if (fromList.isNotEmpty()) LessonDetailsState.Loaded(LessonDetails(homeworks = withOwnCompletion(user.id, fromList)))
							else LessonDetailsState.Error
						}
					)
					_uiState.update { it.copy(details = it.details + (period.id to state)) }
				}
			}
		}
	}

	private fun Homework.matches(period: Period): Boolean {
		val date = period.startDateTime.date
		if (startDate != date && endDate != date) return false
		val subject = subject ?: return false
		return period.elements.any {
			it.type == ElementType.SUBJECT && (it.id == subject.id || it.shortName == subject.shortName)
		}
	}

	private suspend fun withOwnCompletion(userId: Long, list: List<LessonHomework>): List<LessonHomework> {
		val own = completion.observe(userId).first()
		return list.map { it.copy(completed = own.isCompleted(it.id, it.completed)) }
	}

	/** Hausaufgabe abhaken / wieder öffnen – gespeichert auf dem Handy, Erinnerungen werden angepasst */
	fun toggleHomework(homework: LessonHomework) {
		val done = !homework.completed
		_uiState.update { state ->
			state.copy(details = state.details.mapValues { (_, detail) ->
				if (detail is LessonDetailsState.Loaded) detail.copy(
					details = detail.details.copy(homeworks = detail.details.homeworks.map {
						if (it.id == homework.id) it.copy(completed = done) else it
					})
				) else detail
			})
		}
		viewModelScope.launch {
			completion.setCompleted(userRepository.getActiveUser().id, homework.id, done)
			homeworkReminders.refresh()
		}
	}

	/**
	 * Nur Hausaufgaben dieser Stunde: heute aufgegeben oder heute fällig.
	 * (Untis liefert teils alle Hausaufgaben der ganzen Kurs-Reihe mit.)
	 */
	private fun List<LessonHomework>.onlyFor(period: Period): List<LessonHomework> {
		val date = period.startDateTime.date
		return filter { it.due == date || it.assigned == date || (it.due == null && it.assigned == null) }
	}

	private fun merge(a: List<LessonHomework>, b: List<LessonHomework>): List<LessonHomework> =
		(a + b).distinctBy { it.id }.distinctBy { it.text.trim() to it.due }

	private companion object {
		const val HOMEWORK_RANGE_DAYS = 31
	}

	/*val allElements = masterDataRepository.timetableElements
		.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = emptyMap()
		)

	private val _uiState = MutableStateFlow(TimetableItemUiState())
	val uiState: StateFlow<TimetableItemUiState> = _uiState.asStateFlow()

	private val _lessonTopicUiState = MutableStateFlow(LessonTopicUiState())
	val lessonTopicUiState: StateFlow<LessonTopicUiState> = _lessonTopicUiState.asStateFlow()

	fun loadPeriodData(periods: Set<Period>) {
		viewModelScope.launch {
			timetableRepository.getPeriodData(periods)
				.catch { /* TODO handle error */ }
				.collect { result ->
					_uiState.update { state ->
						state.copy(
							periodDataMap = result.dataByTTId,
							studentData = result.referencedStudents.toSet(),
						)
					}
				}
		}
	}

	fun updatePeriodData(periodData: PeriodData) {
		_uiState.update {
			it.copy(
				periodDataMap = it.periodDataMap + (periodData.ttId to periodData)
			)
		}
	}

	fun setLessonTopic(lessonTopic: String) {
		_lessonTopicUiState.update {
			it.copy(
				lessonTopic = lessonTopic
			)
		}
	}

	fun submitLessonTopic(periodId: Long, lessonTopic: String) {
		viewModelScope.launch {
			_lessonTopicUiState.update { it.copy(loading = true, error = null) }

			timetableRepository.postLessonTopic(periodId, lessonTopic)
				.onSuccess { ok ->
					if (ok) {
						_uiState.update {
							it.copy(
								newLessonTopics = it.newLessonTopics + (periodId to lessonTopic)
							)
						}
						resetLessonTopicState()
					} else {
						_lessonTopicUiState.update {
							it.copy(
								loading = false,
								error = StringResourceDescriptor(R.string.errormessagedictionary_generic)
							)
						}
					}
				}
				.onFailure { throwable ->
					_lessonTopicUiState.update {
						it.copy(
							loading = false,
							error = StringResourceDescriptor(
								R.string.all_api_error_generic,
								throwable.message ?: "null"
							)
						)
					}
				}
		}
	}

	fun showLessonTopic(periodId: Long, initialLessonTopic: String = "") {
		_lessonTopicUiState.value = LessonTopicUiState(periodId, initialLessonTopic)
	}

	fun resetLessonTopicState() {
		_lessonTopicUiState.value = LessonTopicUiState()
	}*/
}

/*data class TimetableItemUiState(
	val periodDataMap: Map<Long, PeriodData> = emptyMap(),
	val studentData: Set<Person> = emptySet(),
	val newLessonTopics: Map<Long, String?> = emptyMap(),
)

data class LessonTopicUiState(
	val periodId: Long? = null,
	val lessonTopic: String = "",
	val loading: Boolean = false,
	val error: StringResourceDescriptor? = null
)*/

data class PeriodDetailsUiState(
	val periods: List<Period?>,
	val initialPeriod: Int,
	/** Lehrstoff + Hausaufgaben je Stunden-ID (MEGA Untis) */
	val details: Map<Long, LessonDetailsState> = emptyMap(),
)

sealed interface LessonDetailsState {
	data object Loading : LessonDetailsState
	data object Error : LessonDetailsState
	data class Loaded(val details: LessonDetails) : LessonDetailsState
}
