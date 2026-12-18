package com.sapuseven.untis.core.ai

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gemeinsamer Zugang zu EmbeddingGemma (Teams-Erkennung und KI-Einstellungssuche): Das Modell wird
 * nur einmal geladen, alle Anfragen laufen nacheinander auf einem Hintergrund-Thread, und nach einer
 * Minute ohne Anfrage wird der Speicher wieder freigegeben.
 */
@Singleton
class EmbeddingService @Inject constructor(
	@ApplicationContext private val context: Context,
	private val downloader: ModelDownloader,
) {
	@OptIn(ExperimentalCoroutinesApi::class)
	private val worker = Dispatchers.IO.limitedParallelism(1)
	private val scope = CoroutineScope(SupervisorJob() + worker)

	private var runner: EmbeddingRunner? = null
	private var releaseJob: Job? = null

	/** Modell heruntergeladen und Gerät geeignet? */
	fun isReady(): Boolean = AiSupport.isSupported && downloader.isReady(AiModel.TEAMS_EMBEDDING)

	/**
	 * Führt [block] mit geladenem Modell aus; `embed` liefert normierte Vektoren.
	 * @return null, wenn das Modell fehlt oder nicht geladen werden konnte
	 */
	suspend fun <T> use(block: (embed: (String) -> FloatArray) -> T): T? = withContext(worker) {
		if (!isReady()) return@withContext null
		releaseJob?.cancel()
		val r = runner ?: runCatching {
			EmbeddingRunner(
				downloader.fileOf(AiModel.TEAMS_EMBEDDING).absolutePath,
				File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
			)
		}.getOrNull()?.also { runner = it } ?: return@withContext null
		try {
			block { text -> r.embed(text) }
		} finally {
			scheduleRelease()
		}
	}

	/** Modell sofort freigeben (z. B. nach dem Löschen) */
	fun release() {
		scope.launch {
			releaseJob?.cancel()
			runner?.close()
			runner = null
		}
	}

	private fun scheduleRelease() {
		releaseJob?.cancel()
		releaseJob = scope.launch {
			delay(60_000)
			runner?.close()
			runner = null
		}
	}

	companion object {
		const val DOCUMENT_PREFIX = "title: none | text: "
		const val QUERY_PREFIX = "task: search result | query: "
	}
}
