package com.sapuseven.untis.core.model.timetable

import kotlinx.datetime.LocalDate

/**
 * Zusatzinfos zu einer einzelnen Stunde (MEGA Untis): Lehrstoff, Notizen und Hausaufgaben –
 * so wie in der Stunden-Ansicht der WebUntis-Webseite bzw. der offiziellen App.
 */
data class LessonDetails(
	/** Lehrstoff / Stundenthema, z. B. "Der Ohm'sche Widerstand" */
	val topic: String? = null,
	/** Notiz der Lehrkraft für alle */
	val notes: String? = null,
	val homeworks: List<LessonHomework> = emptyList(),
)

data class LessonHomework(
	val id: Long,
	val text: String,
	val remark: String? = null,
	/** Tag, an dem die Hausaufgabe aufgegeben wurde */
	val assigned: LocalDate? = null,
	/** Abgabetag */
	val due: LocalDate? = null,
	val completed: Boolean = false,
)
