package com.sapuseven.untis.feature.settings

import kotlinx.coroutines.flow.flatMapLatest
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
import kotlinx.coroutines.flow.first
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
	private val getOwnSubjects: com.sapuseven.untis.core.domain.timetable.GetOwnSubjectsUseCase,
	val backupManager: com.sapuseven.untis.feature.settings.backup.BackupManager,
	private val wakeUpAlarmController: com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmController,
	private val latenessRepository: com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository,
	private val latenessPrompts: com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController,
	private val newContentController: com.sapuseven.untis.core.domain.newcontent.NewContentController,
	private val halfYearUseCase: com.sapuseven.untis.core.domain.region.HalfYearUseCase,
	internal val modelDownloader: com.sapuseven.untis.core.ai.ModelDownloader,
	internal val teamsDetector: com.sapuseven.untis.core.ai.TeamsDetector,
) : ViewModel() {
	/** MEGA Untis: Bundesland und Halbjahreszeugnis der aktiven Schule */
	val halfYear: kotlinx.coroutines.flow.StateFlow<com.sapuseven.untis.core.domain.region.HalfYearInfo?> =
		halfYearUseCase(userRepository.getActiveUser())
			.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), null)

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
			_mySubjects.value = runCatching { getOwnSubjects(userRepository.getActiveUser()) }.getOrDefault(emptyList())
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

	// --- Meldungen bei neuen Nachrichten, Hausaufgaben und Prüfungen ---

	suspend fun updateNewContent(block: com.sapuseven.untis.core.datastore.model.UserSettings.Builder.() -> Unit) {
		userSettingsDataSource.updateSettings(block)
		newContentController.refresh()
	}

	suspend fun checkNewContentNow(): String = newContentController.checkNow()

	fun sendTestNewContent() = newContentController.sendTestNotification()

	// --- Hausaufgaben-Erinnerungen ---

	/** Erinnerungen an Hausaufgaben ([exams] = false) oder Prüfungen ([exams] = true) ein-/ausschalten */
	suspend fun setReminder(exams: Boolean, enabled: Boolean) {
		userSettingsDataSource.updateSettings {
			if (exams) examReminderEnable = enabled else homeworkReminderEnable = enabled
		}
		homeworkReminderController.refresh()
	}

	/** Aktuelle Erinnerungen (Standard, solange nichts geändert wurde) */
	fun reminderTimes(exams: Boolean, settings: com.sapuseven.untis.core.datastore.model.UserSettings?): List<com.sapuseven.untis.core.domain.homework.ReminderTime> =
		if (exams) {
			if (settings?.examRemindersCustomized == true)
				settings.examRemindersList.map { com.sapuseven.untis.core.domain.homework.ReminderTime(it.daysBefore, it.minuteOfDay) }
			else com.sapuseven.untis.core.domain.homework.ReminderTime.EXAM_DEFAULT
		} else {
			if (settings?.homeworkRemindersCustomized == true)
				settings.homeworkRemindersList.map { com.sapuseven.untis.core.domain.homework.ReminderTime(it.daysBefore, it.minuteOfDay) }
			else com.sapuseven.untis.core.domain.homework.ReminderTime.DEFAULT
		}

	private suspend fun saveReminderTimes(exams: Boolean, times: List<com.sapuseven.untis.core.domain.homework.ReminderTime>) {
		val sorted = times.distinct()
			.sortedWith(compareByDescending<com.sapuseven.untis.core.domain.homework.ReminderTime> { it.daysBefore }.thenBy { it.minuteOfDay })
			.map {
				com.sapuseven.untis.core.datastore.model.HomeworkReminder.newBuilder()
					.setDaysBefore(it.daysBefore)
					.setMinuteOfDay(it.minuteOfDay)
					.build()
			}
		userSettingsDataSource.updateSettings {
			if (exams) {
				examRemindersCustomized = true
				clearExamReminders()
				addAllExamReminders(sorted)
			} else {
				homeworkRemindersCustomized = true
				clearHomeworkReminders()
				addAllHomeworkReminders(sorted)
			}
		}
		homeworkReminderController.refresh()
	}

	suspend fun addReminder(exams: Boolean, current: List<com.sapuseven.untis.core.domain.homework.ReminderTime>, time: com.sapuseven.untis.core.domain.homework.ReminderTime) =
		saveReminderTimes(exams, current + time)

	suspend fun removeReminder(exams: Boolean, current: List<com.sapuseven.untis.core.domain.homework.ReminderTime>, time: com.sapuseven.untis.core.domain.homework.ReminderTime) =
		saveReminderTimes(exams, current - time)

	fun sendTestReminder(exams: Boolean) =
		if (exams) homeworkReminderController.sendTestExamNotification() else homeworkReminderController.sendTestNotification()

	// --- Wecker vor der ersten Stunde (MEGA Untis) ---

	/** Der gestellte Wecker des aktiven Profils (null = keiner) */
	@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
	val nextWakeUpAlarm: StateFlow<com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmInfo?> =
		userRepository.observeActiveUser()
			.flatMapLatest { user ->
				if (user == null) kotlinx.coroutines.flow.flowOf(null) else wakeUpAlarmController.nextAlarm(user.id)
			}
			.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Wecker-Einstellung ändern und den Wecker danach neu stellen */
	suspend fun updateWakeUpAlarm(block: com.sapuseven.untis.core.datastore.model.UserSettings.Builder.() -> Unit) {
		userSettingsDataSource.updateSettings(block)
		wakeUpAlarmController.refresh()
	}

	/** Nach Änderungen direkt in den Einstellungen (Minuten): Wecker kurz danach neu stellen */
	fun refreshWakeUpAlarm() {
		viewModelScope.launch {
			kotlinx.coroutines.delay(500)
			wakeUpAlarmController.refresh()
		}
	}

	fun testWakeUpAlarm() {
		viewModelScope.launch {
			userRepository.observeActiveUser().firstOrNull()?.let { wakeUpAlarmController.test(it.id) }
		}
	}

	/** Ausgeblendete Fächer speichern und alles, was davon abhängt, neu einrichten (MEGA Untis) */
	suspend fun setHiddenSubjects(subjects: Set<String>) {
		userSettingsDataSource.updateSettings {
			clearHiddenSubjects()
			addAllHiddenSubjects(subjects.sorted())
		}
		// Pausen-Benachrichtigungen, Auto-Stumm, Erinnerungen und Echtzeit-Stand neu aufbauen
		userRepository.observeActiveUser().firstOrNull()?.let { runCatching { timetableActionService.triggerActions(it) } }
		homeworkReminderController.refresh()
		changeWatchController.refresh()
		wakeUpAlarmController.refresh()
		latenessPrompts.refresh()
	}

	// --- Verspätung der Lehrkraft (MEGA Untis) ---

	/** Erfasste Verspätungen und ausgewählte Lehrkräfte des aktiven Profils (null = wird geladen) */
	@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
	val latenessData: StateFlow<com.sapuseven.untis.core.domain.lateness.TeacherLatenessData?> =
		userRepository.observeActiveUser()
			.flatMapLatest { user ->
				if (user == null) kotlinx.coroutines.flow.flowOf(null) else latenessRepository.observe(user.id)
			}
			.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Lehrkräfte aus dem eigenen Stundenplan, ±4 Wochen um heute (`null` = wird noch geladen) */
	private val _myTeachers = kotlinx.coroutines.flow.MutableStateFlow<List<Element>?>(null)
	val myTeachers: StateFlow<List<Element>?> = _myTeachers

	fun loadMyTeachers() {
		if (_myTeachers.value != null) return
		viewModelScope.launch {
			_myTeachers.value = runCatching { getOwnSubjects(userRepository.getActiveUser(), ElementType.TEACHER) }.getOrDefault(emptyList())
		}
	}

	/** „Bei jeder Stunde nachfragen“ ein-/ausschalten und die Nachfragen neu planen */
	/** Lehrer-Verspätung ganz ein- oder ausschalten */
	suspend fun setLatenessEnabled(enabled: Boolean) {
		userSettingsDataSource.updateSettings { teacherLatenessEnabled = enabled }
		latenessPrompts.refresh()
	}

	suspend fun setLatenessAskAll(enabled: Boolean) {
		userSettingsDataSource.updateSettings { teacherLatenessAskAll = enabled }
		latenessPrompts.refresh()
	}

	/** Nur bei diesen Lehrkräften nachfragen */
	suspend fun setLatenessTeachers(selected: Set<Long>) {
		val userId = userRepository.getActiveUser().id
		val current = latenessRepository.observe(userId).first().askTeachers
		(current - selected).takeIf { it.isNotEmpty() }?.let { latenessRepository.setAsk(userId, it, false) }
		(selected - current).takeIf { it.isNotEmpty() }?.let { latenessRepository.setAsk(userId, it, true) }
		latenessPrompts.refresh()
	}

	/** MEGA Untis: Teams-Kanal eines Fachs setzen (null = entfernen) */
	suspend fun setTeamsChannel(subject: String, link: String?) {
		userSettingsDataSource.updateSettings {
			val map = com.sapuseven.untis.core.ai.TeamsChannels.parse(teamsChannels).toMutableMap()
			if (link == null) map.remove(subject) else map[subject] = link
			teamsChannels = com.sapuseven.untis.core.ai.TeamsChannels.serialize(map)
		}
	}

	/** MEGA Untis: wann der Teams-Knopf bei einem Fach erscheint */
	suspend fun setTeamsMode(subject: String, mode: com.sapuseven.untis.core.ai.TeamsMode) {
		userSettingsDataSource.updateSettings {
			val map = com.sapuseven.untis.core.ai.TeamsChannels.parseModes(teamsModes).toMutableMap()
			map[subject] = mode
			teamsModes = com.sapuseven.untis.core.ai.TeamsChannels.serializeModes(map)
		}
	}

	fun profileCount(): Int = runCatching { userRepository.getAllUsers().size }.getOrDefault(0)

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
