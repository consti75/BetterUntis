package com.sapuseven.untis.feature.notifications.changes

import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isExam
import com.sapuseven.untis.core.domain.timetable.isIrregular
import com.sapuseven.untis.core.domain.timetable.isTeacherAbsent
import com.sapuseven.untis.core.domain.timetable.rooms
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.model.timetable.Period
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

/** Zustand einer einzelnen Stunde, so wie er zum Vergleichen gespeichert wird. */
@Serializable
data class LessonState(
	val key: String,
	val start: LocalDateTime,
	val end: LocalDateTime,
	val subject: String,
	val subjectLong: String,
	val teachers: List<String>,
	val rooms: List<String>,
	val cancelled: Boolean,
	val exam: Boolean,
	val teacherAbsent: Boolean,
	val irregular: Boolean,
	val info: List<String>,
)

/** Gespeicherter Stand des Stundenplans für einen Zeitraum. */
@Serializable
data class TimetableSnapshot(
	val rangeStart: LocalDate,
	val rangeEnd: LocalDate,
	val lessons: List<LessonState>,
)

/** Eine erkannte Änderung an einer Stunde. */
data class LessonChange(
	val lesson: LessonState,
	/** Kurze Hauptaussage, z. B. "fällt aus" */
	val headline: String,
	/** Einzelheiten, z. B. "Lehrkraft: MÜL → SCH" */
	val details: List<String>,
	val kind: Kind,
) {
	enum class Kind { CANCELLED, RESTORED, ADDED, REMOVED, CHANGED, EXAM, TEACHER_ABSENT }
}

object TimetableChangeDetector {
	fun snapshot(periods: List<Period>, rangeStart: LocalDate, rangeEnd: LocalDate): TimetableSnapshot {
		val used = mutableMapOf<String, Int>()
		val lessons = periods
			.sortedWith(compareBy<Period>({ it.startDateTime }, { it.isCancelled() }, { it.id }))
			.map { period ->
				val subjects = period.subjects
				val currentSubject = subjects.firstOrNull { !it.replaced } ?: subjects.firstOrNull()
				// Schlüssel über das ursprüngliche Fach, damit eine Fachänderung als Änderung erkannt wird
				val originalSubject = subjects.firstOrNull { it.replaced } ?: currentSubject
				val baseKey = "${period.startDateTime}|${originalSubject?.shortName.orEmpty()}"
				val n = used.merge(baseKey, 1, Int::plus) ?: 1
				LessonState(
					key = if (n == 1) baseKey else "$baseKey#$n",
					start = period.startDateTime,
					end = period.endDateTime,
					subject = currentSubject?.shortName.orEmpty(),
					subjectLong = currentSubject?.longName?.ifBlank { null } ?: currentSubject?.shortName.orEmpty(),
					teachers = period.teachers.filter { !it.replaced }.map { it.shortName }.sorted(),
					rooms = period.rooms.filter { !it.replaced }.map { it.shortName }.sorted(),
					cancelled = period.isCancelled(),
					exam = period.isExam(),
					teacherAbsent = period.isTeacherAbsent(),
					irregular = period.isIrregular(),
					info = period.infoTexts.map { it.text.trim() }.filter { it.isNotEmpty() }.distinct(),
				)
			}
		return TimetableSnapshot(rangeStart, rangeEnd, lessons)
	}

	/**
	 * Vergleicht zwei Stände. Berücksichtigt nur Stunden, die noch nicht vorbei sind
	 * und in beiden Ständen im abgefragten Zeitraum liegen.
	 */
	fun diff(
		old: TimetableSnapshot,
		new: TimetableSnapshot,
		now: LocalDateTime,
		texts: ChangeTexts = ChangeTexts.GERMAN,
	): List<LessonChange> {
		val from = maxOf(old.rangeStart, new.rangeStart)
		val to = minOf(old.rangeEnd, new.rangeEnd)
		fun relevant(l: LessonState) = l.end > now && l.start.date >= from && l.start.date <= to

		val oldMap = old.lessons.filter(::relevant).associateBy { it.key }
		val newMap = new.lessons.filter(::relevant).associateBy { it.key }

		val changes = mutableListOf<LessonChange>()

		newMap.values.forEach { n ->
			val o = oldMap[n.key]
			// Stunde neu geteilt (z. B. Doppelstunde → zwei Einzelstunden)? Dann mit der alten Stunde vergleichen,
			// die diese Zeit schon abgedeckt hat – das ist keine „zusätzliche Stunde“.
			val cover = if (o == null) old.lessons.firstOrNull { it.key != n.key && covers(it, n) && relevant(it) } else null
			when {
				cover != null -> compare(cover, n, texts)?.let { changes += it }

				o == null && n.cancelled ->
					changes += LessonChange(n, texts.cancelled, emptyList(), LessonChange.Kind.CANCELLED)

				o == null -> changes += LessonChange(
					n, texts.added,
					listOfNotNull(
						n.teachers.takeIf { it.isNotEmpty() }?.let { "${texts.labelTeacher}: ${it.joinToString()}" },
						n.rooms.takeIf { it.isNotEmpty() }?.let { "${texts.labelRoom}: ${it.joinToString()}" },
						n.info.takeIf { it.isNotEmpty() }?.let { "${texts.labelInfo}: ${it.joinToString(" / ")}" },
					),
					LessonChange.Kind.ADDED
				)

				else -> compare(o, n, texts)?.let { changes += it }
			}
		}

		oldMap.values.filter { it.key !in newMap && !it.cancelled }.forEach { o ->
			// In einer anderen Stunde aufgegangen (z. B. zwei Einzelstunden → eine Doppelstunde)?
			// Dann melden, was sich für diese Zeit wirklich geändert hat (oft: „fällt aus“).
			val cover = new.lessons.firstOrNull { it.key != o.key && covers(it, o) }
			if (cover != null) {
				compare(o, cover.copy(key = o.key, start = o.start, end = o.end), texts)?.let { changes += it }
			} else {
				changes += LessonChange(o, texts.removed, emptyList(), LessonChange.Kind.REMOVED)
			}
		}

		return changes.sortedBy { it.lesson.start }
	}

	/** Gleiches Fach und [outer] umfasst die ganze Zeit von [inner] */
	private fun covers(outer: LessonState, inner: LessonState) =
		outer.subject == inner.subject && outer.subject.isNotBlank() &&
			outer.start <= inner.start && outer.end >= inner.end

	private fun compare(o: LessonState, n: LessonState, texts: ChangeTexts): LessonChange? {
		val details = mutableListOf<String>()

		if (o.subject != n.subject && !n.cancelled)
			details += "${texts.labelSubject}: ${o.subject.ifBlank { "–" }} → ${n.subject.ifBlank { "–" }}"
		if (o.teachers != n.teachers && !n.cancelled) {
			details += if (n.teachers.isEmpty()) texts.teacherMissing(o.teachers.joinToString())
			else "${texts.labelTeacher}: ${o.teachers.joinToString().ifBlank { "–" }} → ${n.teachers.joinToString()}"
		}
		if (o.rooms != n.rooms && !n.cancelled)
			details += "${texts.labelRoom}: ${o.rooms.joinToString().ifBlank { "–" }} → ${n.rooms.joinToString().ifBlank { "–" }}"
		val info = if (o.info != n.info && n.info.isNotEmpty()) "${texts.labelInfo}: ${n.info.joinToString(" / ")}" else null
		info?.let { details += it }

		return when {
			!o.cancelled && n.cancelled -> LessonChange(n, texts.cancelled, listOfNotNull(info), LessonChange.Kind.CANCELLED)
			o.cancelled && !n.cancelled -> LessonChange(n, texts.restored, details, LessonChange.Kind.RESTORED)
			!o.exam && n.exam -> LessonChange(n, texts.examAdded, details, LessonChange.Kind.EXAM)
			!o.teacherAbsent && n.teacherAbsent && !n.cancelled ->
				LessonChange(n, texts.teacherAbsent, details, LessonChange.Kind.TEACHER_ABSENT)
			o.exam && !n.exam -> LessonChange(n, texts.examRemoved, details, LessonChange.Kind.CHANGED)
			details.isNotEmpty() -> LessonChange(n, headlineFor(o, n, texts), details, LessonChange.Kind.CHANGED)
			else -> null
		}
	}

	private fun headlineFor(o: LessonState, n: LessonState, texts: ChangeTexts): String = when {
		o.subject != n.subject -> texts.subjectChange
		o.teachers != n.teachers -> texts.substitution
		o.rooms != n.rooms -> texts.roomChange
		else -> texts.newInfo
	}
}
