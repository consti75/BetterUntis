package com.sapuseven.untis.core.api.rest.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * Datenmodell der Antwort von GET /api/rest/view/v1/timetable/entries.
 * Erstellt anhand echter Antworten (Stand Dezember 2026). Alle Felder sind optional/mit Standardwert,
 * damit unbekannte oder fehlende Felder nicht zum Absturz führen.
 *
 * Beobachtete Werte:
 *  - GridEntry.type:   NORMAL_TEACHING_PERIOD, ADDITIONAL_PERIOD, EXAM, EVENT
 *  - GridEntry.status: REGULAR, CHANGED, ADDITIONAL, CANCELLED
 *  - Element.status:   REGULAR, ADDED, REMOVED
 *  - Element.type:     TEACHER, SUBJECT, ROOM, CLASS, INFO
 */

@Serializable
data class TimetableEntriesResponse(
	val format: Int? = null,
	val days: List<TimetableDay> = emptyList(),
	val errors: List<kotlinx.serialization.json.JsonElement> = emptyList(),
) {
	companion object {
		val json = Json {
			ignoreUnknownKeys = true
			isLenient = true
			coerceInputValues = true
			explicitNulls = false
		}

		fun parse(body: String): TimetableEntriesResponse = json.decodeFromString(serializer(), body)
	}
}

@Serializable
data class TimetableDay(
	val date: String,
	val status: String? = null,
	val gridEntries: List<GridEntry> = emptyList(),
	val dayEntries: List<GridEntry> = emptyList(),
	val backEntries: List<BackEntry> = emptyList(),
)

@Serializable
data class GridEntry(
	val ids: List<Long> = emptyList(),
	val duration: EntryDuration,
	val type: String? = null,
	val status: String? = null,
	val statusDetail: String? = null,
	val name: String? = null,
	val color: String? = null,
	val notesAll: String? = null,
	val icons: List<String> = emptyList(),
	val position1: List<PositionEntry>? = null,
	val position2: List<PositionEntry>? = null,
	val position3: List<PositionEntry>? = null,
	val position4: List<PositionEntry>? = null,
	val position5: List<PositionEntry>? = null,
	val position6: List<PositionEntry>? = null,
	val position7: List<PositionEntry>? = null,
	val texts: List<EntryText> = emptyList(),
	val lessonText: String? = null,
	val lessonInfo: String? = null,
	val substitutionText: String? = null,
) {
	/** Alle Positionen zusammen. Die Bedeutung ergibt sich aus Element.type, NICHT aus der Positionsnummer. */
	val allPositions: List<PositionEntry>
		get() = listOfNotNull(position1, position2, position3, position4, position5, position6, position7).flatten()
}

@Serializable
data class EntryDuration(
	/** z. B. "2026-12-07T08:00" (lokale Zeit) */
	val start: String,
	val end: String,
)

@Serializable
data class PositionEntry(
	val current: PositionElement? = null,
	val removed: PositionElement? = null,
)

@Serializable
data class PositionElement(
	val type: String? = null,
	val status: String? = null,
	val shortName: String? = null,
	val longName: String? = null,
	val displayName: String? = null,
)

@Serializable
data class EntryText(
	val type: String? = null,
	val text: String? = null,
)

@Serializable
data class BackEntry(
	val type: String? = null,
	val longName: String? = null,
	val shortName: String? = null,
	val duration: EntryDuration? = null,
)
