package com.sapuseven.untis.feature.timetable.details

import com.sapuseven.untis.core.model.timetable.LessonDetails
import com.sapuseven.untis.core.model.timetable.Period
import java.util.concurrent.ConcurrentHashMap

/**
 * MEGA Untis: Daten, die beim Öffnen der Stunden-Details schon bereitliegen.
 *
 * Der Stundenplan kennt die angetippte Stunde bereits – so muss die Detailansicht sie nicht
 * erst nachladen und baut sich nicht mitten im Hereingleiten um (das ruckelte).
 * Lehrstoff/Hausaufgaben bleiben für diese Sitzung zwischengespeichert und werden beim
 * erneuten Öffnen sofort angezeigt (und im Hintergrund aktualisiert).
 */
internal object PeriodDetailsSeed {
	private const val MAX_DETAILS = 300

	private val periods = ConcurrentHashMap<Long, Period>()
	private val details = ConcurrentHashMap<Long, LessonDetails>()

	fun putPeriods(list: List<Period>) {
		periods.clear()
		list.forEach { periods[it.id] = it }
	}

	fun period(id: Long): Period? = periods[id]

	fun details(id: Long): LessonDetails? = details[id]

	fun putDetails(id: Long, value: LessonDetails) {
		if (details.size > MAX_DETAILS) details.clear()
		details[id] = value
	}
}
