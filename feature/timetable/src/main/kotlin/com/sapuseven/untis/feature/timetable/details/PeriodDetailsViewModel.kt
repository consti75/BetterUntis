package com.sapuseven.untis.feature.timetable.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.CheckTimetableAccessUseCase
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.domain.timetable.TimetableAccess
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
import com.sapuseven.untis.core.domain.timetable.GetLessonDetailsUseCase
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.stateIn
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
	private val getLessonDetails: GetLessonDetailsUseCase,
	private val completion: HomeworkCompletionRepository,
	private val homeworkReminders: HomeworkReminderController,
	private val latenessRepository: com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository,
	private val latenessPrompts: com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController,
	private val userSettingsDataSource: com.sapuseven.untis.core.datastore.UserSettingsDataSource,
	private val noteRepository: com.sapuseven.untis.core.domain.notes.LessonNoteRepository,
	private val noteReminders: com.sapuseven.untis.core.domain.notes.LessonNoteReminderController,
	private val getOwnSubjects: com.sapuseven.untis.core.domain.timetable.GetOwnSubjectsUseCase,
	private val checkTimetableAccess: CheckTimetableAccessUseCase,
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

	/** Zeitpunkt des Öffnens – Änderungen warten, bis die Ansicht fertig hereingeglitten ist */
	private val openedAt = android.os.SystemClock.uptimeMillis()

	// MEGA Untis: Stunde und (falls schon einmal geladen) Lehrstoff sofort anzeigen
	private val _uiState = MutableStateFlow(
		periodIds.map { PeriodDetailsSeed.period(it) }.let { seeded ->
			PeriodDetailsUiState(
				periods = seeded,
				initialPeriod = initialPeriod,
				details = seeded.filterNotNull().associate { period ->
					period.id to (PeriodDetailsSeed.details(period.id)?.let { LessonDetailsState.Loaded(it) }
						?: LessonDetailsState.Loading)
				}
			)
		}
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

			// Vorab übergebene Stunden behalten, nur fehlende ergänzen (kein Umbau, wenn alles da ist)
			val merged = _uiState.value.periods.zip(periods) { seeded, loaded -> seeded ?: loaded }
			if (merged != _uiState.value.periods) {
				waitUntilShown()
				_uiState.update { it.copy(periods = merged) }
			}
			loadLessonDetails(merged.filterNotNull())
		}
	}

	/** MEGA Untis: Zeigt der Stundenplan dieser Lehrkraft, Klasse oder dieses Raums überhaupt etwas? */
	suspend fun timetableAccess(element: Element): TimetableAccess =
		// Stundenplan, aus dem die Details geöffnet wurden: ist offensichtlich zu sehen
		if (element.id == id && element.type == type) TimetableAccess.OPEN
		else checkTimetableAccess(userRepository.getActiveUser(), element, page)

	/** MEGA Untis: Lehrstoff + Hausaufgaben für jede Stunde laden */
	private suspend fun loadLessonDetails(periods: List<Period>) {
		if (periods.isEmpty()) return
		val user = userRepository.getActiveUser()
		val missing = periods.filter { it.id !in _uiState.value.details }
		if (missing.isNotEmpty()) _uiState.update { state ->
			state.copy(details = state.details + missing.associate { it.id to LessonDetailsState.Loading })
		}
		val result = getLessonDetails(user, periods)
		result.forEach { (id, details) -> details?.let { PeriodDetailsSeed.putDetails(id, it) } }
		waitUntilShown()
		_uiState.update { state ->
			state.copy(details = state.details + result.mapNotNull { (id, details) ->
				when {
					details != null -> id to LessonDetailsState.Loaded(details)
					// Fehler: zwischengespeicherte Daten stehen lassen
					state.details[id] is LessonDetailsState.Loaded -> null
					else -> id to LessonDetailsState.Error
				}
			})
		}
	}

	/** Wartet, bis die Ansicht fertig hereingeglitten ist, damit sie sich nicht währenddessen umbaut */
	private suspend fun waitUntilShown() {
		val remaining = ENTER_ANIMATION_MILLIS - (android.os.SystemClock.uptimeMillis() - openedAt)
		if (remaining > 0) kotlinx.coroutines.delay(remaining)
	}

	private companion object {
		const val ENTER_ANIMATION_MILLIS = 450L
	}

	/** MEGA Untis: erfasste Verspätungen der Lehrkräfte (nur auf dem Handy gespeichert) */
	val lateness: StateFlow<com.sapuseven.untis.core.domain.lateness.TeacherLatenessData?> = kotlinx.coroutines.flow.flow {
		emitAll(latenessRepository.observe(userRepository.getActiveUser().id))
	}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Lehrer-Verspätung überhaupt eingeschaltet? */
	val latenessEnabled: StateFlow<Boolean> = userSettingsDataSource.getSettings()
		.map { it.teacherLatenessEnabled }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

	/** MEGA Untis: Anordnung der Blöcke – Standard und je Fach (null = Einstellungen noch nicht geladen) */
	val detailsLayouts: StateFlow<com.sapuseven.untis.core.ui.mega.DetailsLayouts?> = userSettingsDataSource.getSettings()
		.map { com.sapuseven.untis.core.ui.mega.DetailsLayouts.parse(it.detailsLayout, it.detailsLayoutSubjects) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Fächer aus dem eigenen Stundenplan (für „Gilt für“ im Editor); null = noch nicht geladen */
	private val _mySubjects = MutableStateFlow<List<com.sapuseven.untis.core.model.timetable.Element>?>(null)
	val mySubjects: StateFlow<List<com.sapuseven.untis.core.model.timetable.Element>?> = _mySubjects

	fun loadMySubjects() {
		if (_mySubjects.value != null) return
		viewModelScope.launch {
			_mySubjects.value = runCatching { getOwnSubjects(userRepository.getActiveUser()) }.getOrDefault(emptyList())
		}
	}

	/** MEGA Untis: leere Karten zeigen (Standard) oder ausblenden */
	val detailsShowEmpty: StateFlow<Boolean> = userSettingsDataSource.getSettings()
		.map { !it.detailsHideEmptyCards }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

	fun saveDetailsLayout(layouts: com.sapuseven.untis.core.ui.mega.DetailsLayouts, showEmpty: Boolean) {
		viewModelScope.launch {
			userSettingsDataSource.updateSettings {
				detailsLayout = layouts.standard.serialize()
				detailsLayoutSubjects = layouts.serializeSubjects()
				detailsHideEmptyCards = !showEmpty
			}
		}
	}

	/** Einstellung „Bei jeder Stunde nachfragen“ */
	val latenessAskAll: StateFlow<Boolean> = userSettingsDataSource.getSettings()
		.map { it.teacherLatenessAskAll }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

	/** MEGA Untis: eigene Notizen zu Stunden (Schlüssel → Notiz), nur auf dem Handy */
	val notes: StateFlow<Map<String, com.sapuseven.untis.core.model.notes.LessonNote>> = kotlinx.coroutines.flow.flow {
		emitAll(noteRepository.observe(userRepository.getActiveUser().id))
	}.map { list -> list.associateBy { it.key } }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

	fun saveNote(period: Period, text: String, reminder: com.sapuseven.untis.core.model.notes.NoteReminder) {
		if (text.isBlank()) return
		viewModelScope.launch {
			val notes = com.sapuseven.untis.core.domain.notes.LessonNotes
			noteRepository.save(
				userRepository.getActiveUser().id,
				com.sapuseven.untis.core.model.notes.LessonNote(
					key = notes.keyFor(period),
					start = period.startDateTime,
					end = period.endDateTime,
					subject = notes.subjectOf(period),
					subjectLong = notes.subjectLongOf(period),
					text = text,
					reminder = reminder,
				)
			)
			noteReminders.refresh()
		}
	}

	fun deleteNote(period: Period) {
		viewModelScope.launch {
			noteRepository.delete(userRepository.getActiveUser().id, com.sapuseven.untis.core.domain.notes.LessonNotes.keyFor(period))
			noteReminders.refresh()
		}
	}

	/** Lehrkraft kam [minutes] Minuten nach Stundenbeginn */
	fun saveLateness(period: Period, minutes: Int) {
		viewModelScope.launch {
			latenessRepository.record(
				userRepository.getActiveUser().id,
				com.sapuseven.untis.core.domain.lateness.TeacherLatenessCalculator.entriesFor(period, minutes)
			)
			latenessPrompts.refresh()
		}
	}

	fun removeLateness(period: Period) {
		viewModelScope.launch {
			latenessRepository.removeLesson(userRepository.getActiveUser().id, period.id)
			latenessPrompts.refresh()
		}
	}

	/** Zu Beginn der Stunden dieser Lehrkräfte nachfragen (Benachrichtigung) */
	fun setLatenessAsk(period: Period, ask: Boolean) {
		viewModelScope.launch {
			latenessRepository.setAsk(
				userRepository.getActiveUser().id,
				com.sapuseven.untis.core.domain.lateness.TeacherLatenessCalculator.activeTeachers(period).map { it.id },
				ask
			)
			latenessPrompts.refresh()
		}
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
		_uiState.value.details.forEach { (id, detail) ->
			if (detail is LessonDetailsState.Loaded) PeriodDetailsSeed.putDetails(id, detail.details)
		}
		viewModelScope.launch {
			completion.setCompleted(userRepository.getActiveUser().id, homework.id, done)
			homeworkReminders.refresh()
		}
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
