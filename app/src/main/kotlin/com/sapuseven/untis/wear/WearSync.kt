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
	private val completion: HomeworkCompletionRepository,
	private val getLessonDetails: GetLessonDetailsUseCase,
	private val payloadBuilder: TimetablePayloadBuilder,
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
				val res = com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context)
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
							subject = res.getString(
								when (day) {
									it.due -> com.sapuseven.untis.R.string.mega_wear_homework_due_here
									it.assigned -> com.sapuseven.untis.R.string.mega_wear_homework_assigned_here
									else -> com.sapuseven.untis.R.string.mega_wear_homework
								}
							),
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

	private suspend fun buildPayload(user: User, settings: UserSettings): WearPayload =
		payloadBuilder.build(user, settings, PAGES)

}
