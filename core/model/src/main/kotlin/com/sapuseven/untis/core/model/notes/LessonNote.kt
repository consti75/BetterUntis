package com.sapuseven.untis.core.model.notes

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

/** Wann an eine Notiz erinnert wird (MEGA Untis) */
@Serializable
enum class NoteReminder {
	NONE,

	/** Am Abend vorher um 18 Uhr */
	EVENING_BEFORE,

	/** Am selben Tag um 7 Uhr */
	MORNING,

	/** 10 Minuten vor der Stunde */
	BEFORE_LESSON,
}

/**
 * Eigene Notiz zu einer bestimmten Stunde, z. B. „Taschenrechner mitbringen“ (MEGA Untis).
 * Wird nur auf dem Handy gespeichert.
 *
 * @property key eindeutig pro Stunde: Beginn + Fach (siehe LessonNotes.keyFor)
 */
@Serializable
data class LessonNote(
	val key: String,
	val start: LocalDateTime,
	val end: LocalDateTime,
	val subject: String,
	val subjectLong: String = "",
	val text: String,
	val reminder: NoteReminder = NoteReminder.NONE,
) {
	val subjectName get() = subjectLong.ifBlank { subject }
}

