package com.sapuseven.untis.core.ai

import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Was der Teams-Knopf an einer Stelle zeigen soll: ein erkannter Hinweis im Text und/oder der
 * hinterlegte Kanal des Fachs. null-Felder = nichts davon vorhanden.
 */
data class TeamsInfo(val hint: TeamsHint?, val channel: String?)

/**
 * Wo der Teams-Knopf in den Stunden-Details erscheint: [hits] sind die Schlüssel der Texte, in denen
 * Teams erwähnt wird (dort sitzt der Knopf direkt in der Karte). Ohne Treffer, aber mit „immer“
 * zeigen die Details einen einzelnen Knopf.
 */
data class TeamsPlacement(val channel: String?, val hits: Set<String>)

/** Verbindet Teams-Erkennung und Teams-Kanäle je Fach für die Oberfläche */
@Singleton
class TeamsLookup @Inject constructor(
	private val detector: TeamsDetector,
	private val userSettings: UserSettingsDataSource,
) {
	/**
	 * @param subject Kurzname des Fachs (für Kanal und Einstellung „immer / nur wenn erkannt / nie“)
	 * @param texts Infotexte (Stunden-Info, Notiz der Lehrkraft, Hausaufgaben, Vertretungstext)
	 * @return null, wenn der Knopf nicht erscheinen soll
	 */
	suspend fun lookup(subject: String?, texts: List<String>): TeamsInfo? {
		if (!detector.isEnabled()) return null
		val settings = runCatching { userSettings.getSettings().first() }.getOrNull()
		val channel = subject?.let { TeamsChannels.parse(settings?.teamsChannels)[it] }
		val mode = subject?.let { TeamsChannels.parseModes(settings?.teamsModes)[it] } ?: TeamsMode.DETECTED
		when (mode) {
			TeamsMode.OFF -> return null
			TeamsMode.ALWAYS -> return TeamsInfo(null, channel)
			TeamsMode.DETECTED -> {}
		}
		val hint = texts
			.map { stripHtml(it) }
			.filter { it.isNotBlank() }
			.distinct()
			.mapNotNull { runCatching { detector.check(it) }.getOrNull() }
			.maxByOrNull { it.score }
			?: return null
		return TeamsInfo(hint, channel)
	}

	/**
	 * Wie [lookup], prüft aber jeden Text einzeln, damit der Knopf genau dort erscheinen kann, wo Teams
	 * erwähnt wird.
	 * @param texts Schlüssel → Text (Schlüssel frei wählbar, z. B. "notes", "topic", "hw:12")
	 * @return null, wenn der Knopf nirgends erscheinen soll
	 */
	suspend fun place(subject: String?, texts: Map<String, String>): TeamsPlacement? {
		if (!detector.isEnabled()) return null
		val settings = runCatching { userSettings.getSettings().first() }.getOrNull()
		val channel = subject?.let { TeamsChannels.parse(settings?.teamsChannels)[it] }
		val mode = subject?.let { TeamsChannels.parseModes(settings?.teamsModes)[it] } ?: TeamsMode.DETECTED
		if (mode == TeamsMode.OFF) return null
		val checked = HashMap<String, Boolean>()
		val hits = texts.filter { (_, text) ->
			val plain = stripHtml(text)
			plain.isNotBlank() && checked.getOrPut(plain) { runCatching { detector.check(plain) }.getOrNull() != null }
		}.keys
		if (mode == TeamsMode.DETECTED && hits.isEmpty()) return null
		return TeamsPlacement(channel, hits)
	}

	private fun stripHtml(text: String): String =
		text.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
			.replace(Regex("<[^>]*>"), " ")
			.replace("&nbsp;", " ")
			.trim()
}

/** Zugriff aus Compose-Oberflächen ohne eigenes ViewModel */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AiEntryPoint {
	fun teamsLookup(): TeamsLookup
	fun semanticSearch(): SemanticSearch
}
