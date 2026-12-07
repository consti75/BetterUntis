package com.sapuseven.untis.core.model.wear

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Alles, was die Uhr-App (Wear OS) anzeigt – vom Handy fertig aufbereitet (MEGA Untis).
 *
 * Das Handy lädt Stundenplan und Hausaufgaben, wendet die Design-Einstellungen (Farben,
 * ausgeschriebene Fächer, Ausfälle ausblenden) an und schickt das Ergebnis als JSON an die Uhr.
 * Die Uhr muss sich deshalb nicht selbst bei WebUntis anmelden.
 */
@Serializable
data class WearPayload(
	/** Zeitpunkt der Erstellung (Millisekunden seit 1970) */
	val generatedAt: Long,
	val profileName: String = "",
	val days: List<WearDay> = emptyList(),
	val homeworks: List<WearHomework> = emptyList(),
	val style: WearStyle = WearStyle(),
) {
	fun encode(): ByteArray = json.encodeToString(serializer(), this).toByteArray()

	companion object {
		const val PATH_PAYLOAD = "/mega/payload"
		const val KEY_PAYLOAD = "payload"
		const val PATH_REQUEST_SYNC = "/mega/request-sync"
		const val PATH_HOMEWORK_DONE = "/mega/homework-done"
		const val CAPABILITY_PHONE = "mega_untis_phone"

		private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

		fun decode(bytes: ByteArray): WearPayload? =
			runCatching { json.decodeFromString(serializer(), bytes.decodeToString()) }.getOrNull()

		/** Nachricht der Uhr: Hausaufgabe abgehakt / wieder geöffnet */
		fun homeworkMessage(id: Long, done: Boolean): ByteArray = "$id|${if (done) 1 else 0}".toByteArray()

		fun parseHomeworkMessage(data: ByteArray): Pair<Long, Boolean>? = data.decodeToString().split('|').let { parts ->
			val id = parts.getOrNull(0)?.toLongOrNull() ?: return null
			id to (parts.getOrNull(1) == "1")
		}
	}
}

@Serializable
data class WearDay(
	/** yyyy-MM-dd */
	val date: String,
	/** Name der Ferien / des Feiertags, falls frei */
	val holiday: String? = null,
	val lessons: List<WearLesson> = emptyList(),
)

@Serializable
data class WearLesson(
	/** HH:mm */
	val start: String,
	val end: String,
	/** Anzeigename (Kürzel oder ausgeschrieben – je nach Einstellung) */
	val title: String,
	val teachers: String = "",
	val rooms: String = "",
	/** Hintergrundfarbe (ARGB); null = Designfarbe */
	val color: Int? = null,
	val state: WearLessonState = WearLessonState.NORMAL,
	/** Vertretungstext o. Ä. */
	val info: String? = null,
	val hasHomework: Boolean = false,
	/** Ausfall durchstreichen */
	val strike: Boolean = false,
)

@Serializable
enum class WearLessonState { NORMAL, CANCELLED, IRREGULAR, EXAM, TEACHER_ABSENT, PREVIEW }

@Serializable
data class WearHomework(
	val id: Long,
	val subject: String,
	val text: String,
	/** yyyy-MM-dd */
	val due: String,
	val completed: Boolean = false,
)

@Serializable
data class WearStyle(
	val boldTitle: Boolean = true,
	val cornerRadius: Float = 12f,
)
