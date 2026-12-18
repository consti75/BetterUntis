package com.sapuseven.untis.core.ai

import android.content.Context
import android.util.LruCache
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Ergebnis der Teams-Erkennung für einen Text */
data class TeamsHint(val score: Float, val sentence: String, val byKeyword: Boolean)

/**
 * Erkennt in Infotexten (Stunde, Hausaufgabe, Vertretung) Hinweise auf Microsoft Teams, z. B.
 * „Arbeitsauftrag steht im Kanal“ – auch ohne dass das Wort „Teams“ vorkommt.
 *
 * Arbeitsweise: Der Text wird in Sätze zerlegt; jeder Satz wird mit EmbeddingGemma in einen
 * Vektor umgewandelt und mit ~15 Beispielsätzen verglichen (Skalarprodukt normierter Vektoren).
 * Ab der eingestellten Schwelle (Standard 0,4 = höchste Empfindlichkeit) gilt der Text als Teams-Hinweis.
 *
 * Alles läuft auf dem Gerät. Ergebnisse werden je Text zwischengespeichert, das Modell wird nach
 * einer Minute ohne Anfragen wieder freigegeben.
 */
@Singleton
class TeamsDetector @Inject constructor(
	@ApplicationContext private val context: Context,
	private val downloader: ModelDownloader,
	private val globalSettings: GlobalSettingsDataSource,
) {
	@OptIn(ExperimentalCoroutinesApi::class)
	private val worker = Dispatchers.IO.limitedParallelism(1)
	private val scope = CoroutineScope(SupervisorJob() + worker)

	private var runner: EmbeddingRunner? = null
	private var examples: List<FloatArray>? = null
	private var releaseJob: Job? = null

	private val memoryCache = LruCache<String, Float>(400)
	private val cacheFile: File get() = File(context.noBackupFilesDir, "ki-cache/teams-${CACHE_VERSION}.json")
	private var diskCache: MutableMap<String, Float>? = null

	/** Ist die Erkennung eingeschaltet (Hauptschalter + Teams-Schalter)? */
	suspend fun isEnabled(): Boolean {
		val s = globalSettings.getSettings().first()
		return s.aiEnabled && s.aiTeams && AiSupport.isSupported
	}

	/**
	 * Prüft einen Infotext; null, wenn kein Teams-Hinweis erkannt wurde oder die Erkennung aus ist.
	 * Das Wort „Teams“ zählt immer sofort, auch solange das Modell noch lädt.
	 */
	suspend fun check(text: String?): TeamsHint? {
		if (text.isNullOrBlank() || !isEnabled()) return null
		keywordHint(text)?.let { return it }
		if (!downloader.isReady(AiModel.TEAMS_EMBEDDING)) return null
		val threshold = globalSettings.getSettings().first().aiTeamsThreshold
		val best = scoreSentences(text) ?: return null
		return best.takeIf { it.score >= threshold }
	}

	/** Für die Testansicht: Ähnlichkeit jedes Satzes (ohne Schwelle, ohne Schlüsselwort) */
	suspend fun debugScores(text: String): List<Pair<String, Float>>? = withContext(worker) {
		if (!AiSupport.isSupported || !downloader.isReady(AiModel.TEAMS_EMBEDDING)) return@withContext null
		val ex = ensureLoaded()
		splitSentences(text).map { it to similarity(ex, it) }.also { scheduleRelease() }
	}

	private fun keywordHint(text: String): TeamsHint? {
		val match = KEYWORD.find(text) ?: return null
		val sentence = splitSentences(text).firstOrNull { KEYWORD.containsMatchIn(it) } ?: match.value
		return TeamsHint(1f, sentence, byKeyword = true)
	}

	private suspend fun scoreSentences(text: String): TeamsHint? = withContext(worker) {
		val sentences = splitSentences(text)
		if (sentences.isEmpty()) return@withContext null
		val cached = sentences.map { it to cachedScore(it) }
		val missing = cached.filter { it.second == null }.map { it.first }
		val scores = if (missing.isEmpty()) cached.associate { it.first to it.second!! } else {
			val ex = runCatching { ensureLoaded() }.getOrNull() ?: return@withContext null
			val computed = missing.associateWith { runCatching { similarity(ex, it) }.getOrDefault(0f) }
			computed.forEach { (s, v) -> storeScore(s, v) }
			saveDiskCache()
			scheduleRelease()
			cached.associate { (s, v) -> s to (v ?: computed[s] ?: 0f) }
		}
		scores.maxByOrNull { it.value }?.let { TeamsHint(it.value, it.key, byKeyword = false) }
	}

	private fun similarity(examples: List<FloatArray>, sentence: String): Float {
		val v = runner!!.embed(QUERY_PREFIX + sentence)
		return examples.maxOf { dot(it, v) }
	}

	private fun ensureLoaded(): List<FloatArray> {
		releaseJob?.cancel()
		val r = runner ?: EmbeddingRunner(
			downloader.fileOf(AiModel.TEAMS_EMBEDDING).absolutePath,
			File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
		).also { runner = it }
		return examples ?: loadExamples(r).also { examples = it }
	}

	/** Vektoren der Beispielsätze: einmal berechnen, danach aus einer Datei lesen */
	private fun loadExamples(r: EmbeddingRunner): List<FloatArray> {
		val file = File(context.noBackupFilesDir, "ki-cache/teams-beispiele-${CACHE_VERSION}.bin")
		runCatching {
			DataInputStream(file.inputStream().buffered()).use { input ->
				val count = input.readInt()
				val dim = input.readInt()
				if (count == TEAMS_EXAMPLES.size) return List(count) { FloatArray(dim) { input.readFloat() } }
			}
		}
		val vectors = TEAMS_EXAMPLES.map { r.embed(DOCUMENT_PREFIX + it) }
		runCatching {
			file.parentFile?.mkdirs()
			DataOutputStream(file.outputStream().buffered()).use { out ->
				out.writeInt(vectors.size)
				out.writeInt(vectors.first().size)
				vectors.forEach { v -> v.forEach(out::writeFloat) }
			}
		}
		return vectors
	}

	private fun scheduleRelease() {
		releaseJob?.cancel()
		releaseJob = scope.launch {
			delay(60_000)
			runner?.close()
			runner = null
		}
	}

	private fun cachedScore(sentence: String): Float? {
		memoryCache.get(sentence)?.let { return it }
		return loadDiskCache()[sentence]?.also { memoryCache.put(sentence, it) }
	}

	private fun storeScore(sentence: String, score: Float) {
		memoryCache.put(sentence, score)
		val map = loadDiskCache()
		map[sentence] = score
		// nicht endlos wachsen lassen: älteste Einträge zuerst raus
		while (map.size > 3000) map.remove(map.keys.first())
	}

	private fun loadDiskCache(): MutableMap<String, Float> = diskCache ?: runCatching {
		val json = JSONObject(cacheFile.readText())
		LinkedHashMap<String, Float>().apply { json.keys().forEach { put(it, json.getDouble(it).toFloat()) } }
	}.getOrElse { LinkedHashMap() }.also { diskCache = it }

	private fun saveDiskCache() {
		val map = diskCache ?: return
		runCatching {
			cacheFile.parentFile?.mkdirs()
			cacheFile.writeText(JSONObject(map.mapValues { it.value.toDouble() }).toString())
		}
	}

	/** Löscht zwischengespeicherte Ergebnisse (z. B. nach Löschen des Modells) */
	fun clearCache() {
		scope.launch {
			memoryCache.evictAll()
			diskCache = null
			examples = null
			runner?.close()
			runner = null
			File(context.noBackupFilesDir, "ki-cache").deleteRecursively()
		}
	}

	companion object {
		private const val CACHE_VERSION = 1
		private const val DOCUMENT_PREFIX = "title: none | text: "
		private const val QUERY_PREFIX = "task: search result | query: "
		private val KEYWORD = Regex("\\bteams\\b|ms-teams|teams\\.microsoft", RegexOption.IGNORE_CASE)

		/** Zerlegt einen Infotext in Sätze (auch an Zeilenumbrüchen und Aufzählungen) */
		fun splitSentences(text: String): List<String> =
			text.split(Regex("(?<=[.!?])\\s+|\\n+|\\s*[•;]\\s*"))
				.map { it.trim().trim('-', '*', '–').trim() }
				.filter { it.length >= 4 }
				.distinct()
				.take(12)

		fun dot(a: FloatArray, b: FloatArray): Float {
			var sum = 0f
			for (i in 0 until minOf(a.size, b.size)) sum += a[i] * b[i]
			return sum
		}

		/** Typische Sätze, mit denen Lehrkräfte auf Teams verweisen (ohne immer „Teams“ zu sagen) */
		val TEAMS_EXAMPLES = listOf(
			"Den Arbeitsauftrag findet ihr in Teams.",
			"Die Aufgaben stehen im Kanal eurer Klasse.",
			"Bitte bearbeitet die Aufgabe, die ich online gestellt habe.",
			"Die Abgabe erfolgt über die Aufgabenfunktion bis Freitag.",
			"Ladet eure Ergebnisse bis Sonntag hoch.",
			"Das Material liegt im Kursnotizbuch.",
			"Die Arbeitsblätter findet ihr in den Dateien des Kurses.",
			"Schaut bitte in den Chat, dort steht alles Weitere.",
			"Der Unterricht findet heute als Videokonferenz statt.",
			"Wir treffen uns online in der Besprechung.",
			"Eigenverantwortliches Arbeiten: Aufgaben wurden digital gestellt.",
			"Selbstständiges Arbeiten nach dem Auftrag auf der Lernplattform.",
			"Infos zur Vertretung habe ich euch geschickt, bitte nachlesen.",
			"Die Präsentation ist hochgeladen, bitte bis zur nächsten Stunde ansehen.",
			"Arbeitet das Lernvideo durch und beantwortet die Fragen im Formular.",
		)
	}
}
