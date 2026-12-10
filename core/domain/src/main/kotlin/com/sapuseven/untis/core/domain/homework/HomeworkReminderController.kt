package com.sapuseven.untis.core.domain.homework

/**
 * Erinnerungen an Hausaufgaben und Prüfungen (MEGA Untis).
 * Lädt die Hausaufgaben im Hintergrund und plant Benachrichtigungen,
 * z. B. "1 Tag vor dem Fälligkeitstag um 18:00".
 */
interface HomeworkReminderController {
	/** Hausaufgaben neu laden und Erinnerungen neu planen (nach Start, Neustart, Änderung der Einstellungen) */
	fun refresh()

	/** Beispiel-Benachrichtigung schicken */
	fun sendTestNotification()

	/** Beispiel-Benachrichtigung für eine Prüfung schicken */
	fun sendTestExamNotification()
}

/** Eine Erinnerung: so viele Tage vor dem Fälligkeitstag, um diese Uhrzeit (Minuten nach Mitternacht) */
data class ReminderTime(val daysBefore: Int, val minuteOfDay: Int) {
	companion object {
		/** Standard: 1 Tag vorher um 18:00 */
		val DEFAULT = listOf(ReminderTime(1, 18 * 60))

		/** Standard für Prüfungen: 3 Tage und 1 Tag vorher um 18:00 */
		val EXAM_DEFAULT = listOf(ReminderTime(3, 18 * 60), ReminderTime(1, 18 * 60))
	}
}
