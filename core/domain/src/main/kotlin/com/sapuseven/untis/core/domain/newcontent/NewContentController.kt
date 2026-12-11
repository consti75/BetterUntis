package com.sapuseven.untis.core.domain.newcontent

/**
 * Meldungen bei neuen Nachrichten, Hausaufgaben und Prüfungen (MEGA Untis).
 * Schaut regelmäßig im Hintergrund nach und meldet nur, was seit dem letzten Mal neu ist.
 */
interface NewContentController {
	/** Hintergrund-Prüfung passend zu den Einstellungen planen (oder abbestellen) */
	fun refresh()

	/** Sofort nachsehen; liefert eine kurze Zusammenfassung zum Anzeigen */
	suspend fun checkNow(): String

	/** Beispiel-Meldung zeigen */
	fun sendTestNotification()
}
