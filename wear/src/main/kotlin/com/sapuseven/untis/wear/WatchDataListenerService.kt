package com.sapuseven.untis.wear

import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.sapuseven.untis.core.model.wear.WearLateness
import com.sapuseven.untis.core.model.wear.WearPayload
import java.util.concurrent.TimeUnit

/** Wird von Wear OS gestartet, sobald das Handy neue Daten oder eine Nachfrage schickt */
class WatchDataListenerService : WearableListenerService() {
	override fun onMessageReceived(event: MessageEvent) {
		when (event.path) {
			WearPayload.PATH_LESSON_DETAILS_RESULT -> WearPayload.decodeDetails(event.data)?.let(WatchStore::onDetails)
			// „Ist die Lehrkraft schon da?“
			WearLateness.PATH_PROMPT -> {
				val prompt = WearLateness.decodePrompt(event.data) ?: return
				if (!LatenessNotifier.showPrompt(this, prompt)) {
					// Uhr darf nichts zeigen → Handy soll seine Benachrichtigung auf die Uhr spiegeln
					WatchStore.sendToPhoneBlocking(
						this, WearLateness.PATH_NOT_SHOWN, WearLateness.notShownMessage(prompt.userId, prompt.periodId)
					)
				}
			}
			WearLateness.PATH_DONE -> WearLateness.decodeDone(event.data)?.let { LatenessNotifier.showDone(this, it) }
		}
	}

	override fun onDataChanged(events: DataEventBuffer) {
		events.forEach { event ->
			if (event.type != DataEvent.TYPE_CHANGED || event.dataItem.uri.path != WearPayload.PATH_PAYLOAD) return@forEach
			val asset = DataMapItem.fromDataItem(event.dataItem).dataMap.getAsset(WearPayload.KEY_PAYLOAD) ?: return@forEach
			runCatching {
				val fd = Tasks.await(Wearable.getDataClient(this).getFdForAsset(asset), 20, TimeUnit.SECONDS)
				WatchStore.save(this, fd.inputStream.use { it.readBytes() })
			}
		}
	}
}
