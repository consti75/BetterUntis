package com.sapuseven.untis.core.ai

import android.content.Context
import android.util.LruCache
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MEGA Untis: KI-Einstellungssuche. Findet Einstellungen auch dann, wenn man andere Worte benutzt
 * („Handy soll leise sein“ → „Automatisch stummschalten“). Jeder Eintrag wird einmal mit
 * EmbeddingGemma in einen Vektor umgewandelt (je Sprache, danach aus einer Datei), die Suche wird
 * damit verglichen. Alles läuft auf dem Handy.
 */
@Singleton
class SemanticSearch @Inject constructor(
	@ApplicationContext private val context: Context,
	private val embeddings: EmbeddingService,
	private val globalSettings: GlobalSettingsDataSource,
) {
	private val mutex = Mutex()
	private var documentsKey: Int? = null
	private var vectors: List<FloatArray>? = null
	private val queryCache = LruCache<String, FloatArray>(50)

	/** Eingeschaltet (KI an, Einstellungssuche an) und Modell vorhanden? */
	suspend fun isEnabled(): Boolean {
		val s = globalSettings.getSettings().first()
		return s.aiEnabled && s.aiSettingsSearch && embeddings.isReady()
	}

	/**
	 * Berechnet (oder lädt) die Vektoren der Einträge. Beim ersten Mal je Sprache dauert das einige
	 * Sekunden.
	 * @return false, wenn die KI-Suche gerade nicht möglich ist
	 */
	suspend fun prepare(documents: List<String>): Boolean = documentVectors(documents) != null

	/**
	 * @return Ähnlichkeit der Suche zu jedem Eintrag (gleiche Reihenfolge wie [documents]) oder null
	 */
	suspend fun rank(query: String, documents: List<String>): List<Float>? {
		val docs = documentVectors(documents) ?: return null
		val q = query.trim().lowercase()
		val vector = queryCache.get(q) ?: embeddings.use { embed -> embed(EmbeddingService.QUERY_PREFIX + q) }
			?.also { queryCache.put(q, it) } ?: return null
		return docs.map { TeamsDetector.dot(it, vector) }
	}

	private suspend fun documentVectors(documents: List<String>): List<FloatArray>? = mutex.withLock {
		val key = documents.joinToString("\n").hashCode()
		if (documentsKey == key) vectors?.let { return@withLock it }
		if (!isEnabled()) return@withLock null

		val file = File(context.noBackupFilesDir, "ki-cache/suche-$CACHE_VERSION-$key.bin")
		val loaded = runCatching {
			DataInputStream(file.inputStream().buffered()).use { input ->
				val count = input.readInt()
				val dim = input.readInt()
				if (count != documents.size) null else List(count) { FloatArray(dim) { input.readFloat() } }
			}
		}.getOrNull()

		val result = loaded ?: embeddings.use { embed ->
			documents.map { embed(EmbeddingService.DOCUMENT_PREFIX + it) }
		}?.also { computed ->
			runCatching {
				file.parentFile?.listFiles { f -> f.name.startsWith("suche-") }?.forEach { it.delete() }
				file.parentFile?.mkdirs()
				DataOutputStream(file.outputStream().buffered()).use { out ->
					out.writeInt(computed.size)
					out.writeInt(computed.first().size)
					computed.forEach { v -> v.forEach(out::writeFloat) }
				}
			}
		} ?: return@withLock null

		documentsKey = key
		vectors = result
		result
	}

	/** Gespeicherte Vektoren vergessen (z. B. nach dem Löschen des Modells) */
	fun clear() {
		documentsKey = null
		vectors = null
		queryCache.evictAll()
	}

	companion object {
		private const val CACHE_VERSION = 1

		/** Beste Treffer: höchstens [max], über [minScore] und nicht weit hinter dem besten */
		fun bestMatches(scores: List<Float>, max: Int = 3, minScore: Float = 0.38f, spread: Float = 0.08f): List<Int> {
			val top = scores.maxOrNull() ?: return emptyList()
			if (top < minScore) return emptyList()
			return scores.indices
				.filter { scores[it] >= minScore && scores[it] >= top - spread }
				.sortedByDescending { scores[it] }
				.take(max)
		}
	}
}
