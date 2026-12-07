package com.sapuseven.untis.wear

import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.sapuseven.untis.core.model.wear.WearPayload
import java.util.concurrent.TimeUnit

/** Wird von Wear OS gestartet, sobald das Handy neue Daten schickt */
class WatchDataListenerService : WearableListenerService() {
	override fun onMessageReceived(event: MessageEvent) {
		if (event.path == WearPayload.PATH_LESSON_DETAILS_RESULT) {
			WearPayload.decodeDetails(event.data)?.let(WatchStore::onDetails)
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
