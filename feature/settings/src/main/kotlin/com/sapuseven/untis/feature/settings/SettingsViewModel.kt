package com.sapuseven.untis.feature.settings

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.service.AutoMuteService
import com.sapuseven.untis.core.domain.worker.TimetableActionService
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isIrregular
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@SuppressLint("NewApi")
@HiltViewModel(assistedFactory = SettingsViewModel.Factory::class)
class SettingsViewModel @AssistedInject constructor(
	@param:ApplicationContext private val context: Context,
	internal val globalSettingsDataSource: GlobalSettingsDataSource,
	internal val userSettingsDataSource: UserSettingsDataSource,
	elementRepository: ElementRepository,
	internal val autoMuteService: AutoMuteService,
	//@Named("json") private val httpClient: HttpClient,
	@Assisted val colorScheme: ColorScheme,
	private val timetableActionService: TimetableActionService,
	private val userRepository: UserRepository,
	private val changeWatchController: com.sapuseven.untis.core.domain.changes.ChangeWatchController,
	private val homeworkReminderController: com.sapuseven.untis.core.domain.homework.HomeworkReminderController,
	private val getTimetable: com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase,
) : ViewModel() {
	@AssistedFactory
	interface Factory {
		fun create(colorScheme: ColorScheme): SettingsViewModel
	}

	init {
		autoMuteService.setUser(userRepository.getActiveUser())
	}

	val elements: StateFlow<Map<ElementType, List<Element>>> = elementRepository.timetableElements.stateIn(
		scope = viewModelScope,
		started = SharingStarted.WhileSubscribed(5_000),
		initialValue = emptyMap()
	)

	/**
	 * Fächer aus dem eigenen Stundenplan (MEGA Untis), ±4 Wochen um heute.
	 * `null` = wird noch geladen.
	 */
	private val _mySubjects = kotlinx.coroutines.flow.MutableStateFlow<List<Element>?>(null)
	val mySubjects: StateFlow<List<Element>?> = _mySubjects

	fun loadMySubjects() {
		if (_mySubjects.value != null) return
		viewModelScope.launch {
			val subjects = runCatching {
				val user = userRepository.getActiveUser()
				val element = user.element ?: return@runCatching emptyList()
				val pages = -4..4
				suspend fun load(page: Int, from: com.sapuseven.untis.core.domain.cache.FromCache) = runCatching {
					kotlinx.coroutines.withTimeoutOrNull(20_000) { getTimetable(user, element, page, from).firstOrNull() }?.periods
				}.getOrNull().orEmpty()

				var periods = pages.flatMap { load(it, com.sapuseven.untis.core.domain.cache.FromCache.IF_HAVE) }
				if (periods.isEmpty()) {
					periods = (0..1).flatMap { load(it, com.sapuseven.untis.core.domain.cache.FromCache.CACHED_THEN_LOAD) }
				}
				// Nur Fächer aus normalen Stunden – Vertretungsfächer anderer Klassen gehören nicht dazu
				val regular = periods.filterNot { it.isIrregular() || it.isCancelled() }
				val source = regular.ifEmpty { periods }
				source.flatMap { period -> period.elements.filter { it.type == ElementType.SUBJECT && !it.replaced } }
					.distinctBy { it.shortName }
			}.getOrDefault(emptyList())
			_mySubjects.value = subjects
		}
	}

	val notificationsEnabled: StateFlow<Boolean> = userSettingsDataSource.getSettings()
		.map { it.notificationsEnable }
		.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5000),
			initialValue = false
		)

	suspend fun toggleNotifications(enabled: Boolean) {
		userSettingsDataSource.updateSettings { notificationsEnable = enabled }

		if (enabled) {
			timetableActionService.triggerActions(userRepository.observeActiveUser().firstOrNull() ?: return)
		} else {
			clearNotifications()
		}
	}

	/** Echtzeit-Modus (Änderungs-Benachrichtigungen) ein-/ausschalten */
	suspend fun setChangeWatch(enabled: Boolean, batterySaver: Boolean = false) {
		userSettingsDataSource.updateSettings {
			changeWatchEnable = enabled
			if (enabled) changeWatchBatterySaver = batterySaver
		}
		changeWatchController.refresh()
	}

	suspend fun checkChangesNow(): String = changeWatchController.checkNow()

	fun refreshChangeWatch() = changeWatchController.refresh()

	fun changeWatchLastStatus(): String? = changeWatchController.lastStatus()

	fun sendTestChangeNotification() = changeWatchController.sendTestNotification()

	// --- Hausaufgaben-Erinnerungen ---

	suspend fun setHomeworkReminder(enabled: Boolean) {
		userSettingsDataSource.updateSettings { homeworkReminderEnable = enabled }
		homeworkReminderController.refresh()
	}

	/** Aktuelle Erinnerungen (Standard, solange nichts geändert wurde) */
	fun homeworkReminderTimes(settings: com.sapuseven.untis.core.datastore.model.UserSettings?): List<com.sapuseven.untis.core.domain.homework.ReminderTime> =
		if (settings?.homeworkRemindersCustomized == true)
			settings.homeworkRemindersList.map { com.sapuseven.untis.core.domain.homework.ReminderTime(it.daysBefore, it.minuteOfDay) }
		else com.sapuseven.untis.core.domain.homework.ReminderTime.DEFAULT

	private suspend fun saveHomeworkReminderTimes(times: List<com.sapuseven.untis.core.domain.homework.ReminderTime>) {
		userSettingsDataSource.updateSettings {
			homeworkRemindersCustomized = true
			clearHomeworkReminders()
			times.distinct().sortedWith(compareByDescending<com.sapuseven.untis.core.domain.homework.ReminderTime> { it.daysBefore }.thenBy { it.minuteOfDay })
				.forEach {
					addHomeworkReminders(
						com.sapuseven.untis.core.datastore.model.HomeworkReminder.newBuilder()
							.setDaysBefore(it.daysBefore)
							.setMinuteOfDay(it.minuteOfDay)
							.build()
					)
				}
		}
		homeworkReminderController.refresh()
	}

	suspend fun addHomeworkReminder(current: List<com.sapuseven.untis.core.domain.homework.ReminderTime>, time: com.sapuseven.untis.core.domain.homework.ReminderTime) =
		saveHomeworkReminderTimes(current + time)

	suspend fun removeHomeworkReminder(current: List<com.sapuseven.untis.core.domain.homework.ReminderTime>, time: com.sapuseven.untis.core.domain.homework.ReminderTime) =
		saveHomeworkReminderTimes(current - time)

	fun sendTestHomeworkNotification() = homeworkReminderController.sendTestNotification()

	fun clearNotifications() {
		(context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancelAll()
	}

	/*private val _contributors = MutableStateFlow<List<GitHubUser>>(emptyList())
	val contributors: StateFlow<List<GitHubUser>> = _contributors

	private val _contributorsError = MutableStateFlow<Throwable?>(null)
	val contributorsError: StateFlow<Throwable?> = _contributorsError*/

	fun resetColors() = viewModelScope.launch {
		userSettingsDataSource.updateSettings {
			clearBackgroundRegular()
			clearBackgroundRegularPast()
			clearBackgroundExam()
			clearBackgroundExamPast()
			clearBackgroundIrregular()
			clearBackgroundIrregularPast()
			clearBackgroundCancelled()
			clearBackgroundCancelledPast()
			clearBackgroundProjected()
			clearBackgroundTeacherAbsent()
			clearTimetableRegularColorMode()
			clearTimetableStrikeCancelled()
			clearSubjectColors()
			clearHomeworkIconColor()
			clearSubjectPalette()
		}
	}

	/**
	 * Eigenes Bild für ein Fach (MEGA Untis): wird verkleinert in den App-Speicher kopiert,
	 * damit es auch nach dem Löschen aus der Galerie erhalten bleibt.
	 */
	fun setSubjectImage(subject: String, uri: android.net.Uri) = viewModelScope.launch {
		val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
			com.sapuseven.untis.feature.settings.util.SubjectImageStore.save(context, subject, uri)
		} ?: return@launch
		var old: String? = null
		userSettingsDataSource.updateSettings {
			old = subjectImagesMap[subject]
			putSubjectImages(subject, file.absolutePath)
		}
		old?.takeIf { it != file.absolutePath }?.let { com.sapuseven.untis.feature.settings.util.SubjectImageStore.delete(it) }
	}

	/** Bild eines Fachs entfernen – das Fach bekommt wieder seine Farbe */
	fun removeSubjectImage(subject: String) = viewModelScope.launch {
		var old: String? = null
		userSettingsDataSource.updateSettings {
			old = subjectImagesMap[subject]
			removeSubjectImages(subject)
		}
		old?.let { com.sapuseven.untis.feature.settings.util.SubjectImageStore.delete(it) }
	}

	/** Testmodus der Jetzt/Nächste-Markierung für 2 Minuten starten (MEGA Untis) */
	fun startHighlightDemo() = viewModelScope.launch {
		userSettingsDataSource.updateSettings {
			timetableHighlightDemoUntil = System.currentTimeMillis() + 2 * 60 * 1000
			timetableHighlightCurrent = true
		}
	}

	/** Fertiges Farb-Paket anwenden (MEGA Untis) */
	fun applyColorPreset(preset: com.sapuseven.untis.feature.settings.fragments.ColorPreset) = viewModelScope.launch {
		userSettingsDataSource.updateSettings { preset.applyTo(this) }
	}

	/** Eigene Farbe für ein Fach setzen; `null` = wieder automatisch */
	fun setSubjectColor(subject: String, color: Int?) = viewModelScope.launch {
		userSettingsDataSource.updateSettings {
			if (color == null) removeSubjectColors(subject) else putSubjectColors(subject, color)
		}
	}

	suspend fun loadContributors() {
		/* TODO _contributorsError.value = null

		try {
			_contributors.value = httpClient.get("$URL_GITHUB_REPOSITORY_API/contributors").body()
		} catch (e: Exception) {
			_contributorsError.value = e
		}*/
	}
}
