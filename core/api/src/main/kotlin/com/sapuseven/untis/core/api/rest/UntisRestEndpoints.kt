package com.sapuseven.untis.core.api.rest

/**
 * Zentrale Stelle für alle Pfade und Parameter der (inoffiziellen) WebUntis-REST-API,
 * die auch die WebUntis-Webansicht (seit 2025) nutzt.
 *
 * Wenn Untis die API ändert, sollte es meistens reichen, hier etwas anzupassen.
 *
 * Alle Pfade sind relativ zur REST-Basis-URL `https://<server>/WebUntis/api/rest`.
 */
object UntisRestEndpoints {
	/** Allgemeine Daten: Mandant (tenant), aktuelles Schuljahr, Benutzer, Rechte. */
	val APP_DATA = listOf("view", "v1", "app", "data")

	/** Auswahl-Filter der Stundenplanansicht (enthält u. a. die eigene Ressource, z. B. die studentId). */
	val TIMETABLE_FILTER = listOf("view", "v1", "timetable", "filter")

	/** Stundenplan-Einträge (die eigentlichen Stunden inkl. Status). */
	val TIMETABLE_ENTRIES = listOf("view", "v1", "timetable", "entries")

	/** Stundenplan-Raster (Formate, Zeitraster). */
	val TIMETABLE_GRID = listOf("view", "v1", "timetable", "grid")

	object Params {
		const val START = "start"
		const val END = "end"
		const val FORMAT = "format"
		const val RESOURCE_TYPE = "resourceType"
		const val RESOURCES = "resources"
		const val TIMETABLE_TYPE = "timetableType"
		const val LAYOUT = "layout"
		const val PERIOD_TYPES = "periodTypes"
	}

	object Values {
		const val RESOURCE_TYPE_STUDENT = "STUDENT"
		const val TIMETABLE_TYPE_MY = "MY_TIMETABLE"
		const val LAYOUT_START_TIME = "START_TIME"
		const val DEFAULT_FORMAT = "1"
	}

	object Headers {
		const val TENANT_ID = "Tenant-Id"
		const val SCHOOL_YEAR_ID = "X-Webuntis-Api-School-Year-Id"
	}
}
