package com.sapuseven.untis.feature.infocenter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.grades.GradeBookRepository
import com.sapuseven.untis.core.domain.grades.GradeScale
import com.sapuseven.untis.core.domain.grades.isMain
import com.sapuseven.untis.core.domain.grades.withMain
import com.sapuseven.untis.core.domain.grades.withScale
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.GetOwnSubjectsUseCase
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.model.grades.OwnExam
import com.sapuseven.untis.core.model.timetable.Element
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/** Ein Fach zur Auswahl beim Eintragen: Kurzname und Langname */
data class SubjectChoice(val short: String, val long: String) {
	val displayName get() = long.ifBlank { short }
}

/**
 * Selbst eingetragene Noten und Prüfungen (MEGA Untis). Alles bleibt auf dem Handy.
 */
@HiltViewModel
class GradesViewModel @Inject constructor(
	userRepository: UserRepository,
	private val gradeBook: GradeBookRepository,
	private val getOwnSubjects: GetOwnSubjectsUseCase,
	private val reminders: HomeworkReminderController,
	private val halfYearUseCase: com.sapuseven.untis.core.domain.region.HalfYearUseCase,
	private val userSettings: com.sapuseven.untis.core.datastore.UserSettingsDataSource,
) : ViewModel() {
	private val currentUser = userRepository.observeActiveUser()

	/** MEGA Untis: Einteilung in Halbjahre (Bundesland, Halbjahreszeugnis) */
	val halfYear: StateFlow<com.sapuseven.untis.core.domain.region.HalfYearInfo?> = currentUser
		.filterNotNull()
		.flatMapLatest { halfYearUseCase(it) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Für welches Halbjahr (Schuljahr * 10 + Halbjahr) der Hinweis „Neues Halbjahr“ schon gesehen wurde */
	val halfYearHintSeen: StateFlow<Int?> = currentUser
		.filterNotNull()
		.flatMapLatest { user -> userSettings.getSettings(user.id).mapLatest { it.halfYearHintSeen } }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	fun markHalfYearHintSeen(key: Int) {
		viewModelScope.launch { userSettings.updateSettings { halfYearHintSeen = key } }
	}

	val book: StateFlow<GradeBook?> = currentUser
		.filterNotNull()
		.flatMapLatest { gradeBook.observe(it.id) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	/** Eigene Fächer aus dem Stundenplan; null = wird noch geladen */
	val subjects: StateFlow<List<SubjectChoice>?> = currentUser
		.filterNotNull()
		.mapLatest { user ->
			getOwnSubjects(user)
				.map { it.toChoice() }
				.sortedBy { it.displayName.lowercase() }
		}
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	private fun Element.toChoice() = SubjectChoice(shortName, longName)

	private fun edit(transform: (GradeBook) -> GradeBook, after: () -> Unit = {}) {
		viewModelScope.launch {
			val user = currentUser.first() ?: return@launch
			gradeBook.update(user.id, transform)
			after()
		}
	}

	private fun newId() = System.currentTimeMillis()

	fun addGrade(
		subject: SubjectChoice, mainSubject: Boolean, type: GradeType, value: Double, date: LocalDate, note: String,
		scale: GradeScale, period: HalfYearPeriod,
	) = edit({ book ->
		val points = scale == GradeScale.POINTS
		val updated = book.copy(
			grades = book.grades + Grade(newId(), subject.short, subject.long, type, value, date, note.trim(), points)
		)
		// Punkte: nur eine geänderte Gewichtung merken, sonst gilt weiter die vom letzten Halbjahr
		if (points && book.isMain(scale, period, subject.short, subject.long) == mainSubject) updated
		else updated.withMain(scale, period, subject.short, mainSubject)
	})

	fun deleteGrade(id: Long) = edit({ book -> book.copy(grades = book.grades.filterNot { it.id == id }) })

	fun setMainSubject(subject: String, mainSubject: Boolean, scale: GradeScale, period: HalfYearPeriod) =
		edit({ it.withMain(scale, period, subject, mainSubject) })

	/** Oberstufenmodus: Noten oder Punkte für ein Schuljahr */
	fun setScale(schoolYear: Int, scale: GradeScale, currentYear: Int) = edit({ it.withScale(schoolYear, scale, currentYear) })

	fun addExam(subject: SubjectChoice, type: GradeType, date: LocalDate, note: String) = edit({ book ->
		book.copy(ownExams = book.ownExams + OwnExam(newId(), subject.short, subject.long, type, date, note.trim()))
	}, after = reminders::refresh)

	fun addHomework(subject: SubjectChoice, due: LocalDate, text: String) = edit({ book ->
		book.copy(ownHomework = book.ownHomework + com.sapuseven.untis.core.model.grades.OwnHomework(newId(), subject.short, subject.long, due, text.trim()))
	}, after = reminders::refresh)

	fun setHomeworkDone(id: Long, done: Boolean) = edit({ book ->
		book.copy(ownHomework = book.ownHomework.map { if (it.id == id) it.copy(done = done) else it })
	}, after = reminders::refresh)

	fun deleteHomework(id: Long) = edit({ book ->
		book.copy(ownHomework = book.ownHomework.filterNot { it.id == id })
	}, after = reminders::refresh)

	fun deleteExam(id: Long) = edit({ book ->
		book.copy(ownExams = book.ownExams.filterNot { it.id == id })
	}, after = reminders::refresh)
}
