package com.sapuseven.untis.core.domain.statistics

import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isHiddenBy
import com.sapuseven.untis.core.domain.timetable.isProjected
import com.sapuseven.untis.core.domain.timetable.isTeacherAbsent
import com.sapuseven.untis.core.model.masterdata.SchoolYear
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlin.math.roundToInt

/** Zeitraum der Statistik (MEGA Untis) */
enum class StatisticsRange { MONTH, HALF_YEAR, SCHOOL_YEAR }

/**
 * Wie oft eine Lehrkraft ihre eigenen Stunden nicht gehalten hat.
 *
 * @property lessons alle eigenen Stunden dieser Lehrkraft im Zeitraum (in Schulstunden)
 * @property cancelled davon ausgefallen
 * @property substituted davon von jemand anderem vertreten
 * @property absent davon „Lehrkraft fehlt“ ohne eingetragene Vertretung
 * @property covered Vertretungen, die diese Lehrkraft für andere gehalten hat
 * @property days Schultage, an denen diese Lehrkraft eigene Stunden bei uns hatte
 * @property missedDays davon Tage, an denen mindestens eine ihrer Stunden nicht wie geplant war
 */
data class TeacherStatistic(
	val id: Long,
	val shortName: String,
	val longName: String,
	val lessons: Int,
	val cancelled: Int,
	val substituted: Int,
	val absent: Int,
	val covered: Int,
	val days: Int = 0,
	val missedDays: Int = 0,
) {
	val missed get() = cancelled + substituted + absent
	val missedPercent get() = if (lessons == 0) 0 else (missed * 100.0 / lessons).roundToInt()
	val displayName get() = longName.ifBlank { shortName }
}

/** Ausfälle pro Fach */
data class SubjectStatistic(
	val shortName: String,
	val longName: String,
	val lessons: Int,
	val cancelled: Int,
	val substituted: Int,
) {
	val missed get() = cancelled + substituted
	val displayName get() = longName.ifBlank { shortName }
}

/** Ergebnis der Statistik */
data class TimetableStatisticsResult(
	val from: LocalDate,
	val to: LocalDate,
	val lessons: Int,
	val cancelled: Int,
	val substituted: Int,
	val absent: Int,
	val roomChanges: Int,
	val teachers: List<TeacherStatistic>,
	val subjects: List<SubjectStatistic>,
	/** Schulwochen im Zeitraum (Wochen mit mindestens einer Stunde) */
	val weeks: Int = 0,
) {
	val held get() = lessons - cancelled
	val missed get() = cancelled + substituted + absent

	/** Durchschnittlicher Anteil verpasster Stunden über alle Lehrkräfte */
	val averageMissedShare: Double
		get() {
			val own = teachers.filter { it.lessons > 0 }
			val total = own.sumOf { it.lessons }
			return if (total == 0) 0.0 else own.sumOf { it.missed }.toDouble() / total
		}

	/** Stunden pro Woche, die wir diese Lehrkraft im Schnitt haben */
	fun lessonsPerWeek(t: TeacherStatistic): Double = if (weeks == 0) 0.0 else t.lessons.toDouble() / weeks

	/**
	 * Fairer Anteil für die Rangliste: Wer nur wenige Stunden bei uns hat, wird zum Durchschnitt
	 * gezogen (so, als hätte die Lehrkraft zusätzlich [FAIR_PRIOR_LESSONS] ganz normale Stunden).
	 * Eine einzige Fehlwoche bei 2 Wochenstunden zählt damit nicht mehr wie ein Dauerausfall.
	 */
	fun fairShare(t: TeacherStatistic): Double =
		(t.missed + FAIR_PRIOR_LESSONS * averageMissedShare) / (t.lessons + FAIR_PRIOR_LESSONS)

	/** Lehrkräfte in der gewählten Reihenfolge (nur mit eigenen Stunden) */
	fun teachersSorted(order: TeacherOrder): List<TeacherStatistic> {
		val own = teachers.filter { it.lessons > 0 }
		val byName = compareBy<TeacherStatistic> { it.displayName.lowercase() }
		return when (order) {
			TeacherOrder.FAIR -> own.sortedWith(compareByDescending<TeacherStatistic> { fairShare(it) }.thenByDescending { it.missed }.then(byName))
			TeacherOrder.SHARE -> own.sortedWith(compareByDescending<TeacherStatistic> { it.missed.toDouble() / it.lessons }.thenByDescending { it.lessons }.then(byName))
			TeacherOrder.COUNT -> own.sortedWith(compareByDescending<TeacherStatistic> { it.missed }.thenByDescending { it.missedPercent }.then(byName))
		}
	}

	/**
	 * `true`, wenn alle drei Sortierungen bei den Lehrkräften mit Ausfällen dieselbe Reihenfolge
	 * ergeben – dann sieht es so aus, als würde die Auswahl nichts tun (MEGA Untis)
	 */
	val ordersAgree: Boolean
		get() {
			fun ids(order: TeacherOrder) = teachersSorted(order).filter { it.missed > 0 }.map { it.id }
			val fair = ids(TeacherOrder.FAIR)
			return fair.size > 1 && fair == ids(TeacherOrder.SHARE) && fair == ids(TeacherOrder.COUNT)
		}

	companion object {
		/** Stärke des Ausgleichs beim fairen Vergleich (in Schulstunden) */
		const val FAIR_PRIOR_LESSONS = 10.0

		/** Unter so vielen Stunden ist der Prozentwert wenig aussagekräftig */
		const val FEW_LESSONS = 10
	}
}

/** Reihenfolge der Lehrkräfte in der Statistik */
enum class TeacherOrder { FAIR, SHARE, COUNT }

/**
 * Statistik über den eigenen Stundenplan (MEGA Untis): Welche Lehrkraft war wie oft nicht da,
 * welches Fach ist wie oft ausgefallen. Rechnet nur auf dem Handy mit bereits geladenen Stunden.
 */
object TimetableStatistics {
	/** Standard-Länge einer Schulstunde; Doppelstunden in einem Block zählen doppelt */
	private const val LESSON_MINUTES = 45.0

	/** Anfang des Zeitraums. Das zweite Halbjahr beginnt am 1. Februar. */
	fun rangeStart(range: StatisticsRange, today: LocalDate, schoolYear: SchoolYear?): LocalDate {
		val yearStart = schoolYear?.startDate ?: run {
			// Ohne Schuljahr: 1. August davor
			val year = if (today.monthNumber >= 8) today.year else today.year - 1
			LocalDate(year, 8, 1)
		}
		return when (range) {
			StatisticsRange.MONTH -> maxOf(today.minus(1, DateTimeUnit.MONTH), yearStart)
			StatisticsRange.SCHOOL_YEAR -> yearStart
			StatisticsRange.HALF_YEAR -> {
				val february = LocalDate(if (today.monthNumber >= 8) today.year + 1 else today.year, 2, 1)
				if (today >= february && february > yearStart) february else yearStart
			}
		}
	}

	/** Wie viele Schulstunden eine Stunde lang ist (mindestens 1) */
	fun units(period: Period): Int {
		val zone = TimeZone.UTC
		val minutes = (period.endDateTime.toInstant(zone) - period.startDateTime.toInstant(zone)).inWholeMinutes
		return (minutes / LESSON_MINUTES).roundToInt().coerceAtLeast(1)
	}

	fun compute(
		periods: List<Period>,
		from: LocalDate,
		until: LocalDateTime,
		hiddenSubjects: Collection<String> = emptySet(),
	): TimetableStatisticsResult {
		val relevant = periods
			.asSequence()
			.filter { it.startDateTime.date >= from && it.endDateTime <= until }
			.filterNot { it.isProjected() || it.isHiddenBy(hiddenSubjects) }
			.filter { p -> p.elements.any { it.type == ElementType.SUBJECT || it.type == ElementType.TEACHER } }
			.distinctBy { it.id }
			.toList()

		val teachers = HashMap<Long, TeacherStatistic>()
		val subjects = HashMap<String, SubjectStatistic>()
		var lessons = 0
		var cancelled = 0
		var substituted = 0
		var absent = 0
		var roomChanges = 0
		val teacherDays = HashMap<Long, MutableSet<LocalDate>>()
		val teacherMissedDays = HashMap<Long, MutableSet<LocalDate>>()
		val schoolWeeks = HashSet<LocalDate>()

		relevant.forEach { period ->
			val n = units(period)
			val isCancelled = period.isCancelled()
			val periodTeachers = period.elements.filter { it.type == ElementType.TEACHER }
			val replacedTeachers = periodTeachers.filter { it.replaced }
			val currentTeachers = periodTeachers.filterNot { it.replaced }
			val isSubstitution = !isCancelled && replacedTeachers.isNotEmpty() && currentTeachers.isNotEmpty()
			val isAbsent = !isCancelled && !isSubstitution && (period.isTeacherAbsent() ||
				(replacedTeachers.isNotEmpty() && currentTeachers.isEmpty()))

			lessons += n
			val day = period.startDateTime.date
			schoolWeeks += day.minus(day.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
			if (isCancelled) cancelled += n
			if (isSubstitution) substituted += n
			if (isAbsent) absent += n
			if (!isCancelled && period.elements.any { it.type == ElementType.ROOM && it.replaced }) roomChanges += n

			// Eigene Lehrkräfte der Stunde: bei Vertretung die ersetzten, sonst alle eingetragenen
			val owners = if (replacedTeachers.isNotEmpty()) replacedTeachers else currentTeachers
			owners.distinctBy { it.id }.forEach { t ->
				val old = teachers[t.id] ?: TeacherStatistic(t.id, t.shortName, t.longName, 0, 0, 0, 0, 0)
				teachers[t.id] = old.copy(
					shortName = old.shortName.ifBlank { t.shortName },
					longName = old.longName.ifBlank { t.longName },
					lessons = old.lessons + n,
					cancelled = old.cancelled + if (isCancelled) n else 0,
					substituted = old.substituted + if (isSubstitution) n else 0,
					absent = old.absent + if (isAbsent) n else 0,
				)
				teacherDays.getOrPut(t.id) { HashSet() } += day
				if (isCancelled || isSubstitution || isAbsent) teacherMissedDays.getOrPut(t.id) { HashSet() } += day
			}
			if (isSubstitution) currentTeachers.distinctBy { it.id }.forEach { t ->
				val old = teachers[t.id] ?: TeacherStatistic(t.id, t.shortName, t.longName, 0, 0, 0, 0, 0)
				teachers[t.id] = old.copy(covered = old.covered + n)
			}

			val periodSubjects = period.elements.filter { it.type == ElementType.SUBJECT && !it.replaced }
				.ifEmpty { period.elements.filter { it.type == ElementType.SUBJECT } }
			periodSubjects.distinctBy { it.shortName }.forEach { s ->
				val old = subjects[s.shortName] ?: SubjectStatistic(s.shortName, s.longName, 0, 0, 0)
				subjects[s.shortName] = old.copy(
					longName = old.longName.ifBlank { s.longName },
					lessons = old.lessons + n,
					cancelled = old.cancelled + if (isCancelled) n else 0,
					substituted = old.substituted + if (isSubstitution || isAbsent) n else 0,
				)
			}
		}

		return TimetableStatisticsResult(
			from = from,
			to = until.date,
			lessons = lessons,
			cancelled = cancelled,
			substituted = substituted,
			absent = absent,
			roomChanges = roomChanges,
			weeks = schoolWeeks.size,
			teachers = teachers.values
				.map { it.copy(days = teacherDays[it.id]?.size ?: 0, missedDays = teacherMissedDays[it.id]?.size ?: 0) }
				.filter { it.lessons > 0 || it.covered > 0 }
				.sortedWith(compareByDescending<TeacherStatistic> { it.missed }.thenByDescending { it.missedPercent }.thenBy { it.displayName.lowercase() }),
			subjects = subjects.values
				.filter { it.lessons > 0 }
				.sortedWith(compareByDescending<SubjectStatistic> { it.missed }.thenBy { it.displayName.lowercase() }),
		)
	}
}
