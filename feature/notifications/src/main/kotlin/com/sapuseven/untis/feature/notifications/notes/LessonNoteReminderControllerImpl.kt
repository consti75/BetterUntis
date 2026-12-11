package com.sapuseven.untis.feature.notifications.notes

import com.sapuseven.untis.core.domain.notes.LessonNoteReminderController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LessonNoteReminderControllerImpl @Inject constructor(
	private val engine: LessonNoteReminderEngine,
) : LessonNoteReminderController {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch {
			engine.setupChannel()
			runCatching { engine.run() }
		}
	}
}
