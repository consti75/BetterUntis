package com.sapuseven.untis.core.domain.notes

import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.notes.NoteReminder
import kotlin.time.Duration.Companion.minutes

interface LessonNoteRepository {
	fun observe(userId: Long): Flow<List<LessonNote>>

	suspend fun get(userId: Long): List<LessonNote>

	suspend fun save(userId: Long, note: LessonNote)

	suspend fun delete(userId: Long, key: String)

	/** Für die Sicherung: alle Notizen als JSON (null = keine) */
	suspend fun exportJson(userId: Long): String?

	suspend fun importJson(userId: Long, json: String, replace: Boolean)
}

/** Plant die Erinnerungen an Notizen neu (nach Änderung, Neustart, Update) */
interface LessonNoteReminderController {
	fun refresh()
}

object LessonNotes {
	/** Abend-Erinnerung um diese Uhrzeit */
	val EVENING_TIME = LocalTime(18, 0)

	/** Morgen-Erinnerung um diese Uhrzeit */
	val MORNING_TIME = LocalTime(7, 0)

	/** So viele Minuten vor der Stunde */
	const val BEFORE_MINUTES = 10

	/** Schlüssel einer Stunde: Beginn + Fach-Kürzel (bleibt gleich, auch wenn Untis die Stunden-ID ändert) */
	fun keyFor(period: Period): String {
		val subject = subjectOf(period)
		return "${period.startDateTime}|$subject"
	}

	fun subjectOf(period: Period): String =
		(period.elements.filter { it.type == ElementType.SUBJECT && !it.replaced }
			.ifEmpty { period.elements.filter { it.type == ElementType.SUBJECT } })
			.joinToString(",") { it.shortName }

	fun subjectLongOf(period: Period): String =
		(period.elements.filter { it.type == ElementType.SUBJECT && !it.replaced }
			.ifEmpty { period.elements.filter { it.type == ElementType.SUBJECT } })
			.joinToString(", ") { it.longName.ifBlank { it.shortName } }

	/** Zeitpunkt der Erinnerung (Ortszeit) oder null */
	fun reminderTime(note: LessonNote): LocalDateTime? = when (note.reminder) {
		NoteReminder.NONE -> null
		NoteReminder.EVENING_BEFORE -> LocalDateTime(note.start.date.minus(1, DateTimeUnit.DAY), EVENING_TIME)
		NoteReminder.MORNING -> LocalDateTime(note.start.date, MORNING_TIME).let { if (it < note.start) it else null }
			?: shift(note.start, -BEFORE_MINUTES)
		NoteReminder.BEFORE_LESSON -> shift(note.start, -BEFORE_MINUTES)
	}

	private fun shift(time: LocalDateTime, minutes: Int): LocalDateTime {
		val zone = TimeZone.currentSystemDefault()
		return (time.toInstant(zone) + minutes.minutes).toLocalDateTime(zone)
	}
}
