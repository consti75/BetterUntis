package com.sapuseven.untis.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.holiday.HolidayRepository
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.infocenter.GetHomeworkUseCase
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.domain.timetable.WeekLogicService
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isExam
import com.sapuseven.untis.core.domain.timetable.isIrregular
import com.sapuseven.untis.core.domain.timetable.isProjected
import com.sapuseven.untis.core.domain.timetable.isTeacherAbsent
import com.sapuseven.untis.core.domain.timetable.rooms
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Homework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearHomework
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearLessonDetails
import com.sapuseven.untis.core.domain.timetable.GetLessonDetailsUseCase
import kotlinx.datetime.LocalDate
import com.sapuseven.untis.core.model.wear.WearLessonState
import com.sapuseven.untis.core.model.wear.WearPayload
import com.sapuseven.untis.core.model.wear.WearStyle
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.timetable.mapper.TimetableMapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schickt Stundenplan, Hausaufgaben und Design-Einstellungen an die Uhr (MEGA Untis).
 *
 * Wird ausgelöst beim App-Start, wenn sich Einstellungen (z. B. Farben) oder Haken ändern,
 * wenn die Uhr-App geöffnet wird und regelmäßig im Hintergrund.
 * Ist keine Uhr verbunden, passiert nichts (spart Akku und Datenvolumen).
 */
@Singleton
class WearSync @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val getTimetable: GetTimetableUseCase,
	private val weekLogicService: WeekLogicService,
	private val holidayRepository: HolidayRepository,
	private val getHomework: GetHomeworkUseCase,
	private val completion: HomeworkCompletionRepository,
	private val timetableMapper: TimetableMapper,
	private val getLessonDetails: GetLessonDetailsUseCase,
) {
	private companion object {
		const val TAG = "WearSync"
		/** Wochen vor/nach der aktuellen Woche */
		val PAGES = -2..4
	}

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val mutex = Mutex()
	private var started = false

	/** Beobachtet Einstellungen und Haken – jede Änderung landet automatisch auf der Uhr */
	@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
	fun start() {
		if (started) return
		started = true
		scope.launch {
			userRepository.observeActiveUser()
				.filterNotNull()
				.flatMapLatest { user ->
					combine(
						userSettingsDataSource.getSettings(user.id),
						completion.observe(user.id),
					) { settings, done -> Triple(user, settings, done) }
				}
				.distinctUntilChanged()
				.debounce(1_500)
				.collect { (user, settings, _) -> runCatching { sync(user, settings) } }
		}
	}

	/** Sofort neu schicken (z. B. weil die Uhr-App geöffnet wurde) */
	fun requestSync() {
		scope.launch {
			runCatching {
				val user = userRepository.observeActiveUser().filterNotNull().first()
				sync(user, userSettingsDataSource.getSettings(user.id).first())
			}.onFailure { Log.w(TAG, "Sync fehlgeschlagen", it) }
		}
	}

	/** Uhr fragt nach Lehrstoff & Hausaufgaben einer Stunde → laden und zurückschicken */
	fun answerLessonDetails(nodeId: String, date: String, lessonId: Long) {
		scope.launch {
			val details = runCatching {
				val user = userRepository.observeActiveUser().filterNotNull().first()
				val element = user.element ?: error("Kein eigener Stundenplan")
				val day = LocalDate.parse(date)
				val page = weekLogicService.pageIndexForDate(day)
				val period = getTimetable(user, element, page, FromCache.IF_HAVE).firstOrNull()?.periods
					?.firstOrNull { it.id == lessonId && it.startDateTime.date == day }
					?: error("Stunde nicht gefunden")
				val loaded = withTimeoutOrNull(25_000) { getLessonDetails(user, period) }
					?: return@runCatching WearLessonDetails(date, lessonId, ok = false)
				WearLessonDetails(
					date = date,
					lessonId = lessonId,
					topic = loaded.topic,
					notes = loaded.notes,
					homeworks = loaded.homeworks.map {
						WearHomework(
							id = it.id,
							subject = if (it.due == day) "Fällig in dieser Stunde" else if (it.assigned == day) "In dieser Stunde aufgegeben" else "Hausaufgabe",
							text = listOfNotNull(it.text.trim(), it.remark?.trim()).joinToString("\n"),
							due = it.due?.toString() ?: "",
							completed = it.completed,
						)
					},
				)
			}.getOrElse {
				Log.w(TAG, "Stunden-Details für die Uhr fehlgeschlagen", it)
				WearLessonDetails(date, lessonId, ok = false)
			}
			runCatching {
				Tasks.await(
					Wearable.getMessageClient(context).sendMessage(nodeId, WearPayload.PATH_LESSON_DETAILS_RESULT, WearPayload.encodeDetails(details)),
					15, TimeUnit.SECONDS
				)
			}.onFailure { Log.w(TAG, "Antwort an die Uhr fehlgeschlagen", it) }
		}
	}

	private fun watchConnected(): Boolean = runCatching {
		Tasks.await(Wearable.getNodeClient(context).connectedNodes, 10, TimeUnit.SECONDS).isNotEmpty()
	}.getOrDefault(false)

	private suspend fun sync(user: User, settings: UserSettings) = mutex.withLock {
		if (user.isAnonymous || user.element == null) return@withLock
		if (!watchConnected()) return@withLock

		val payload = buildPayload(user, settings)
		val request = PutDataMapRequest.create(WearPayload.PATH_PAYLOAD).apply {
			dataMap.putAsset(WearPayload.KEY_PAYLOAD, Asset.createFromBytes(payload.encode()))
			dataMap.putLong("generatedAt", payload.generatedAt)
		}.asPutDataRequest().setUrgent()
		Tasks.await(Wearable.getDataClient(context).putDataItem(request), 30, TimeUnit.SECONDS)
		Log.i(TAG, "An die Uhr geschickt: ${payload.days.size} Tage, ${payload.homeworks.size} Hausaufgaben")
	}

	private suspend fun buildPayload(user: User, settings: UserSettings): WearPayload = coroutineScope {
		val element = user.element!!
		val zone = TimeZone.currentSystemDefault()
		val today = Clock.System.todayIn(zone)

		val homeworkJob = async { loadHomework(user) }
		val holidaysJob = async { runCatching { holidayRepository.getHolidays(user) }.getOrDefault(emptyList()) }
		val periods = PAGES.map { page -> async { loadWeek(user, element, page) } }.awaitAll().flatten()
		val homeworks = homeworkJob.await()
		val holidays = holidaysJob.await()

		val colors = TimetableColors.from(settings)
		val dueBySubject = homeworks.filter { !it.completed && it.subject != null }.groupBy({ it.endDate }, { it.subject!! })

		val first = weekLogicService.startDateForPageIndex(PAGES.first)
		val last = weekLogicService.dateRangeForPageIndex(PAGES.last).second
		val byDate = periods
			.filter { !(settings.timetableHideCancelled && it.isCancelled()) }
			.groupBy { it.startDateTime.date }

		val days = generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }
			.takeWhile { it <= last }
			.mapNotNull { date ->
				val lessons = byDate[date].orEmpty().sortedBy { it.startDateTime }
				val holiday = holidays.firstOrNull { date in it }?.name
				val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
				if (weekend && lessons.isEmpty()) return@mapNotNull null
				WearDay(
					date = date.toString(),
					holiday = holiday,
					lessons = lessons.map { it.toWear(settings, colors, dueBySubject[date].orEmpty()) },
				)
			}
			.toList()

		WearPayload(
			generatedAt = System.currentTimeMillis(),
			profileName = user.displayName,
			days = days,
			homeworks = homeworks
				.filter { it.endDate >= today.plus(-14, DateTimeUnit.DAY) }
				.map {
					WearHomework(
						id = it.id,
						subject = it.subject?.longName?.ifBlank { null } ?: it.subject?.shortName ?: "Hausaufgabe",
						text = it.text.trim(),
						due = it.endDate.toString(),
						completed = it.completed,
					)
				},
			style = WearStyle(
				boldTitle = settings.timetableBoldLessonName,
				cornerRadius = settings.timetableItemCornerRadius.toFloat(),
			),
		)
	}

	private suspend fun loadWeek(user: User, element: Element, page: Int): List<Period> {
		val fresh = withTimeoutOrNull(25_000) {
			runCatching { getTimetable(user, element, page, FromCache.CACHED_THEN_LOAD).lastOrNull() }.getOrNull()
		}
		val timetable = fresh ?: runCatching { getTimetable(user, element, page, FromCache.IF_HAVE).firstOrNull() }.getOrNull()
		return timetable?.periods.orEmpty()
	}

	private suspend fun loadHomework(user: User): List<Homework> = withTimeoutOrNull(25_000) {
		runCatching { getHomework(user).lastOrNull()?.getOrNull() }.getOrNull()
	}.orEmpty()

	private fun Period.toWear(settings: UserSettings, colors: TimetableColors, dueSubjects: List<Element>): WearLesson {
		val state = when {
			isCancelled() -> WearLessonState.CANCELLED
			isExam() -> WearLessonState.EXAM
			isTeacherAbsent() -> WearLessonState.TEACHER_ABSENT
			isIrregular() -> WearLessonState.IRREGULAR
			isProjected() -> WearLessonState.PREVIEW
			else -> WearLessonState.NORMAL
		}
		val mainSubject = (subjects.firstOrNull { !it.replaced } ?: subjects.firstOrNull())?.shortName
		val color = when (state) {
			WearLessonState.CANCELLED -> colors.cancelled
			WearLessonState.EXAM -> colors.exam
			WearLessonState.TEACHER_ABSENT -> colors.teacherAbsent
			WearLessonState.IRREGULAR -> colors.irregular
			WearLessonState.PREVIEW -> colors.projected ?: colors.regularColorFor(mainSubject)
			WearLessonState.NORMAL -> colors.regularColorFor(mainSubject)
		}
		val title = if (settings.timetableLongSubjectNames) timetableMapper.longSubjectTitle(this)
		else subjects.filter { !it.replaced }.ifEmpty { subjects }.joinToString(", ") { it.shortName }
		val hasHomework = state != WearLessonState.CANCELLED && elements.any { el ->
			el.type == ElementType.SUBJECT && dueSubjects.any { it.id == el.id || it.shortName == el.shortName }
		}
		fun List<Element>.long() = filter { !it.replaced }.ifEmpty { this }
			.joinToString(", ") { it.longName.takeIf { n -> n.isNotBlank() } ?: it.shortName }
		return WearLesson(
			id = id,
			start = startDateTime.time.hhmm(),
			end = endDateTime.time.hhmm(),
			title = title.ifBlank { infoTexts.firstOrNull()?.text ?: "—" },
			teachers = teachers.filter { !it.replaced }.joinToString(", ") { it.shortName },
			rooms = rooms.filter { !it.replaced }.joinToString(", ") { it.shortName },
			color = color,
			state = state,
			info = infoTexts.firstOrNull()?.text?.takeIf { it.isNotBlank() },
			hasHomework = hasHomework,
			strike = colors.strikeCancelled,
			infoTexts = infoTexts.map { it.text.trim() }.filter { it.isNotBlank() }.distinct(),
			subjectLong = subjects.long(),
			teachersLong = teachers.long(),
			roomsLong = rooms.long(),
		)
	}

	private fun LocalTime.hhmm() = String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)
}
