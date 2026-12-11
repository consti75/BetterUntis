package com.sapuseven.untis.feature.notifications.lateness

import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.changes.TimetableUpdateListener
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository
import com.sapuseven.untis.core.domain.worker.TimetableHandler
import com.sapuseven.untis.core.model.timetable.Timetable
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Verbindet die Nachfrage „Ist die Lehrkraft schon da?“ mit dem Rest der App:
 * täglicher Stundenplan-Abruf, Echtzeit-Modus und Änderungen in den Stunden-Details.
 */
@Singleton
class TeacherLatenessPromptControllerImpl @Inject constructor(
	private val engine: TeacherLatenessPromptEngine,
	private val repository: TeacherLatenessRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
) : TeacherLatenessPromptController, TimetableHandler, TimetableUpdateListener {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch { runCatching { engine.rescheduleAll() } }
	}

	override suspend fun isEnabled(user: User): Boolean = isEnabled(user.id)

	override suspend fun onNewTimetable(user: User, timetable: Timetable) {
		engine.reschedule(user.id)
	}

	override suspend fun onTimetableChanged(userId: Long) {
		if (isEnabled(userId)) engine.reschedule(userId)
	}

	/** Eingeschaltet: „Bei jeder Stunde nachfragen“ oder mindestens eine Lehrkraft ausgewählt */
	private suspend fun isEnabled(userId: Long): Boolean =
		userSettingsDataSource.getSettings(userId).first().teacherLatenessAskAll ||
				repository.observe(userId).first().askTeachers.isNotEmpty()
}
