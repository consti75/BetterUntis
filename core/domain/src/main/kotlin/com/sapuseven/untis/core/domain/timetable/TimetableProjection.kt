package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Vorschau für Wochen, die Untis noch nicht freigibt.
 *
 * Leere Tage in der Zukunft werden mit dem regulären Plan aus früheren Wochen gefüllt
 * (ohne Vertretungen, Ausfälle oder Prüfungen). Sobald Untis die Woche freigibt,
 * werden die echten Daten angezeigt und die Vorschau verschwindet von selbst.
 */
object TimetableProjection {
	/**
	 * @param existing die echten Stunden der Zielwoche
	 * @param sources frühere Wochen; Schlüssel = Abstand in Wochen (1 = Vorwoche), Wert = deren Stunden.
	 *   Bevorzugt werden gerade Abstände (2, 4 …), damit A/B-Wochen richtig übernommen werden.
	 */
	fun project(
		targetStart: LocalDate,
		targetEnd: LocalDate,
		existing: List<Period>,
		sources: Map<Int, List<Period>>,
		holidays: List<SchoolHoliday>,
		today: LocalDate,
	): List<Period> {
		val days = daysToFill(targetStart, targetEnd, existing, holidays, today)
		if (days.isEmpty()) return emptyList()
		val order = sources.keys.sortedWith(compareBy({ it % 2 != 0 }, { it }))
		return days.flatMap { projectDay(it, order, sources, holidays) }
	}

	/** Zukünftige Tage ohne Stunden nach dem letzten Tag mit echten Daten (keine Ferien/Feiertage) */
	fun daysToFill(
		targetStart: LocalDate,
		targetEnd: LocalDate,
		existing: List<Period>,
		holidays: List<SchoolHoliday>,
		today: LocalDate,
	): List<LocalDate> {
		val lastDataDate = existing.maxOfOrNull { it.startDateTime.date }
		val result = mutableListOf<LocalDate>()
		var date = targetStart
		while (date <= targetEnd) {
			if (date > today && (lastDataDate == null || date > lastDataDate) && holidays.none { date in it })
				result += date
			date = date.plus(DatePeriod(days = 1))
		}
		return result
	}

	private fun projectDay(
		date: LocalDate,
		order: List<Int>,
		sources: Map<Int, List<Period>>,
		holidays: List<SchoolHoliday>,
	): List<Period> {
		// Stunden desselben Wochentags in den früheren Wochen (ohne Ferientage)
		val candidates = order.mapNotNull { weeks ->
			val sourceDate = date.minus(DatePeriod(days = 7 * weeks))
			if (holidays.any { sourceDate in it }) return@mapNotNull null
			sources[weeks].orEmpty().filter { it.startDateTime.date == sourceDate }.takeIf { it.isNotEmpty() }
		}
		// Vorlage: bevorzugt ein Tag ganz ohne Änderungen (sonst der erste vorhandene)
		val primary = candidates.firstOrNull { day -> day.none { it.isChanged() } }
			?: candidates.firstOrNull()
			?: return emptyList()

		val result = mutableListOf<Period>()
		primary.sortedBy { it.startDateTime }.forEach { period ->
			// Für jede Stunde möglichst eine unveränderte Version aus einer anderen Woche nehmen.
			// Verglichen wird über Zeitüberschneidung, weil geänderte Doppelstunden oft in
			// zwei Einzelstunden aufgeteilt sind.
			val regular = candidates.asSequence().flatten().firstOrNull { other ->
				!other.isChanged() &&
					other.originalSubjectName() == period.originalSubjectName() &&
					other.overlapsTimeOfDay(period)
			}
			val projected = when {
				regular != null -> regular.toProjection(date)
				// Zusatzstunden ohne reguläres Gegenstück gehören nicht zum normalen Plan
				period.isAdditionalOnly() -> null
				else -> period.toProjection(date)
			} ?: return@forEach

			// Keine doppelten Stunden: gleiche Fach-Stunde, die sich zeitlich überschneidet, nur einmal
			if (result.none { it.originalSubjectName() == projected.originalSubjectName() && it.overlapsTimeOfDay(projected) })
				result += projected
		}
		return result
	}

	private fun Period.isChanged() = states.any { it in CHANGE_STATES }

	private fun Period.overlapsTimeOfDay(other: Period) =
		startDateTime.time < other.endDateTime.time && other.startDateTime.time < endDateTime.time

	private val CHANGE_STATES = setOf(
		PeriodState.IRREGULAR, PeriodState.CANCELLED, PeriodState.EXAM, PeriodState.TEACHER_ABSENT, PeriodState.PROJECTED
	)

	private fun Period.originalSubjectName(): String? =
		(subjects.firstOrNull { it.replaced } ?: subjects.firstOrNull())?.shortName

	/** Zusatzstunde = geändert, aber kein Element wurde ersetzt (es gab vorher nichts) */
	private fun Period.isAdditionalOnly(): Boolean =
		isIrregular() && !isCancelled() && elements.none { it.replaced } && !isTeacherAbsent()

	/** Ursprünglichen Zustand wiederherstellen: ersetzte Elemente zurück, Status entfernen */
	private fun Period.toProjection(date: LocalDate): Period {
		val restored = elements.groupBy { it.type }.flatMap { (_, ofType) ->
			val original = ofType.filter { it.replaced }
			(original.ifEmpty { ofType }).map { it.copy(replaced = false) }
		}
		return copy(
			id = projectedId(id, date),
			startDateTime = LocalDateTime(date, startDateTime.time),
			endDateTime = LocalDateTime(date, endDateTime.time),
			elements = restored,
			states = listOf(PeriodState.PROJECTED),
			infoTexts = emptyList(),
			homeworks = emptyList(),
			attachments = emptyList(),
			exam = null,
			onlinePeriod = null,
			onlinePeriodLink = null,
		)
	}

	/** Stabile, negative ID (echte IDs sind positiv) */
	private fun projectedId(sourceId: Long, date: LocalDate): Long =
		-((sourceId * 31 + date.toEpochDays()).let { if (it < 0) -it else it } % 4_000_000_000_000L + 1)
}
