package com.sapuseven.untis.core.domain.notes

import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.notes.NoteReminder
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LessonNotesTest {
	private fun note(reminder: NoteReminder, hour: Int = 9) =
		LessonNote("k", LocalDateTime(2026, 12, 14, hour, 0), LocalDateTime(2026, 12, 14, hour, 45), "M", text = "Taschenrechner", reminder = reminder)

	@Test
	fun reminderTimes() {
		assertNull(LessonNotes.reminderTime(note(NoteReminder.NONE)))
		assertEquals(LocalDateTime(2026, 12, 13, 18, 0), LessonNotes.reminderTime(note(NoteReminder.EVENING_BEFORE)))
		assertEquals(LocalDateTime(2026, 12, 14, 7, 0), LessonNotes.reminderTime(note(NoteReminder.MORNING)))
		assertEquals(LocalDateTime(2026, 12, 14, 8, 50), LessonNotes.reminderTime(note(NoteReminder.BEFORE_LESSON)))
		// Stunde vor 7 Uhr: Morgen-Erinnerung wird 10 Minuten vorher
		assertEquals(LocalDateTime(2026, 12, 14, 6, 50), LessonNotes.reminderTime(note(NoteReminder.MORNING, hour = 7).copy(start = LocalDateTime(2026, 12, 14, 7, 0))))
	}
}
