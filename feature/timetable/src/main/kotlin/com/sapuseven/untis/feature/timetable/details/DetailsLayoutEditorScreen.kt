package com.sapuseven.untis.feature.timetable.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.lateness.TeacherLateness
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.notes.NoteReminder
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.InfoTextType
import com.sapuseven.untis.core.model.timetable.LessonDetails
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodInfoText
import com.sapuseven.untis.core.ui.mega.DetailsLayouts
import com.sapuseven.untis.feature.timetable.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** Ziel „Stunden-Details anordnen“ (aus den Einstellungen) */
@Serializable
data object DetailsLayoutEditorRoute

fun NavGraphBuilder.detailsLayoutEditorScreen(navController: NavController) {
	composable<DetailsLayoutEditorRoute> {
		DetailsLayoutEditorScreen(onBack = { navController.popBackStack() })
	}
}

@HiltViewModel
class DetailsLayoutEditorViewModel @Inject constructor(
	private val userSettings: UserSettingsDataSource,
	private val userRepository: com.sapuseven.untis.core.domain.repository.UserRepository,
	private val getOwnSubjects: com.sapuseven.untis.core.domain.timetable.GetOwnSubjectsUseCase,
) : ViewModel() {
	/** Gespeicherte Anordnungen + „leere Karten zeigen“ (null = noch nicht geladen) */
	val saved: StateFlow<Triple<DetailsLayouts, Boolean, Boolean>?> = userSettings.getSettings()
		.map { Triple(DetailsLayouts.parse(it.detailsLayout, it.detailsLayoutSubjects), !it.detailsHideEmptyCards, it.teacherLatenessEnabled) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Fächer aus dem eigenen Stundenplan (für „Gilt für“); null = noch nicht geladen */
	val mySubjects: StateFlow<List<Element>?> = kotlinx.coroutines.flow.flow {
		emit(runCatching { getOwnSubjects(userRepository.getActiveUser()) }.getOrDefault(emptyList()))
	}.stateIn(viewModelScope, SharingStarted.Lazily, null)

	fun save(layouts: DetailsLayouts, showEmpty: Boolean, then: () -> Unit) {
		viewModelScope.launch {
			userSettings.updateSettings {
				detailsLayout = layouts.standard.serialize()
				detailsLayoutSubjects = layouts.serializeSubjects()
				detailsHideEmptyCards = !showEmpty
			}
			then()
		}
	}
}

@Composable
internal fun DetailsLayoutEditorScreen(
	onBack: () -> Unit,
	viewModel: DetailsLayoutEditorViewModel = hiltViewModel(),
) {
	val saved by viewModel.saved.collectAsStateWithLifecycle()
	val mySubjects by viewModel.mySubjects.collectAsStateWithLifecycle()
	val (layouts, showEmpty, latenessEnabled) = saved ?: return
	val sample = sampleLesson()

	DetailsLayoutEditor(
		initial = layouts,
		initialSubject = null,
		subjects = subjectChoices(null, mySubjects),
		initialShowEmpty = showEmpty,
		period = sample.period,
		details = sample.details,
		note = sample.note,
		lateness = sample.lateness,
		latenessEnabled = latenessEnabled,
		onCancel = onBack,
		onSave = { newLayout, newShowEmpty -> viewModel.save(newLayout, newShowEmpty, onBack) },
	)
}

/** Beispielstunde für die Vorschau (in der Sprache der App) */
private class SampleLesson(
	val period: Period,
	val details: LessonDetailsState,
	val note: LessonNote,
	val lateness: TeacherLatenessData,
)

@Composable
private fun sampleLesson(): SampleLesson {
	val subject = stringResource(R.string.feature_timetable_mega_sample_subject)
	val info = stringResource(R.string.feature_timetable_mega_sample_info)
	val topic = stringResource(R.string.feature_timetable_mega_sample_topic)
	val teacherNote = stringResource(R.string.feature_timetable_mega_sample_teacher_note)
	val homework = stringResource(R.string.feature_timetable_mega_sample_homework)
	val myNote = stringResource(R.string.feature_timetable_mega_sample_my_note)

	return remember(subject, info, topic, teacherNote, homework, myNote) {
		val zone = TimeZone.currentSystemDefault()
		val today = Clock.System.todayIn(zone)
		val start = today.atTime(LocalTime(8, 0))
		val end = today.atTime(LocalTime(8, 45))
		val teacher = Element(-10, ElementType.TEACHER, "MÜL", "Müller", timetableAllowed = false)
		val period = Period(
			id = -1, lessonId = -1, startDateTime = start, endDateTime = end,
			foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
			infoTexts = listOf(PeriodInfoText(InfoTextType.SUBSTITUTION_INFO, info)),
			elements = listOf(
				Element(-11, ElementType.SUBJECT, "BIO", subject, timetableAllowed = false),
				teacher,
				Element(-12, ElementType.CLASS, "8b", "8b", timetableAllowed = false),
				Element(-13, ElementType.ROOM, "B204", "B204", timetableAllowed = false),
			),
		)
		val details = LessonDetailsState.Loaded(
			LessonDetails(
				topic = topic,
				notes = teacherNote,
				homeworks = listOf(
					LessonHomework(-1, homework, assigned = today, due = today.plus(DatePeriod(days = 2)))
				),
			)
		)
		val note = LessonNote(
			key = "sample", start = start, end = end, subject = "BIO", subjectLong = subject,
			text = myNote, reminder = NoteReminder.EVENING_BEFORE
		)
		val lateness = TeacherLatenessData(
			entries = listOf(4, 6, 3).mapIndexed { i, minutes ->
				TeacherLateness(-100L - i, teacher.id, teacher.longName, "BIO", start.minusDays(7 * (i + 1)), minutes)
			}
		)
		SampleLesson(period, details, note, lateness)
	}
}

private fun LocalDateTime.minusDays(days: Int): LocalDateTime =
	date.minus(DatePeriod(days = days)).atTime(time)
