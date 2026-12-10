package com.sapuseven.untis.core.domain.changes

/**
 * Steuert den "Echtzeit-Modus": eine Hintergrund-Überwachung, die den eigenen
 * Stundenplan (heute + 7 Tage) regelmäßig abfragt und bei Änderungen benachrichtigt.
 */
interface ChangeWatchController {
	/** Startet die Überwachung, falls sie in den Einstellungen eingeschaltet ist (sonst wird sie beendet). */
	fun refresh()

	/** Prüft sofort und liefert eine kurze, lesbare Zusammenfassung des Ergebnisses. */
	suspend fun checkNow(): String

	/** Schickt eine Beispiel-Benachrichtigung, um die Darstellung zu testen. */
	fun sendTestNotification()

	/** Ergebnis der letzten automatischen Prüfung, z. B. „Zuletzt geprüft um 07:42 · Keine Änderungen“ */
	fun lastStatus(): String? = null
}
