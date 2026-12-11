package com.sapuseven.untis.core.domain.infocenter

import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import javax.inject.Inject

/**
 * Eine Fehlzeit mit der tatsächlich versäumten Unterrichtszeit (MEGA Untis).
 *
 * Lehrkräfte tragen Fehlzeiten oft bis zum Ende des Schultags im System ein (z. B. 19:45),
 * obwohl der Unterricht viel früher endet. Deshalb wird mit dem Stundenplan des Tages
 * abgeglichen: gezählt wird nur Unterricht, der wirklich stattgefunden hat (ohne Ausfall).
 *
 * @property lessonStart Beginn der ersten versäumten Stunde (null = Stundenplan unbekannt)
 * @property lessonEnd Ende der letzten versäumten Stunde
 * @property lessons Anzahl versäumter Schulstunden (null = Stundenplan unbekannt)
 */
data class AbsenceEntry(
	val absence: Absence,
	val lessonStart: LocalDateTime? = null,
	val lessonEnd: LocalDateTime? = null,
	val lessons: Int? = null,
	val minutes: Long? = null,
)

/**
 * Alle Fehlzeiten des aktuellen Schuljahres – entschuldigte und nicht entschuldigte,
 * neueste zuerst, abgeglichen mit dem Stundenplan (MEGA Untis).
 */
class GetSchoolYearAbsencesUseCase @Inject constructor(
	private val infoCenterRepository: InfoCenterRepository,
	private val timetableRepository: TimetableRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase,
	private val clock: Clock = Clock.System,
	private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
	operator fun invoke(user: User): Flow<Result<List<AbsenceEntry>>> = flow {
		val today = clock.todayIn(zone)
		val schoolYear = runCatching { getCurrentSchoolYear(user) }.getOrNull()
		val start = schoolYear?.startDate ?: today.minus(1, DateTimeUnit.YEAR)
		val end = schoolYear?.endDate ?: today

		infoCenterRepository
			.getAbsences(user, InfoCenterRepository.AbsencesParams(start, end, includeExcused = true, includeUnExcused = true))
			.collect { list ->
				val sorted = list.sortedByDescending { it.startDateTime }
				// Abgleich mit dem Stundenplan (meist aus dem Speicher, also schnell). Nur wenn das länger
				// dauert, vorher die Rohdaten zeigen – sonst springt die Seite kurz von „roh“ auf „genau“.
				coroutineScope {
					val precise = async { withLessons(user, sorted) }
					val quick = withTimeoutOrNull(QUICK_MS) { precise.await() }
					if (quick == null) emit(Result.success(sorted.map { AbsenceEntry(it) }))
					emit(Result.success(quick ?: precise.await()))
				}
			}
	}.catch { emit(Result.failure(it)) }

	private suspend fun withLessons(user: User, absences: List<Absence>): List<AbsenceEntry> {
		val element = user.element ?: return absences.map { AbsenceEntry(it) }
		val dates = absences.flatMap { datesOf(it) }.distinct()
		val periodsByDate: Map<LocalDate, List<Period>?> = coroutineScope {
			dates.map { date ->
				async { date to loadDay(user, element.id, element.type, date) }
			}.awaitAll().toMap()
		}
		return absences.map { absence ->
			val days = datesOf(absence).map { periodsByDate[it] }
			if (days.any { it == null }) return@map AbsenceEntry(absence) // Stundenplan fehlt → Originalzeiten
			lessonsFor(absence, days.filterNotNull().flatten(), user)
		}
	}

	private suspend fun loadDay(user: User, id: Long, type: ElementType, date: LocalDate): List<Period>? =
		runCatching {
			withTimeoutOrNull(15_000) {
				timetableRepository.getTimetable(
					user,
					TimetableRepository.TimetableParams(id, type, date, date),
					FromCache.IF_HAVE
				).firstOrNull()?.periods
			}
		}.getOrNull()

	private fun datesOf(absence: Absence): List<LocalDate> {
		val first = absence.startDateTime.date
		val last = absence.endDateTime.date
		if (last < first) return listOf(first)
		return generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= last }.take(31).toList()
	}

	companion object {
		/** So lange darf der Abgleich dauern, bevor erst die Rohdaten gezeigt werden */
		const val QUICK_MS = 1_500L

		/** Gleicht eine Fehlzeit mit den Stunden ab (nur Unterricht, der stattgefunden hat) */
		fun lessonsFor(absence: Absence, periods: List<Period>, user: User? = null): AbsenceEntry {
			val from = absence.startDateTime
			val to = absence.endDateTime
			val overlaps = periods
				.filter { !it.isCancelled() && it.startDateTime < to && it.endDateTime > from }
				.map { maxOf(it.startDateTime, from) to minOf(it.endDateTime, to) }
				.sortedBy { it.first }
			if (overlaps.isEmpty()) return AbsenceEntry(absence, lessons = 0, minutes = 0)

			// Überschneidungen (z. B. geteilte Stunden) nicht doppelt zählen
			val merged = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()
			overlaps.forEach { range ->
				val last = merged.lastOrNull()
				if (last != null && range.first <= last.second) merged[merged.lastIndex] = last.first to maxOf(last.second, range.second)
				else merged += range
			}
			val minutes = merged.sumOf { (a, b) -> minutesBetween(a, b) }
			val lessons = countUnits(merged, user) ?: ((minutes + 22) / 45).toInt()
			return AbsenceEntry(absence, merged.first().first, merged.last().second, lessons, minutes)
		}

		/** Zählt die Schulstunden laut Stundenraster, die (teilweise) versäumt wurden */
		private fun countUnits(ranges: List<Pair<LocalDateTime, LocalDateTime>>, user: User?): Int? {
			val grid = user?.timeGrid?.days?.takeIf { it.isNotEmpty() } ?: return null
			var count = 0
			ranges.groupBy { it.first.date }.forEach { (date, dayRanges) ->
				val units = grid.firstOrNull { it.dayOfWeek == date.dayOfWeek }?.units ?: return null
				count += units.count { unit ->
					// Zählt nur, wenn mindestens die halbe Stunde versäumt wurde (5 Min. Verspätung ≠ ganze Stunde)
					val unitMinutes = (unit.endTime.toSecondOfDay() - unit.startTime.toSecondOfDay()) / 60
					val missed = dayRanges.sumOf { (a, b) ->
						val s = maxOf(unit.startTime.toSecondOfDay(), a.time.toSecondOfDay())
						val e = minOf(unit.endTime.toSecondOfDay(), b.time.toSecondOfDay())
						((e - s) / 60).coerceAtLeast(0)
					}
					unitMinutes > 0 && missed * 2 >= unitMinutes
				}
			}
			return count
		}

		private fun minutesBetween(a: LocalDateTime, b: LocalDateTime): Long =
			(b.toInstant(TimeZone.UTC) - a.toInstant(TimeZone.UTC)).inWholeMinutes
	}
}
