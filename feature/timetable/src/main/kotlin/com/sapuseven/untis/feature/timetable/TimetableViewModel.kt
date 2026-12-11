package com.sapuseven.untis.feature.timetable

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.GetTimeGridUnitListUseCase
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.domain.timetable.WeekLogicService
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.TimeGridUnit
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.timetable.mapper.TimetableMapper
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults
import androidx.compose.ui.graphics.Color
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isHiddenBy
import com.sapuseven.untis.core.domain.timetable.isProjected
import kotlinx.coroutines.flow.distinctUntilChanged
import com.sapuseven.untis.feature.timetable.weekview.WeekViewColorScheme
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEventStyle
import com.sapuseven.untis.feature.timetable.weekview.WeekViewHoliday
import com.sapuseven.untis.feature.timetable.weekview.EventStyle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import com.sapuseven.untis.core.domain.infocenter.GetCurrentSchoolYearUseCase
import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.time.Duration.Companion.seconds

@HiltViewModel(assistedFactory = TimetableViewModel.Factory::class)
class TimetableViewModel @AssistedInject constructor(
	private val userSettingsDataSource: UserSettingsDataSource,
	private val userRepository: UserRepository,
	private val timetableMapper: TimetableMapper,
	private val holidayRepository: com.sapuseven.untis.core.domain.holiday.HolidayRepository,
	private val getTimetable: GetTimetableUseCase,
	internal val weekLogicService: WeekLogicService,
	private val infoCenterRepository: InfoCenterRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase,
	private val noteRepository: com.sapuseven.untis.core.domain.notes.LessonNoteRepository,
	clock: Clock,
	elementRepository: ElementRepository,
	getHourList: GetTimeGridUnitListUseCase,
	@Assisted val elementId: Long?,
	@Assisted val elementType: ElementType?,
) : ViewModel() {
	@AssistedFactory
	interface Factory {
		fun create(elementId: Long?, elementType: ElementType?): TimetableViewModel
	}

	private val activeUser = userRepository.observeActiveUser()
		.filterNotNull()
		.stateIn(
			viewModelScope,
			SharingStarted.WhileSubscribed(5_000),
			null
		)

	private val userSettings = userSettingsDataSource.getSettings()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	private val hourList = getHourList()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	private val _uiState = MutableStateFlow(
		TimetableUiState(
			currentTime = clock.now(),
		)
	)

	private val pageManager = activeUser
		.filterNotNull()
		.map { user ->
			TimetablePageManager(
				getTimetable,
				timetableMapper,
				user
			)
		}
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
	// Design-Einstellungen: Farben werden hier auf die geladenen Stunden angewendet,
	// damit Änderungen in den Einstellungen sofort ohne Neuladen sichtbar sind.
	private val timetableColors = userSettings
		.map { Triple(TimetableColors.from(it), it?.timetableHideCancelled == true, it?.timetableLongSubjectNames == true) }
		.distinctUntilChanged()

	// MEGA Untis: Hausaufgaben des Schuljahres → kleines Haus an Stunden, in denen etwas fällig ist.
	// Das zuletzt bekannte Ergebnis wird sofort gezeigt (auch nach dem Wiederöffnen der App), damit die
	// Häuser nicht kurz verschwinden. Ohne Internet bleiben sie ebenfalls stehen.
	private val homeworkDue: Flow<Map<LocalDate, List<Element>>> = activeUser
		.filterNotNull()
		.flatMapLatest { user ->
			flow {
				homeworkDueMemory[user.id]?.let { emit(it) }
				val element = user.element ?: return@flow emit(emptyMap())
				val today = clock.todayIn(TimeZone.currentSystemDefault())
				val year = runCatching { getCurrentSchoolYear(user) }.getOrNull()
				val params = InfoCenterRepository.EventsParams(
					element.id,
					element.type,
					year?.startDate ?: today.minus(6, DateTimeUnit.MONTH),
					year?.endDate ?: today.plus(6, DateTimeUnit.MONTH),
				)
				emitAll(
					infoCenterRepository.getHomework(user, params)
						.map { list -> list.filter { it.subject != null }.groupBy({ it.endDate }, { it.subject!! }) }
						.onEach { homeworkDueMemory[user.id] = it }
						.catch { if (homeworkDueMemory[user.id] == null) emit(emptyMap()) }
				)
			}
		}
		.onStart { emit(lastHomeworkDue ?: homeworkDueMemory.values.singleOrNull() ?: emptyMap()) }
		.onEach { lastHomeworkDue = it }
		.distinctUntilChanged()
	private var lastHomeworkDue: Map<LocalDate, List<Element>>? = null

	/** Nur im eigenen Stundenplan anzeigen – die Hausaufgaben gehören zum eigenen Konto */
	private val isPersonal = combine(_uiState, activeUser) { state, user ->
		state.currentElementIsPersonal || (state.currentElement != null &&
				state.currentElement.id == user?.element?.id && state.currentElement.type == user?.element?.type)
	}.distinctUntilChanged()

	// MEGA Untis: ausgeblendete Fächer (Kürzel)
	private val hiddenSubjects = userSettings
		.map { it?.hiddenSubjectsList?.toSet().orEmpty() }
		.distinctUntilChanged()

	// MEGA Untis: Schlüssel der Stunden mit eigener Notiz (kleines Notiz-Symbol)
	private val noteKeys: Flow<Set<String>> = activeUser
		.filterNotNull()
		.flatMapLatest { user -> noteRepository.observe(user.id) }
		.map { notes -> notes.map { it.key }.toSet() }
		.onStart { emit(emptySet()) }
		.distinctUntilChanged()

	private val eventDecoration = combine(timetableColors, homeworkDue, isPersonal, hiddenSubjects, noteKeys) { look, due, personal, hidden, notes ->
		EventDecoration(look, due, personal, hidden, notes)
	}

	private data class EventDecoration(
		val look: Triple<TimetableColors, Boolean, Boolean>,
		val due: Map<LocalDate, List<Element>>,
		val personal: Boolean,
		val hidden: Set<String>,
		val notes: Set<String>,
	)

	private val decoratedPages = java.util.concurrent.ConcurrentHashMap<Int, Pair<List<PageEvent>, List<PageEvent>>>()
	private var lastDecoration: Any? = null

	private val pagerState = pageManager
		.filterNotNull()
		.flatMapLatest { it.pagerState }
		.onStart { emit(TimetablePageManager.PagerState()) }
		.combine(eventDecoration) { state, decoration ->
			val (look, due, personal, hidden, notes) = decoration
			val (colors, hideCancelled, longNames) = look
			// MEGA Untis: unveränderte Wochen nicht neu aufbereiten – sonst muss jede sichtbare Woche
			// komplett neu gezeichnet werden, sobald irgendeine andere Woche nachgeladen wurde (Ruckeln)
			if (decoration != lastDecoration) {
				decoratedPages.clear()
				lastDecoration = decoration
			}
			state.copy(events = state.events.mapValues { (page, events) ->
				decoratedPages[page]?.takeIf { it.first == events }?.second ?: events
					.filter { !(hideCancelled && it.data?.isCancelled() == true) }
					.filter { it.data?.isHiddenBy(hidden) != true }
					.map { event ->
						event.data?.let { period ->
							val image = timetableMapper.subjectImageFor(period, colors)
							event.copy(
								eventStyle = if (image != null) timetableMapper.imageEventStyle(period)
								else timetableMapper.eventStyleFor(period, colors),
								backgroundImage = image,
								dimmed = image != null && period.isProjected(),
								// MEGA Untis: Fächer ausgeschrieben ("Mathematik" statt "M")
								title = if (longNames) timetableMapper.longSubjectTitle(period) else event.title,
								hasHomework = personal && !period.isCancelled() && hasHomeworkDue(period, due),
								hasNote = notes.isNotEmpty() && com.sapuseven.untis.core.domain.notes.LessonNotes.keyFor(period) in notes,
								cancelled = period.isCancelled(),
							)
						} ?: event
					}
					.also { decoratedPages[page] = events to it }
			})
		}

	val uiState: StateFlow<TimetableUiState> = combine(
		_uiState,
		pagerState,
		activeUser,
		userRepository.observeAllUsers(),
		userSettings,
		hourList
	) { baseState, pagerState, user, users, userSettings, hours ->
		(baseState).copy(
			user = user,
			userList = users,
			hourList = hours,
			colorScheme = userSettings?.let {
				WeekViewColorScheme(
					pastBackgroundColor = Color(it.backgroundPast),
					futureBackgroundColor = Color(it.backgroundFuture),
					indicatorColor = Color(it.marker),
					homeworkBadgeColor = Color(if (it.hasHomeworkIconColor()) it.homeworkIconColor else TimetableColorDefaults.HOMEWORK),
					holidayBackgroundColor = Color(it.backgroundHoliday),
					absenceBackgroundColor = Color(it.backgroundAbsence),
				)
			} ?: WeekViewColorScheme.default(),
			pagerState = pagerState,
			highlightCurrent = userSettings?.timetableHighlightCurrent ?: true,
			highlightDemoUntil = userSettings?.timetableHighlightDemoUntil ?: 0L,
			highlightStyle = userSettings?.timetableHighlightStyle ?: 0,
			holidayCountdown = userSettings?.megaHolidayCountdown ?: true,
			zoomEnabled = userSettings?.timetableZoomEnabled ?: true,
			zoomLevel = userSettings?.timetableZoomLevel?.takeIf { it > 0f } ?: 1f,
			fitToScreen = userSettings?.timetableFitToScreen ?: true,
			autoTrimHours = userSettings?.timetableRange.isNullOrBlank(),
			title = baseState.currentElement?.longName ?: "",
			eventStyle = userSettings?.let {
				WeekViewEventStyle(
					padding = it.timetableItemPadding,
					cornerRadius = it.timetableItemCornerRadius,
					lessonNameStyle = TextStyle(
						fontSize = it.timetableLessonNameFontSize.sp,
						fontWeight = if (it.timetableBoldLessonName) FontWeight.Bold else FontWeight.Normal
					),
					lessonInfoStyle = TextStyle(
						fontSize = it.timetableLessonInfoFontSize.sp
					),
					lessonInfoCentered = it.timetableCenteredLessonInfo,
				)
			} ?: WeekViewEventStyle.default()
			//error = pagerState.error
		)
	}.stateIn(
		viewModelScope,
		SharingStarted.WhileSubscribed(5_000),
		_uiState.value
	)

	/** MEGA Untis: Zoom mit zwei Fingern merken */
	fun onZoom(zoomLevel: Float) {
		viewModelScope.launch {
			userSettingsDataSource.updateSettings { timetableZoomLevel = zoomLevel }
		}
	}

	/** Ferien und Feiertage (Untis + Hessen) im Stundenplan anzeigen */
	private fun setupHolidays() {
		viewModelScope.launch {
			val decorated = userSettings.map { it?.holidayIllustrations ?: true }.distinctUntilChanged()
			combine(activeUser.filterNotNull(), decorated) { user, withPictures -> user to withPictures }.collect { (user, withPictures) ->
				val holidays = runCatching { holidayRepository.getHolidays(user) }.getOrDefault(emptyList())
				_uiState.update { state ->
					state.copy(holidays = holidays.map {
						WeekViewHoliday(title = it.name, colorScheme = EventStyle.Transparent, start = it.start, end = it.end, decorated = withPictures)
					})
				}
			}
		}
	}

	/**
	 * MEGA Untis: eigene Fehlzeiten des Schuljahres für die Einfärbung im Stundenplan.
	 * Nur im eigenen Plan und nur, wenn eine Farbe eingestellt ist.
	 */
	private fun setupAbsences() {
		viewModelScope.launch {
			val enabled = userSettings.map { (it?.backgroundAbsence ?: 0) ushr 24 != 0 }.distinctUntilChanged()
			combine(activeUser.filterNotNull(), enabled) { user, on -> user to on }.collectLatest { (user, on) ->
				val ownTimetable = elementId == null || (elementId == user.element?.id && elementType == user.element?.type)
				if (!on || !ownTimetable || user.element == null) {
					_uiState.update { it.copy(absences = emptyList()) }
					return@collectLatest
				}
				val year = runCatching { getCurrentSchoolYear(user) }.getOrNull() ?: return@collectLatest
				infoCenterRepository.getAbsences(
					user,
					InfoCenterRepository.AbsencesParams(year.startDate, year.endDate, includeExcused = true, includeUnExcused = true)
				)
					.catch { }
					.collect { list ->
						val own = list.filter { it.owner || it.absentStudent?.id == user.element?.id }
						_uiState.update { state -> state.copy(absences = own.map { it.startDateTime to it.endDateTime }) }
					}
			}
		}
	}

	init {
		viewModelScope.launch {
			activeUser.filterNotNull().collect { user ->
				setupCurrentElement(elementId, elementType, elementRepository, user)
			}
		}
		setupTimeUpdates(clock)
		setupHolidays()
		setupAbsences()
		setupInitialLoading()
	}

	private fun setupCurrentElement(
		elementId: Long?,
		elementType: ElementType?,
		elementRepository: ElementRepository,
		user: User
	) {
		viewModelScope.launch {
			val elementFromArgs = if (elementId != null && elementType != null) {
				elementRepository.getElement(ElementKey(elementId, elementType))
			} else {
				null
			}

			_uiState.update {
				it.copy(
					currentElement = elementFromArgs ?: user.element,
					currentElementIsPersonal = elementFromArgs == null
				)
			}
		}
	}

	private fun setupTimeUpdates(clock: Clock) {
		viewModelScope.launch {
			while (true) {
				_uiState.update { it.copy(currentTime = clock.now()) }
				delay(10.seconds)
			}
		}
	}

	private fun setupInitialLoading() {
		combine(
			pageManager.filterNotNull(),
			_uiState.map { it.currentElement }
		) { manager, element ->
			element?.let {
				manager.preloadPages(_uiState.value.currentPage, element)
			}
		}.launchIn(viewModelScope)
	}

	private fun hasHomeworkDue(period: Period, due: Map<LocalDate, List<Element>>): Boolean {
		val subjects = due[period.startDateTime.date] ?: return false
		return period.elements.any { element ->
			element.type == ElementType.SUBJECT && subjects.any { it.id == element.id || it.shortName == element.shortName }
		}
	}

	fun switchUser(user: User) = viewModelScope.launch {
		userRepository.switchUser(user.id)
	}

	fun editUsers() {
		// TODO
	}

	fun onPageChanged(page: Int) = viewModelScope.launch {
		pageManager.value?.let { manager ->
			_uiState.update { it.copy(currentPage = page) }
			_uiState.value.currentElement?.let { element ->
				manager.preloadPages(page, element)
			}
		}
	}

	fun onPageReload(page: Int) = viewModelScope.launch {
		pageManager.value?.let { manager ->
			_uiState.value.currentElement?.let { element ->
				manager.loadPage(page, element, true)
			}
		}
	}
}

inline fun <T1, T2, T3, T4, T5, T6, R> combine(
	flow: Flow<T1>,
	flow2: Flow<T2>,
	flow3: Flow<T3>,
	flow4: Flow<T4>,
	flow5: Flow<T5>,
	flow6: Flow<T6>,
	crossinline transform: suspend (T1, T2, T3, T4, T5, T6) -> R
): Flow<R> {
	return kotlinx.coroutines.flow.combine(flow, flow2, flow3, flow4, flow5, flow6) { args: Array<*> ->
		@Suppress("UNCHECKED_CAST")
		transform(
			args[0] as T1,
			args[1] as T2,
			args[2] as T3,
			args[3] as T4,
			args[4] as T5,
			args[5] as T6,
		)
	}
}

/** Zuletzt geladene Hausaufgaben je Profil – bleibt erhalten, solange die App im Speicher ist */
private val homeworkDueMemory = java.util.concurrent.ConcurrentHashMap<Long, Map<LocalDate, List<Element>>>()

data class TimetableUiState(
	val user: User? = null,
	val userList: List<User> = emptyList(),
	val debug: Boolean = false, // TODO: Maybe should be some global state?
	val title: String = "BetterUntis",

	// Navigation (Drawer)
	val bookmarks: List<Element> = emptyList(),

	// Pager
	val currentPage: Int = 0,
	val currentTime: Instant,
	val pagerState: TimetablePageManager.PagerState = TimetablePageManager.PagerState(),

	// Timetable
	val currentElement: Element? = null,
	val currentElementIsPersonal: Boolean = false,

	// WeekView
	val eventStyle: WeekViewEventStyle = WeekViewEventStyle.default(),
	val colorScheme: WeekViewColorScheme = WeekViewColorScheme.default(),
	val hourList: List<TimeGridUnit> = emptyList(),
	val holidays: List<WeekViewHoliday> = emptyList(),
	/** MEGA Untis: eigene Fehlzeiten (von–bis) für die Einfärbung im Plan */
	val absences: List<Pair<kotlinx.datetime.LocalDateTime, kotlinx.datetime.LocalDateTime>> = emptyList(),

	// MEGA Untis: laufende / nächste Stunde markieren
	val highlightCurrent: Boolean = true,
	val highlightDemoUntil: Long = 0L,
	/** 0 = Kästchen oben + Rahmen im Plan, 1 = nur Kästchen oben, 2 = im Plan mit Schild */
	val highlightStyle: Int = 0,
	val holidayCountdown: Boolean = true,

	// MEGA Untis: Größe des Stundenplans
	val zoomEnabled: Boolean = true,
	val zoomLevel: Float = 1f,
	val fitToScreen: Boolean = true,
	val autoTrimHours: Boolean = true,
) {
	/** Testmodus aktiv? (läuft nach 2 Minuten von selbst ab) */
	val highlightDemo: Boolean get() = currentTime.toEpochMilliseconds() < highlightDemoUntil
}

/*private val allElements = masterDataRepository.timetableElements
	.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(5_000),
		initialValue = emptyMap()
	)
val requestedElement = elementId?.let { masterDataRepository.getElement(elementId, elementType!! /* TODO not optimal...*/) }

var profileManagementDialog by mutableStateOf(false)
var timetableItemDetailsDialog by mutableStateOf<Pair<List<Event<PeriodItem>>, Int>?>(null)
var feedbackDialog by mutableStateOf(false)
var loading by mutableStateOf(true)

val currentUser: User = userRepository.currentUser!!
val allUsersState: StateFlow<List<User>> = userRepository.allUsersState

val isDebug = buildConfigFieldsProvider.get().isDebug

private val _personalElement = MutableStateFlow<PeriodElement?>(null)

private val _needsPersonalTimetable = MutableStateFlow(false)
val needsPersonalTimetable: StateFlow<Boolean> = _needsPersonalTimetable

private val _hourList = MutableStateFlow<List<WeekViewHour>>(emptyList())
val hourList: StateFlow<List<WeekViewHour>> = _hourList

private val _events = MutableStateFlow<Map<LocalDate, List<Event<PeriodItem>>>>(emptyMap())
val events: StateFlow<Map<LocalDate, List<Event<PeriodItem>>>> = _events

private val _holidays = MutableStateFlow<List<Holiday>>(emptyList())
val holidays: StateFlow<List<Holiday>> = _holidays

private val _lastRefresh = MutableStateFlow<Instant?>(null)
val lastRefresh: StateFlow<Instant?> = _lastRefresh

private val _weekViewColorScheme = MutableStateFlow(WeekViewColorScheme.default())
val weekViewColorScheme: StateFlow<WeekViewColorScheme> = _weekViewColorScheme

private val _weekViewScale = MutableStateFlow(1f)
val weekViewScale: StateFlow<Float> = _weekViewScale

private val _weekViewZoomEnabled = MutableStateFlow(true)
val weekViewZoomEnabled: StateFlow<Boolean> = _weekViewZoomEnabled

private val _weekViewEventStyle = MutableStateFlow(WeekViewEventStyle.default())
val weekViewEventStyle: StateFlow<WeekViewEventStyle> = _weekViewEventStyle

// TODO: Instead of using the datasource directly, move this to a repository
private val _userSettings = userSettingsDataSource.getSettings()

private val _ready = combine(
	_hourList,
	_userSettings
) { hourList, userSettings ->
	hourList.isNotEmpty()
}
val ready: StateFlow<Boolean> = _ready.stateIn(
	scope = viewModelScope,
	started = SharingStarted.WhileSubscribed(5_000),
	initialValue = false
)

private var currentPage = 0

private val loadingExceptionHandler: suspend FlowCollector<*>.(Throwable) -> Unit = { throwable ->
	val message = if (throwable is UntisApiException) "API error" else "other error"
	Log.e("TimetableViewModel", "Failed to load timetable due to $message", throwable)
}

init {
	viewModelScope.launch {
		_userSettings.collect { userSettings ->
			// All properties that are based on preferences are set here
			userSettings.timetablePersonalTimetable?.toPeriodElement()?.let {
				_personalElement.value = it
				_needsPersonalTimetable.emit(false)
				//_currentElement.update { prev -> prev ?: it } // Update only if null
			} ?: run {
				_personalElement.value = currentUser.userData.elemType?.let {
					PeriodElement(it, currentUser.userData.elemId)
				}
				_needsPersonalTimetable.emit(requestedElement == null && _personalElement.value == null)
			}
			_hourList.value = buildHourList(
				user = currentUser,
				range = userSettings.timetableRange.convertRangeToPair(),
				rangeIndexReset = userSettings.timetableRangeIndexReset
			)
			_weekViewColorScheme.value = WeekViewColorScheme(
				pastBackgroundColor = Color(userSettings.backgroundPast),
				futureBackgroundColor = Color(userSettings.backgroundFuture),
				indicatorColor = Color(userSettings.marker),
			)
			_weekViewEventStyle.value = WeekViewEventStyle(
				padding = userSettings.timetableItemPadding,
				cornerRadius = userSettings.timetableItemCornerRadius,
				lessonNameStyle = TextStyle(
					fontSize = userSettings.timetableLessonNameFontSize.sp,
					fontWeight = if (userSettings.timetableBoldLessonName) FontWeight.Bold else FontWeight.Normal
				),
				lessonInfoStyle = TextStyle(
					fontSize = userSettings.timetableLessonInfoFontSize.sp
				),
				lessonInfoCentered = userSettings.timetableCenteredLessonInfo,
			)
			_weekViewScale.value = userSettings.timetableZoomLevel
			_weekViewZoomEnabled.value = userSettings.timetableZoomEnabled
		}
	}

	viewModelScope.launch {
		val holidays = (masterDataRepository.userData?.holidays ?: emptyList())
			.map { holiday ->
				Holiday(
					title = holiday.name,
					colorScheme = EventStyle.Transparent,
					start = holiday.startDate!!,
					end = holiday.endDate!!,
				)
			}
		_holidays.emit(holidays)
	}
}

fun switchUser(user: User) {
	userRepository.switchUser(user)
}

fun editUser(user: User?) {
	navigator.(AppRoutes.LoginDataInput(userId = user?.id ?: -1))
}

fun editUsers() {
	profileManagementDialog = true
}

fun onPageChange(pageOffset: Int = currentPage) {
	currentPage = pageOffset
	viewModelScope.launch {
		loading = true
		((pageOffset - 1)..(pageOffset + 1)).map { targetPage ->
			async {
				val startDate = startDateForPageIndex(targetPage.toLong())
				loadEvents(
					startDate,
					// Note: Right now this is a workaround to show the "last refresh" text when changing pages,
					//  since it isn't stored after emitting the events.
					//  For that reason the cache is queried more often than necessary.
					if (_events.value.contains(startDate)) FromCache.ONLY else FromCache.CACHED_THEN_LOAD
				)
					.catch(loadingExceptionHandler)
					.collectEvents(startDate, targetPage == pageOffset)
			}
		}.awaitAll()
		loading = false
	}
}

suspend fun onPageReload(pageOffset: Int) {
	val startDate = startDateForPageIndex(pageOffset.toLong())
	loadEvents(startDate, FromCache.NEVER)
		.catch(loadingExceptionHandler)
		.collectEvents(startDate)
}

fun onItemClick(itemsWithIndex: Pair<List<Event<PeriodItem>>, Int>) {
	timetableItemDetailsDialog = itemsWithIndex
}

suspend fun onZoom(zoomLevel: Float) {
	userSettingsRepository.updateSettings { timetableZoomLevel = zoomLevel }
}

private suspend fun loadEvents(startDate: LocalDate, fromCache: FromCache): Flow<Timetable> {
	// Load the requested element (nav args) or the personal element
	val elementToLoad = requestedElement?.let { PeriodElement(it.getType(), it.id) } ?: _personalElement
		.combine(_needsPersonalTimetable) { element, _ -> element } // Emit a value if _personalElement or _needsPersonalTimetable changes
		.first { it != null || _needsPersonalTimetable.value } // Take the first non-null _personalElement or null if _needsPersonalTimetable

	return elementToLoad?.let {
		timetableRepository.getTimetable(
			TimetableRepository.TimetableParams(
				elementId = it.id,
				elementType = it.type,
				startDate = startDate,
			),
			fromCache
		)
	} ?: emptyFlow()
}

private fun emitEvents(events: Map<LocalDate, List<Event<PeriodItem>>>) {
	_events.update {
		val newEvents = it.toMutableMap()
		events.forEach { (date, events) ->
			newEvents[date] = events
		}
		newEvents.toMap()
	}
}

private fun groupEventsByDate(events: List<Event<PeriodItem>>): Map<LocalDate, List<Event<PeriodItem>>> {
	val groupedEvents = mutableMapOf<LocalDate, MutableList<Event<PeriodItem>>>()

	for (event in events) {
		val eventDate = event.start.toLocalDate()
		groupedEvents.computeIfAbsent(eventDate) { mutableListOf() }.add(event)
	}

	// Convert the map to an immutable version if needed
	return groupedEvents.mapValues { it.value.toList() }
}

val onAnonymousSettingsClick = {
	navigator.navigate(AppRoutes.Settings.Timetable(highlightTitle = R.string.preference_timetable_personal_timetable))
}

fun showFeedback() {
	feedbackDialog = true
}

fun getTitle(context: Context) = requestedElement?.let {
	if (it == _personalElement.value) null // Use Profile name for personal timetable
	else it.getLongName()
}
	?: (currentUser.getDisplayedName(context) + (if (isDebug) " (${currentUser.id})" else ""))

fun showElement(element: ElementEntity?) {
	if (requestedElement != element)
		navigator.navigate(AppRoutes.Timetable(element?.let { PeriodElement(it.getType(), it.id) })) {
			if (element == null) {
				NavOptionsBuilder.popUpTo(0)
			}
		}
}*/

private typealias PageEvent = com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent<com.sapuseven.untis.core.model.timetable.Period>
