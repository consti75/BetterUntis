package com.sapuseven.untis.core.domain.wakeup

import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isHiddenBy
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

/**
 * MEGA Untis: Wecker vor der ersten Stunde.
 * Stellt einen echten Systemwecker X Minuten vor der ersten Stunde, die wirklich stattfindet.
 */
interface WakeUpAlarmController {
	/** Wecker für alle Profile neu berechnen und stellen (z. B. nach Änderung der Einstellungen) */
	fun refresh()

	/** Der aktuell gestellte Wecker eines Profils (null = keiner gestellt) */
	fun nextAlarm(userId: Long): kotlinx.coroutines.flow.Flow<WakeUpAlarmInfo?>

	/** Den Wecker sofort einmal klingeln lassen (zum Ausprobieren) */
	fun test(userId: Long)
}

data class WakeUpAlarmInfo(
	val userId: Long,
	/** Weckzeit in Millisekunden seit 1970 */
	val alarmMillis: Long,
	/** Beginn der ersten Stunde (Ortszeit) */
	val lessonStart: LocalDateTime,
	val subject: String? = null,
	/** true = geschlummert (klingelt gleich noch einmal) */
	val snoozed: Boolean = false,
)

object WakeUpAlarmCalculator {
	/** So weit voraus wird gesucht (z. B. über ein langes Wochenende hinweg) */
	const val DAYS_AHEAD = 7

	/**
	 * Erste tatsächlich stattfindende Stunde, deren Weckzeit noch in der Zukunft liegt.
	 * Ausgefallene und ausgeblendete Stunden zählen nicht; Tage ohne Unterricht
	 * (Ferien, Feiertage, freie Tage) werden dadurch übersprungen.
	 */
	fun next(
		periods: List<Period>,
		now: LocalDateTime,
		minutesBefore: Int,
		hiddenSubjects: Collection<String>,
		zone: TimeZone,
	): Pair<LocalDateTime, Period>? {
		val nowInstant = now.toInstant(zone)
		return periods
			.asSequence()
			.filterNot { it.isCancelled() }
			.filterNot { it.isHiddenBy(hiddenSubjects) }
			.filter { it.startDateTime.date >= now.date }
			.groupBy { it.startDateTime.date }
			.toSortedMap()
			.values
			.map { day -> day.minBy { it.startDateTime } }
			.firstNotNullOfOrNull { first ->
				val alarm = first.startDateTime.toInstant(zone) - minutesBefore.coerceAtLeast(0).minutes
				if (alarm > nowInstant) alarm.toLocalDateTime(zone) to first else null
			}
	}

	fun subjectName(period: Period): String? =
		period.subjects.filter { !it.replaced }.ifEmpty { period.subjects }.firstOrNull()
			?.let { it.longName.ifBlank { it.shortName } }
}
