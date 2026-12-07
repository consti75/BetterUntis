package com.sapuseven.untis.wear

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.sapuseven.untis.core.model.wear.WearPayload
import com.sapuseven.untis.wear.complication.NextLessonComplicationService
import com.sapuseven.untis.wear.tile.NextLessonTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Speichert die vom Handy geschickten Daten auf der Uhr und meldet Änderungen an
 * App, Kachel und Zifferblatt-Feld (MEGA Untis).
 */
object WatchStore {
	private const val TAG = "MegaWatch"
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val _payload = MutableStateFlow<WearPayload?>(null)
	val payload: StateFlow<WearPayload?> = _payload.asStateFlow()

	/** true, solange auf die erste Antwort vom Handy gewartet wird */
	val syncing = MutableStateFlow(false)

	@Volatile
	private var loaded = false

	private fun file(context: Context) = File(context.filesDir, "payload.json")

	/** Gespeicherte Daten laden (schnell, ohne Verbindung) */
	fun load(context: Context): WearPayload? {
		if (!loaded) synchronized(this) {
			if (!loaded) {
				_payload.value = runCatching { WearPayload.decode(file(context).readBytes()) }.getOrNull()
				loaded = true
			}
		}
		return _payload.value
	}

	/** Neue Daten vom Handy übernehmen */
	fun save(context: Context, bytes: ByteArray) {
		val decoded = WearPayload.decode(bytes) ?: return
		val current = _payload.value
		if (current != null && current.generatedAt > decoded.generatedAt) return
		runCatching { file(context).writeBytes(bytes) }
		_payload.value = decoded
		loaded = true
		syncing.value = false
		refreshSurfaces(context)
	}

	/** Kachel und Zifferblatt-Feld neu zeichnen lassen */
	fun refreshSurfaces(context: Context) {
		runCatching { TileService.getUpdater(context).requestUpdate(NextLessonTileService::class.java) }
		runCatching {
			ComplicationDataSourceUpdateRequester
				.create(context, ComponentName(context, NextLessonComplicationService::class.java))
				.requestUpdateAll()
		}
	}

	/** Beim Öffnen: letzten Stand aus der Datenschicht lesen und das Handy um frische Daten bitten */
	fun refresh(context: Context) {
		val app = context.applicationContext
		syncing.value = true
		scope.launch {
			runCatching {
				val items = Tasks.await(Wearable.getDataClient(app).dataItems, 10, TimeUnit.SECONDS)
				items.forEach { item ->
					if (item.uri.path == WearPayload.PATH_PAYLOAD) {
						val asset = DataMapItem.fromDataItem(item).dataMap.getAsset(WearPayload.KEY_PAYLOAD)
						if (asset != null) {
							val stream = Tasks.await(Wearable.getDataClient(app).getFdForAsset(asset), 10, TimeUnit.SECONDS).inputStream
							save(app, stream.use { it.readBytes() })
						}
					}
				}
				items.release()
			}.onFailure { Log.w(TAG, "Datenschicht nicht lesbar", it) }

			val sent = sendToPhone(app, WearPayload.PATH_REQUEST_SYNC, ByteArray(0))
			if (!sent) syncing.value = false
			else {
				// Spätestens nach 30 s nicht mehr "lädt …" anzeigen
				kotlinx.coroutines.delay(30_000)
				syncing.value = false
			}
		}
	}

	/** Hausaufgabe auf der Uhr abhaken – sofort anzeigen, dann ans Handy schicken */
	fun setHomeworkDone(context: Context, id: Long, done: Boolean) {
		val app = context.applicationContext
		val current = _payload.value ?: return
		val updated = current.copy(homeworks = current.homeworks.map { if (it.id == id) it.copy(completed = done) else it })
		_payload.value = updated
		scope.launch {
			runCatching { file(app).writeBytes(updated.encode()) }
			sendToPhone(app, WearPayload.PATH_HOMEWORK_DONE, WearPayload.homeworkMessage(id, done))
		}
	}

	private fun sendToPhone(context: Context, path: String, data: ByteArray): Boolean = runCatching {
		val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, 10, TimeUnit.SECONDS)
		nodes.forEach { node ->
			runCatching { Tasks.await(Wearable.getMessageClient(context).sendMessage(node.id, path, data), 10, TimeUnit.SECONDS) }
		}
		nodes.isNotEmpty()
	}.getOrElse {
		Log.w(TAG, "Handy nicht erreichbar", it)
		false
	}
}
