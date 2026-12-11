package com.sapuseven.untis.core.domain.lateness

import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isHiddenBy
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.math.roundToInt

/**
 * MEGA Untis: „Wie spät kommt die Lehrkraft?“
 *
 * Man tippt in der Stunde auf „Lehrkraft ist jetzt da“ (oder trägt die Minuten nach).
 * Daraus wird pro Lehrkraft ein Durchschnitt berechnet. Alles bleibt nur auf dem Handy.
 */

/** Eine erfasste Stunde: so viele Minuten nach Stundenbeginn kam die Lehrkraft */
data class TeacherLateness(
	val periodId: Long,
	val teacherId: Long,
	/** Name zum Anzeigen (ausgeschrieben, sonst Kürzel) */
	val teacherName: String,
	val subject: String,
	val lessonStart: LocalDateTime,
	val minutesLate: Int,
)

/** Alles, was zu einem Profil gespeichert ist */
data class TeacherLatenessData(
	val entries: List<TeacherLateness> = emptyList(),
	/** Lehrkräfte, bei deren Stunden zu Stundenbeginn eine Benachrichtigung kommt */
	val askTeachers: Set<Long> = emptySet(),
) {
	fun forLesson(periodId: Long): List<TeacherLateness> = entries.filter { it.periodId == periodId }
}

/** Auswertung für eine Lehrkraft */
data class TeacherLatenessStats(
	val teacherId: Long,
	val teacherName: String,
	val count: Int,
	/** Durchschnitt in Minuten */
	val average: Double,
	val min: Int,
	val max: Int,
	/**
	 * So viele Minuten kam die Lehrkraft in mindestens 4 von 5 Stunden zu spät
	 * (erst ab [TeacherLatenessCalculator.MIN_FOR_USUALLY] Einträgen, sonst null).
	 */
	val usually: Int?,
	val last: LocalDateTime,
) {
	val averageRounded: Int get() = average.roundToInt()
}

interface TeacherLatenessRepository {
	fun observe(userId: Long): Flow<TeacherLatenessData>

	/** Speichert Einträge; ein vorhandener Eintrag für dieselbe Stunde und Lehrkraft wird ersetzt */
	suspend fun record(userId: Long, entries: List<TeacherLateness>)

	/** Löscht alle Einträge einer Stunde */
	suspend fun removeLesson(userId: Long, periodId: Long)

	/** Löscht alle Einträge einer Lehrkraft */
	suspend fun removeTeacher(userId: Long, teacherId: Long)

	suspend fun setAsk(userId: Long, teacherIds: Collection<Long>, ask: Boolean)

	/** Für die Sicherung: gespeicherte Daten als Text (null = nichts gespeichert) */
	suspend fun exportJson(userId: Long): String?

	/** Sicherung einlesen; [replace] = vorhandene Daten ersetzen statt zusammenführen */
	suspend fun importJson(userId: Long, json: String, replace: Boolean)
}

/**
 * Plant die Benachrichtigungen zu Stundenbeginn neu (nach Änderungen an [TeacherLatenessData.askTeachers]
 * oder an der Einstellung „Bei jeder Stunde nachfragen“).
 */
interface TeacherLatenessPromptController {
	fun refresh()
}

object TeacherLatenessCalculator {
	/** So früh vor Stundenbeginn darf man schon auf „Lehrkraft ist jetzt da“ tippen */
	const val EARLY_MINUTES = 15

	/** Ab so vielen Einträgen wird „meistens mindestens …“ angezeigt */
	const val MIN_FOR_USUALLY = 5

	/** Höchstwert beim Nachtragen */
	const val MAX_MINUTES = 90

	/**
	 * Minuten zu spät, wenn die Lehrkraft jetzt ([now]) gekommen ist;
	 * null, wenn die Stunde noch nicht begonnen hat (mehr als [EARLY_MINUTES] vorher) oder schon vorbei ist.
	 */
	fun minutesLate(start: LocalDateTime, end: LocalDateTime, now: LocalDateTime, zone: TimeZone): Int? {
		val startMillis = start.toInstant(zone).toEpochMilliseconds()
		val endMillis = end.toInstant(zone).toEpochMilliseconds()
		val nowMillis = now.toInstant(zone).toEpochMilliseconds()
		if (nowMillis < startMillis - EARLY_MINUTES * 60_000L || nowMillis > endMillis) return null
		val minutes = ((nowMillis - startMillis) / 60_000L).toInt()
		val length = ((endMillis - startMillis) / 60_000L).toInt().coerceAtLeast(0)
		return minutes.coerceIn(0, length)
	}

	/** Ist die Stunde schon vorbei (nur noch nachtragen)? */
	fun isOver(end: LocalDateTime, now: LocalDateTime): Boolean = now > end

	/** Lehrkräfte, die die Stunde wirklich halten (ohne vertretene) */
	fun activeTeachers(period: Period): List<Element> =
		period.teachers.filter { !it.replaced }.ifEmpty { period.teachers }

	fun teacherName(teacher: Element): String = teacher.longName.ifBlank { teacher.shortName }

	fun subjectName(period: Period): String =
		period.subjects.filter { !it.replaced }.ifEmpty { period.subjects }.firstOrNull()
			?.let { it.longName.ifBlank { it.shortName } }.orEmpty()

	/** Einträge für alle Lehrkräfte einer Stunde */
	fun entriesFor(period: Period, minutesLate: Int): List<TeacherLateness> =
		activeTeachers(period).map { teacher ->
			TeacherLateness(
				periodId = period.id,
				teacherId = teacher.id,
				teacherName = teacherName(teacher),
				subject = subjectName(period),
				lessonStart = period.startDateTime,
				minutesLate = minutesLate.coerceIn(0, MAX_MINUTES),
			)
		}

	/** Auswertung pro Lehrkraft, nach Name sortiert */
	fun stats(entries: List<TeacherLateness>): List<TeacherLatenessStats> =
		entries.groupBy { it.teacherId }
			.map { (teacherId, list) -> statsOf(teacherId, list) }
			.sortedBy { it.teacherName.lowercase() }

	fun statsFor(entries: List<TeacherLateness>, teacherId: Long): TeacherLatenessStats? =
		entries.filter { it.teacherId == teacherId }.takeIf { it.isNotEmpty() }?.let { statsOf(teacherId, it) }

	private fun statsOf(teacherId: Long, list: List<TeacherLateness>): TeacherLatenessStats {
		val minutes = list.map { it.minutesLate }.sorted()
		val latest = list.maxBy { it.lessonStart }
		return TeacherLatenessStats(
			teacherId = teacherId,
			teacherName = latest.teacherName,
			count = list.size,
			average = minutes.average(),
			min = minutes.first(),
			max = minutes.last(),
			// höchster Wert, den mindestens 80 % (4 von 5) der Stunden erreicht haben
			usually = if (minutes.size >= MIN_FOR_USUALLY) minutes[minutes.size - kotlin.math.ceil(minutes.size * 0.8).toInt()] else null,
			last = latest.lessonStart,
		)
	}

	/**
	 * Soll zu Beginn dieser Stunde nachgefragt werden? Nicht bei Ausfall, ausgeblendeten Fächern,
	 * Stunden ohne Lehrkraft und nicht in der zweiten Hälfte einer Doppelstunde (die Lehrkraft ist dann schon da).
	 *
	 * [askAll] = bei jeder Stunde fragen, sonst nur bei den Lehrkräften in [askTeachers].
	 */
	fun shouldAsk(
		period: Period,
		previous: Period?,
		askTeachers: Set<Long>,
		hiddenSubjects: Collection<String>,
		zone: TimeZone,
		askAll: Boolean = false,
	): Boolean {
		if (period.isCancelled() || period.isHiddenBy(hiddenSubjects)) return false
		val teachers = activeTeachers(period).map { it.id }
		if (teachers.isEmpty()) return false
		if (!askAll && teachers.none { it in askTeachers }) return false
		if (previous != null && !previous.isCancelled()) {
			val gap = period.startDateTime.toInstant(zone) - previous.endDateTime.toInstant(zone)
			val sameTeacher = activeTeachers(previous).any { it.id in teachers }
			if (sameTeacher && gap.inWholeMinutes in 0..15) return false
		}
		return true
	}

	/** Nächste Stunde ab [now], zu deren Beginn nachgefragt werden soll */
	fun nextPrompt(
		periods: List<Period>,
		now: LocalDateTime,
		askTeachers: Set<Long>,
		hiddenSubjects: Collection<String>,
		zone: TimeZone,
		askAll: Boolean = false,
	): Period? {
		if (!askAll && askTeachers.isEmpty()) return null
		val sorted = periods.sortedBy { it.startDateTime }
		return sorted.withIndex().firstOrNull { (index, period) ->
			period.startDateTime > now &&
					shouldAsk(period, previousOf(sorted, index), askTeachers, hiddenSubjects, zone, askAll)
		}?.value
	}

	private fun previousOf(sorted: List<Period>, index: Int): Period? {
		val period = sorted[index]
		return sorted.subList(0, index).lastOrNull { it.endDateTime <= period.startDateTime && it.startDateTime.date == period.startDateTime.date }
	}
}
