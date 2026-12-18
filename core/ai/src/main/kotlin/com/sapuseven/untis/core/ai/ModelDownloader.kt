package com.sapuseven.untis.core.ai

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/** Zustand eines KI-Modells auf dem Gerät */
sealed interface ModelState {
	/** Nicht heruntergeladen; [partialBytes] > 0, wenn ein abgebrochener Download fortgesetzt werden kann */
	data class Missing(val partialBytes: Long = 0) : ModelState

	data class Downloading(val doneBytes: Long, val totalBytes: Long) : ModelState {
		val progress: Float get() = if (totalBytes > 0) (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
	}

	/** Prüfsumme wird kontrolliert */
	data object Verifying : ModelState

	data class Ready(val bytes: Long) : ModelState

	data class Failed(val error: DownloadError, val partialBytes: Long) : ModelState
}

enum class DownloadError { NETWORK, CHECKSUM, STORAGE, NOT_AVAILABLE }

/**
 * Lädt KI-Modelle bei Bedarf herunter.
 *
 * - Speicherort: `noBackupFilesDir/ki-modelle` (nicht in Android-Sicherungen, wird bei
 *   „Speicher leeren“ entfernt)
 * - Abgebrochene Downloads werden mit HTTP-Range fortgesetzt
 * - Erst nach erfolgreicher SHA-256-Prüfung gilt ein Modell als bereit
 * - Läuft im Hintergrund weiter, auch wenn man die Einstellungen verlässt
 */
@Singleton
class ModelDownloader @Inject constructor(
	@ApplicationContext private val context: Context,
) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val jobs = mutableMapOf<AiModel, Job>()

	private val dir: File get() = File(context.noBackupFilesDir, "ki-modelle").apply { mkdirs() }

	fun fileOf(model: AiModel): File = File(dir, model.fileName)
	private fun partOf(model: AiModel): File = File(dir, model.fileName + ".part")

	private val _states = MutableStateFlow(AiModel.entries.associateWith { initialState(it) })
	val states: StateFlow<Map<AiModel, ModelState>> = _states.asStateFlow()

	init {
		// Dateien von Modellen, die es nicht mehr gibt (z. B. der frühere KI-Assistent), wegräumen
		scope.launch {
			val known = AiModel.entries.flatMap { listOf(it.fileName, it.fileName + ".part") }.toSet()
			dir.listFiles()?.filter { it.name !in known }?.forEach { it.deleteRecursively() }
		}
	}

	fun state(model: AiModel): ModelState = _states.value[model] ?: ModelState.Missing()

	fun isReady(model: AiModel): Boolean = state(model) is ModelState.Ready

	private fun initialState(model: AiModel): ModelState {
		val file = fileOf(model)
		val part = partOf(model)
		return when {
			file.exists() -> ModelState.Ready(file.length())
			part.exists() -> ModelState.Missing(part.length())
			else -> ModelState.Missing()
		}
	}

	private fun set(model: AiModel, state: ModelState) = _states.update { it + (model to state) }

	/** Startet (oder setzt fort) den Download; tut nichts, wenn er schon läuft oder fertig ist */
	fun download(model: AiModel) {
		if (jobs[model]?.isActive == true || isReady(model)) return
		val sha = model.sha256
		if (sha == null) {
			set(model, ModelState.Failed(DownloadError.NOT_AVAILABLE, 0))
			return
		}
		jobs[model] = scope.launch {
			val part = partOf(model)
			try {
				fetch(model, part)
				set(model, ModelState.Verifying)
				if (!sha256Of(part).equals(sha, ignoreCase = true)) {
					part.delete()
					set(model, ModelState.Failed(DownloadError.CHECKSUM, 0))
					return@launch
				}
				val file = fileOf(model)
				if (!part.renameTo(file)) throw IOException("Umbenennen fehlgeschlagen")
				set(model, ModelState.Ready(file.length()))
			} catch (e: kotlinx.coroutines.CancellationException) {
				set(model, ModelState.Missing(part.length()))
				throw e
			} catch (e: Exception) {
				val error = if (e is IOException && dir.usableSpace < model.sizeBytes - part.length()) DownloadError.STORAGE else DownloadError.NETWORK
				set(model, ModelState.Failed(error, part.length()))
			}
		}
	}

	/** Bricht den Download ab; das bisher Geladene bleibt für später */
	fun cancel(model: AiModel) {
		jobs.remove(model)?.cancel()
	}

	/** Löscht das Modell (und einen halben Download) */
	fun delete(model: AiModel) {
		cancel(model)
		fileOf(model).delete()
		partOf(model).delete()
		set(model, ModelState.Missing())
	}

	/** Belegter Speicher aller Modelle */
	fun totalBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

	private suspend fun fetch(model: AiModel, part: File) {
		var url = URL(model.url)
		var redirects = 0
		while (true) {
			coroutineContext.ensureActive()
			val start = if (part.exists()) part.length() else 0L
			val connection = (url.openConnection() as HttpURLConnection).apply {
				instanceFollowRedirects = false
				connectTimeout = 20_000
				readTimeout = 30_000
				setRequestProperty("User-Agent", "MEGA-Untis-App")
				if (start > 0) setRequestProperty("Range", "bytes=$start-")
			}
			try {
				val code = connection.responseCode
				when {
					code in 300..399 -> {
						val location = connection.getHeaderField("Location") ?: throw IOException("Weiterleitung ohne Ziel")
						if (++redirects > 5) throw IOException("Zu viele Weiterleitungen")
						url = URL(url, location)
						if (url.protocol != "https") throw IOException("Unsichere Weiterleitung")
						continue
					}
					// Schon alles da: nur noch prüfen
					code == 416 && start > 0 -> return
					code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_PARTIAL -> {
						val resume = code == HttpURLConnection.HTTP_PARTIAL
						val offset = if (resume) start else 0L
						val total = offset + connection.contentLengthLong.coerceAtLeast(0L)
						RandomAccessFile(part, "rw").use { out ->
							out.setLength(offset)
							out.seek(offset)
							val buffer = ByteArray(64 * 1024)
							var done = offset
							var lastReport = 0L
							connection.inputStream.use { input ->
								while (true) {
									coroutineContext.ensureActive()
									val read = input.read(buffer)
									if (read < 0) break
									out.write(buffer, 0, read)
									done += read
									if (done - lastReport > 512 * 1024) {
										lastReport = done
										set(model, ModelState.Downloading(done, if (total > 0) total else model.sizeBytes))
									}
								}
							}
						}
						return
					}

					else -> throw IOException("HTTP $code")
				}
			} finally {
				connection.disconnect()
			}
		}
	}

	private suspend fun sha256Of(file: File): String {
		val digest = MessageDigest.getInstance("SHA-256")
		file.inputStream().use { input ->
			val buffer = ByteArray(256 * 1024)
			while (true) {
				coroutineContext.ensureActive()
				val read = input.read(buffer)
				if (read < 0) break
				digest.update(buffer, 0, read)
			}
		}
		return digest.digest().joinToString("") { "%02x".format(it) }
	}
}
