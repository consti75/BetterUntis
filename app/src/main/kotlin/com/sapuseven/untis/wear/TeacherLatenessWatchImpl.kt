package com.sapuseven.untis.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import com.sapuseven.untis.core.model.wear.WearLateness
import com.sapuseven.untis.core.model.wear.WearLatenessDone
import com.sapuseven.untis.core.model.wear.WearLatenessPrompt
import com.sapuseven.untis.feature.notifications.lateness.TeacherLatenessWatch
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * MEGA Untis: schickt die Nachfrage „Ist die Lehrkraft schon da?“ an die Uhr-App.
 * Nur Uhren, deren MEGA-Untis-App das kann (Fähigkeit [WearLateness.CAPABILITY_WATCH]) und die
 * gerade erreichbar sind, bekommen sie; sonst bleibt alles wie bisher (Handy-Benachrichtigung).
 */
@Singleton
class TeacherLatenessWatchImpl @Inject constructor(
	@ApplicationContext private val context: Context,
) : TeacherLatenessWatch {
	private companion object {
		const val TAG = "TeacherLatenessWatch"
		const val TIMEOUT_MILLIS = 3_000L
	}

	override suspend fun sendPrompt(prompt: WearLatenessPrompt): Boolean =
		send(WearLateness.PATH_PROMPT, WearLateness.encodePrompt(prompt))

	override suspend fun sendDone(done: WearLatenessDone): Boolean =
		send(WearLateness.PATH_DONE, WearLateness.encodeDone(done))

	private suspend fun send(path: String, data: ByteArray): Boolean = runCatching {
		val nodes = withTimeout(TIMEOUT_MILLIS) {
			Wearable.getCapabilityClient(context)
				.getCapability(WearLateness.CAPABILITY_WATCH, CapabilityClient.FILTER_REACHABLE).awaitResult()
		}.nodes
		nodes.count { node ->
			runCatching {
				withTimeout(TIMEOUT_MILLIS) { Wearable.getMessageClient(context).sendMessage(node.id, path, data).awaitResult() }
			}.isSuccess
		} > 0
	}.getOrElse {
		if (it is kotlinx.coroutines.CancellationException && it !is kotlinx.coroutines.TimeoutCancellationException) throw it
		// Keine Uhr / Wear OS nicht installiert: ganz normal
		Log.d(TAG, "Keine Uhr erreichbar: ${it.javaClass.simpleName}")
		false
	}

	/** Wartet auf eine Play-Services-Aufgabe, ohne einen Thread zu blockieren (abbrechbar) */
	private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
		addOnCompleteListener { task ->
			val error = task.exception
			when {
				task.isCanceled -> cont.cancel()
				error != null -> cont.resumeWithException(error)
				else -> cont.resume(task.result)
			}
		}
	}
}
