package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.model.timetable.LessonDetails
import com.sapuseven.untis.core.model.timetable.LessonHomework
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Liest die Antwort von GET /api/rest/view/v2/calendar-entry/detail (MEGA Untis).
 *
 * Diesen Aufruf nutzt die WebUntis-Webseite, wenn man auf eine Stunde tippt. Er liefert
 * u. a. `teachingContent` (Lehrstoff), `notesAll` und `homeworks`. Bei Doppelstunden steckt der
 * Lehrstoff der einzelnen Stunden in `singleEntries`. Weil der Aufruf alle Einträge im
 * Zeitraum liefert, wird nach Stunden-ID, Zeit und Fach gefiltert.
 */
internal object CalendarEntryDetailParser {
	private val json = Json { ignoreUnknownKeys = true; isLenient = true }

	fun parse(
		body: String,
		periodId: Long,
		start: LocalDateTime,
		end: LocalDateTime,
		subjectShortNames: Set<String> = emptySet(),
	): LessonDetails {
		val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return LessonDetails()
		val entries = (root["calendarEntries"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
		if (entries.isEmpty()) return LessonDetails()

		val chosen = pick(entries, periodId, start, end, subjectShortNames)

		val topic = chosen.firstNotNullOfOrNull { entry ->
			// Doppelstunde: zuerst den Teil nehmen, der genau zu dieser Stunde passt
			val single = (entry["singleEntries"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
				.filter { it.overlaps(start, end) }
				.firstNotNullOfOrNull { it.teachingContent() }
			single ?: entry.teachingContent()
		}
		val notes = chosen.firstNotNullOfOrNull { it.text("notesAll")?.let(::cleanText) }

		val homeworks = chosen
			.flatMap { (it["homeworks"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>() }
			.mapNotNull { hw ->
				val text = hw.text("text")?.let(::cleanText) ?: return@mapNotNull null
				LessonHomework(
					id = hw.long("id") ?: text.hashCode().toLong(),
					text = text,
					remark = hw.text("remark")?.let(::cleanText),
					assigned = hw.dateTime("dateTime")?.date,
					due = hw.dateTime("dueDateTime")?.date,
					completed = (hw["completed"] as? JsonPrimitive)?.booleanOrNull == true,
				)
			}
			.distinctBy { it.id }

		return LessonDetails(topic = topic, notes = notes, homeworks = homeworks)
	}

	private fun pick(
		entries: List<JsonObject>,
		periodId: Long,
		start: LocalDateTime,
		end: LocalDateTime,
		subjects: Set<String>,
	): List<JsonObject> {
		entries.filter { it.long("id") == periodId }.takeIf { it.isNotEmpty() }?.let { return it }
		val inTime = entries.filter { it.overlaps(start, end) }.ifEmpty { entries }
		if (inTime.size <= 1 || subjects.isEmpty()) return inTime
		val bySubject = inTime.filter { entry -> entry.subjectNames().any { it in subjects } }
		return bySubject.ifEmpty { inTime }
	}

	private fun JsonObject.overlaps(start: LocalDateTime, end: LocalDateTime): Boolean {
		val s = dateTime("startDateTime") ?: return true
		val e = dateTime("endDateTime") ?: return true
		return s < end && e > start
	}

	private fun JsonObject.subjectNames(): Set<String> {
		val subject = this["subject"] as? JsonObject ?: return emptySet()
		return setOfNotNull(subject.text("shortName"), subject.text("displayName"), subject.text("longName"))
	}

	private fun JsonObject.teachingContent(): String? = when (val tc = this["teachingContent"]) {
		is JsonPrimitive -> tc.takeIf { it.isString }?.content
		is JsonObject -> tc.text("text") ?: tc.text("content")
		else -> null
	}?.let(::cleanText)

	private fun JsonObject.text(key: String): String? =
		(this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

	private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

	private fun JsonObject.dateTime(key: String): LocalDateTime? = text(key)?.let { raw ->
		val trimmed = raw.removeSuffix("Z").substringBefore('+').take(19)
		runCatching { LocalDateTime.parse(trimmed) }.getOrNull()
	}

	private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()

	/** Entfernt HTML (die Webseite speichert den Lehrstoff teils formatiert) */
	internal fun cleanText(raw: String): String? = raw
		.replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>"), "\n")
		.replace(Regex("<[^>]+>"), "")
		.replace("&nbsp;", " ")
		.replace("&amp;", "&")
		.replace("&lt;", "<")
		.replace("&gt;", ">")
		.replace("&quot;", "\"")
		.replace("&#39;", "'")
		.lines()
		.map { it.trim() }
		.joinToString("\n")
		.replace(Regex("\n{3,}"), "\n\n")
		.trim()
		.takeIf { it.isNotEmpty() }
}
