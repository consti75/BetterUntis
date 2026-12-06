package com.sapuseven.untis.core.domain.debug

import com.sapuseven.untis.core.model.user.User

/**
 * Ein einzelner Diagnose-Schritt (ein API-Aufruf) mit Rohantwort.
 */
data class DiagnosticStep(
	val title: String,
	val url: String? = null,
	val status: Int? = null,
	val body: String,
	val isError: Boolean = false,
)

/**
 * Führt Test-Aufrufe gegen die neue WebUntis-REST-API aus und liefert die Rohdaten zurück.
 * Dient nur der Fehlersuche (versteckter Debug-Bildschirm).
 */
interface ApiDiagnosticsRepository {
	/**
	 * @param start Startdatum YYYY-MM-DD
	 * @param end Enddatum YYYY-MM-DD
	 * @param resourceIdOverride manuell eingegebene studentId; `null` = automatisch
	 * @param format Format-ID; leer = Parameter weglassen
	 * @param onStep wird nach jedem Schritt aufgerufen (für Live-Anzeige)
	 */
	suspend fun run(
		user: User,
		start: String,
		end: String,
		resourceIdOverride: Long?,
		format: String,
		onStep: (DiagnosticStep) -> Unit,
	)
}
