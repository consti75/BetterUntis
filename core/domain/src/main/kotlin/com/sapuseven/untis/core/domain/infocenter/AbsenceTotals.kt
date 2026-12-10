package com.sapuseven.untis.core.domain.infocenter

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Summe der Fehlzeiten mit einem Grund (MEGA Untis) */
data class AbsenceReasonTotal(
	/** Grund, leer = ohne Angabe */
	val reason: String,
	val minutes: Long,
	/** Anzahl versäumter Stunden laut Stundenplan, falls für alle Einträge bekannt */
	val lessons: Int?,
	val count: Int,
	/** Ausgeschriebener Name des Grundes (z. B. „Entschuldigt/Abwesenheit zählt“ statt „EAZ“); sonst = [reason] */
	val name: String = reason,
)

/**
 * Fehlzeiten nach Grund zusammengezählt, größte Summe zuerst.
 * Gezählt wird die laut Stundenplan versäumte Zeit, sonst die Zeit laut Eintrag.
 * Idee nach UntisPlus (Commit 97be3a9d).
 */
fun absenceTotalsByReason(entries: List<AbsenceEntry>, zone: TimeZone = TimeZone.currentSystemDefault()): List<AbsenceReasonTotal> =
	entries
		.groupBy { it.absence.absenceReason.trim().replaceFirstChar(Char::uppercaseChar) }
		.map { (reason, list) ->
			AbsenceReasonTotal(
				reason = reason,
				minutes = list.sumOf { it.missedMinutes(zone) },
				lessons = if (list.all { it.lessons != null }) list.sumOf { it.lessons ?: 0 } else null,
				count = list.size,
				name = list.firstNotNullOfOrNull { it.absence.absenceReasonLong?.trim()?.takeIf(String::isNotBlank) } ?: reason,
			)
		}
		.sortedWith(compareByDescending<AbsenceReasonTotal> { it.minutes }.thenBy { it.reason })

/** Versäumte Minuten: laut Stundenplan, sonst laut Eintrag */
fun AbsenceEntry.missedMinutes(zone: TimeZone = TimeZone.currentSystemDefault()): Long = minutes ?: run {
	(absence.endDateTime.toInstant(zone) - absence.startDateTime.toInstant(zone)).inWholeMinutes.coerceAtLeast(0)
}
