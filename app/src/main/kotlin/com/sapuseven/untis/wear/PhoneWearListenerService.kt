package com.sapuseven.untis.wear

import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.wear.WearLateness
import com.sapuseven.untis.core.model.wear.WearLatenessAnswer
import com.sapuseven.untis.core.model.wear.WearPayload
import com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessPromptEngine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Nachrichten der Uhr (MEGA Untis): "bitte aktualisieren", "Hausaufgabe abgehakt" und
 * Antworten auf die Nachfrage „Ist die Lehrkraft schon da?“.
 */
@AndroidEntryPoint
class PhoneWearListenerService : WearableListenerService() {
	@Inject lateinit var wearSync: WearSync
	@Inject lateinit var completion: HomeworkCompletionRepository
	@Inject lateinit var userRepository: UserRepository
	@Inject lateinit var homeworkReminders: HomeworkReminderController
	@Inject lateinit var lateness: TeacherLatenessPromptEngine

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
			WearLateness.PATH_NOT_SHOWN -> {
				val (userId, periodId) = WearLateness.parseNotShown(event.data) ?: return
				lateness.onWatchCannotShow(userId, periodId)
			}
		}
	}

	/** Antworten der Uhr auf die Verspätungs-Nachfrage (Datenelemente, kommen auch nach Verbindungspausen an) */
	override fun onDataChanged(events: DataEventBuffer) {
		// Erst auslesen: der Puffer wird nach dieser Methode freigegeben
		val answers = events.mapNotNull { event ->
			val item = event.dataItem
			if (event.type != DataEvent.TYPE_CHANGED || item.uri.path?.startsWith(WearLateness.PATH_ANSWER) != true) return@mapNotNull null
			val map = DataMapItem.fromDataItem(item).dataMap
			item.uri to WearLatenessAnswer(
				userId = map.getLong(WearLateness.KEY_USER, -1),
				periodId = map.getLong(WearLateness.KEY_PERIOD, -1),
				arrived = map.getBoolean(WearLateness.KEY_ARRIVED),
				atMillis = map.getLong(WearLateness.KEY_AT, System.currentTimeMillis()),
			)
		}
		if (answers.isEmpty()) return
		// Läuft bereits im Hintergrund-Thread des Dienstes
		runBlocking {
			answers.forEach { (uri, answer) ->
				if (answer.userId >= 0 && answer.periodId >= 0) runCatching {
					if (answer.arrived) lateness.onArrived(answer.userId, answer.periodId, answer.atMillis)
					else lateness.onSkip(answer.userId, answer.periodId)
				}
				// Erledigt: Antwort entfernen, damit sie nicht noch einmal ankommt
				runCatching { Tasks.await(Wearable.getDataClient(this@PhoneWearListenerService).deleteDataItems(uri), 10, TimeUnit.SECONDS) }
			}
		}
	}
}
