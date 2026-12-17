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

/** Verbindet Teams-Erkennung und Teams-Kanäle je Fach für die Oberfläche */
@Singleton
class TeamsLookup @Inject constructor(
	private val detector: TeamsDetector,
	private val userSettings: UserSettingsDataSource,
) {
	/**
	 * @param subject Kurzname des Fachs (für den hinterlegten Kanal)
	 * @param texts Infotexte (Stunden-Info, Notiz der Lehrkraft, Hausaufgaben, Vertretungstext)
	 * @return null, wenn weder ein Hinweis erkannt wurde noch ein Kanal hinterlegt ist
	 */
	suspend fun lookup(subject: String?, texts: List<String>): TeamsInfo? {
		val channels = runCatching { TeamsChannels.parse(userSettings.getSettings().first().teamsChannels) }.getOrDefault(emptyMap())
		val channel = subject?.let { channels[it] }
		val hint = texts
			.map { stripHtml(it) }
			.filter { it.isNotBlank() }
			.distinct()
			.mapNotNull { runCatching { detector.check(it) }.getOrNull() }
			.maxByOrNull { it.score }
		if (hint == null && channel == null) return null
		return TeamsInfo(hint, channel)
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
}
