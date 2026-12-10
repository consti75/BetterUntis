package com.sapuseven.untis.core.domain.changes

/**
 * Wird benachrichtigt, wenn der Echtzeit-Modus eine Änderung im Stundenplan gefunden hat (MEGA Untis).
 * Z. B. Widgets und Wecker, die sich danach neu einrichten. Mehrere Empfänger über Hilt (@IntoSet).
 */
interface TimetableUpdateListener {
	suspend fun onTimetableChanged(userId: Long)
}
