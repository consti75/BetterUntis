package com.sapuseven.untis.core.model.wear

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * MEGA Untis: Nachfrage „Ist die Lehrkraft schon da?“ direkt auf der Uhr.
 *
 * Ablauf:
 * 1. Handy → Uhr (Nachricht [WearLateness.PATH_PROMPT]): [WearLatenessPrompt]. Die Uhr-App zeigt
 *    eine eigene Benachrichtigung mit kurzem Vibrieren und den Knöpfen „Jetzt da“ / „Nicht erfassen“.
 * 2. Uhr → Handy (Datenelement unter [WearLateness.PATH_ANSWER]): Antwort mit dem Zeitpunkt des Tippens.
 *    Datenelemente kommen auch nach einer kurzen Verbindungspause noch an.
 * 3. Handy → Uhr (Nachricht [WearLateness.PATH_DONE]): [WearLatenessDone] – „Gespeichert …“ zeigen
 *    oder die Nachfrage entfernen (z. B. wenn am Handy geantwortet wurde).
 *
 * Kann die Uhr keine Benachrichtigung zeigen (Erlaubnis fehlt), meldet sie das mit
 * [WearLateness.PATH_NOT_SHOWN]; das Handy spiegelt dann seine eigene Benachrichtigung auf die Uhr.
 * Alle Texte kommen vom Handy, damit sie in der Sprache der App erscheinen.
 */
@Serializable
data class WearLatenessPrompt(
	val userId: Long,
	val periodId: Long,
	/** Stundenbeginn und -ende (Millisekunden seit 1970) */
	val startMillis: Long,
	val endMillis: Long,
	val title: String,
	val text: String,
	val arrivedLabel: String,
	val skipLabel: String,
	/** Kurz anzeigen, nachdem „Jetzt da“ getippt wurde */
	val savingText: String,
)

@Serializable
data class WearLatenessDone(
	val userId: Long,
	val periodId: Long,
	/** true = gespeichert ([title]/[text] kurz zeigen), false = Nachfrage nur entfernen */
	val saved: Boolean,
	val title: String = "",
	val text: String = "",
)

/** Uhr → Handy: Antwort auf eine Nachfrage */
data class WearLatenessAnswer(
	val userId: Long,
	val periodId: Long,
	/** true = „Jetzt da“, false = „Nicht erfassen“ */
	val arrived: Boolean,
	/** Zeitpunkt des Tippens auf der Uhr (Millisekunden seit 1970) */
	val atMillis: Long,
)

object WearLateness {
	/** Handy → Uhr: Nachfrage zeigen */
	const val PATH_PROMPT = "/mega/lateness/prompt"

	/** Handy → Uhr: gespeichert / Nachfrage entfernen */
	const val PATH_DONE = "/mega/lateness/done"

	/** Uhr → Handy: Uhr kann die Nachfrage nicht zeigen ("Profil|Stunde") */
	const val PATH_NOT_SHOWN = "/mega/lateness/not-shown"

	/** Uhr → Handy: Antwort als Datenelement unter "PATH_ANSWER/Profil/Stunde" */
	const val PATH_ANSWER = "/mega/lateness/answer"

	const val KEY_USER = "userId"
	const val KEY_PERIOD = "periodId"
	const val KEY_ARRIVED = "arrived"
	const val KEY_AT = "at"

	/** Fähigkeit der Uhr-App: kann die Nachfrage selbst zeigen (ab Version 2.4.0) */
	const val CAPABILITY_WATCH = "mega_untis_watch_lateness"

	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

	fun answerPath(userId: Long, periodId: Long) = "$PATH_ANSWER/$userId/$periodId"

	fun encodePrompt(prompt: WearLatenessPrompt): ByteArray =
		json.encodeToString(WearLatenessPrompt.serializer(), prompt).toByteArray()

	fun decodePrompt(bytes: ByteArray): WearLatenessPrompt? =
		runCatching { json.decodeFromString(WearLatenessPrompt.serializer(), bytes.decodeToString()) }.getOrNull()

	fun encodeDone(done: WearLatenessDone): ByteArray =
		json.encodeToString(WearLatenessDone.serializer(), done).toByteArray()

	fun decodeDone(bytes: ByteArray): WearLatenessDone? =
		runCatching { json.decodeFromString(WearLatenessDone.serializer(), bytes.decodeToString()) }.getOrNull()

	fun notShownMessage(userId: Long, periodId: Long): ByteArray = "$userId|$periodId".toByteArray()

	fun parseNotShown(data: ByteArray): Pair<Long, Long>? = data.decodeToString().split('|').let { parts ->
		val userId = parts.getOrNull(0)?.toLongOrNull() ?: return null
		val periodId = parts.getOrNull(1)?.toLongOrNull() ?: return null
		userId to periodId
	}
}
