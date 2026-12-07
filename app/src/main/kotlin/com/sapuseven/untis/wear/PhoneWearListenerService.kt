package com.sapuseven.untis.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.wear.WearPayload
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/** Nachrichten der Uhr: "bitte aktualisieren" und "Hausaufgabe abgehakt" (MEGA Untis) */
@AndroidEntryPoint
class PhoneWearListenerService : WearableListenerService() {
	@Inject lateinit var wearSync: WearSync
	@Inject lateinit var completion: HomeworkCompletionRepository
	@Inject lateinit var userRepository: UserRepository
	@Inject lateinit var homeworkReminders: HomeworkReminderController

	override fun onMessageReceived(event: MessageEvent) {
		when (event.path) {
			WearPayload.PATH_REQUEST_SYNC -> wearSync.requestSync()
			WearPayload.PATH_LESSON_DETAILS_REQUEST -> {
				val (date, lessonId) = WearPayload.parseLessonDetailsRequest(event.data) ?: return
				wearSync.answerLessonDetails(event.sourceNodeId, date, lessonId)
			}
			WearPayload.PATH_HOMEWORK_DONE -> {
				val (id, done) = WearPayload.parseHomeworkMessage(event.data) ?: return
				// Läuft bereits im Hintergrund-Thread des Dienstes
				runBlocking {
					runCatching { completion.setCompleted(userRepository.getActiveUser().id, id, done) }
				}
				homeworkReminders.refresh()
			}
		}
	}
}
