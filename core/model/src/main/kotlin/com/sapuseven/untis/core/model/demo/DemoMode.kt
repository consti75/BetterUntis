package com.sapuseven.untis.core.model.demo

import com.sapuseven.untis.core.model.timetable.School
import com.sapuseven.untis.core.model.timetable.SchoolApi

/**
 * Demo-Modus (MEGA Untis): eine erfundene Schule, die komplett in der App beantwortet wird.
 *
 * Alle Anfragen an [HOST] gehen nie ins Internet, sondern werden vom eingebauten Demo-Server
 * (core/data, `demo/DemoServer`) mit erfundenen Daten beantwortet. So kann man die App ohne
 * WebUntis-Zugang ausprobieren und Screenshots ohne echte Daten machen.
 */
object DemoMode {
	/** Die Endung `.invalid` ist reserviert und kann im echten Internet nie existieren. */
	const val HOST = "demo.megauntis.invalid"
	const val SCHOOL_NAME = "mega-demo"
	const val SCHOOL_DISPLAY_NAME = "MEGA-Gymnasium Musterstadt (Demo)"
	const val USERNAME = "demo"
	const val PASSWORD = "demo"

	private const val BASE = "https://$HOST/WebUntis"

	/** Wird im Login als „API-URL“ übergeben, um die Demo-Schule auszuwählen. */
	const val API_URL = "$BASE/jsonrpc_intern.do"

	/** Gleiche Aufteilung wie bei echten Schulen, damit sie nach dem Speichern identisch wieder geladen wird. */
	val school = School(
		name = SCHOOL_NAME,
		displayName = SCHOOL_DISPLAY_NAME,
		address = "Musterstraße 1, Musterstadt",
		api = SchoolApi(
			base = BASE,
			jsonRpc = "$BASE/jsonrpc_intern.do",
			rest = "$BASE/api/rest",
			restAuth = "$BASE/api/mobile/v2",
		)
	)

	fun isDemoHost(host: String?): Boolean = host.equals(HOST, ignoreCase = true)

	fun isDemoUrl(url: String?): Boolean = url?.contains("://$HOST", ignoreCase = true) == true
}
