package com.sapuseven.untis.feature.notifications.lateness

import com.sapuseven.untis.core.model.wear.WearLatenessDone
import com.sapuseven.untis.core.model.wear.WearLatenessPrompt

/**
 * MEGA Untis: Verbindung zur Uhr-App für die Nachfrage „Ist die Lehrkraft schon da?“.
 * Umgesetzt in der Handy-App (Wear-OS-Datenschicht). Ohne Uhr passiert nichts.
 */
interface TeacherLatenessWatch {
	/** Nachfrage an die Uhr schicken; true = eine Uhr mit MEGA Untis hat sie bekommen */
	suspend fun sendPrompt(prompt: WearLatenessPrompt): Boolean

	/** „Gespeichert …“ zeigen oder die Nachfrage auf der Uhr entfernen; true = an eine Uhr geschickt */
	suspend fun sendDone(done: WearLatenessDone): Boolean
}
