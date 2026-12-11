package com.sapuseven.untis.core.domain.lateness

import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeacherLatenessCalculatorTest {
	private val zone = TimeZone.UTC
	private var nextId = 1L

	private fun teacher(id: Long, name: String = "Frau Müller", replaced: Boolean = false) =
		Element(id, ElementType.TEACHER, "T$id", name, replaced = replaced, timetableAllowed = true)

	private fun period(
		hour: Int, minute: Int = 0, length: Int = 45, teachers: List<Element> = listOf(teacher(7)),
		cancelled: Boolean = false, subject: String = "M", day: Int = 11,
	): Period {
		val start = LocalDateTime(2026, 12, day, hour, minute)
		val endMinutes = hour * 60 + minute + length
		return Period(
			id = nextId++, lessonId = 1,
			startDateTime = start,
			endDateTime = LocalDateTime(2026, 12, day, endMinutes / 60, endMinutes % 60),
			foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
			elements = teachers + Element(subject.hashCode().toLong(), ElementType.SUBJECT, subject, "Mathe", timetableAllowed = true),
			states = if (cancelled) listOf(PeriodState.CANCELLED) else emptyList(),
		)
	}

	private fun entry(minutes: Int, teacherId: Long = 7, periodId: Long = nextId++) =
		TeacherLateness(periodId, teacherId, "Frau Müller", "Mathe", LocalDateTime(2026, 12, 1, 8, 0), minutes)

	@Test
	fun countsMinutesSinceLessonStart() {
		val p = period(8)
		val calc = TeacherLatenessCalculator
		assertEquals(7, calc.minutesLate(p.startDateTime, p.endDateTime, LocalDateTime(2026, 12, 11, 8, 7, 40), zone))
		// kurz vor Beginn zählt als pünktlich
		assertEquals(0, calc.minutesLate(p.startDateTime, p.endDateTime, LocalDateTime(2026, 12, 11, 7, 55), zone))
		// zu früh oder schon vorbei: kein Knopf
		assertNull(calc.minutesLate(p.startDateTime, p.endDateTime, LocalDateTime(2026, 12, 11, 7, 30), zone))
		assertNull(calc.minutesLate(p.startDateTime, p.endDateTime, LocalDateTime(2026, 12, 11, 8, 46), zone))
	}

	@Test
	fun averageAndUsually() {
		val stats = TeacherLatenessCalculator.stats(listOf(2, 4, 5, 6, 8, 11).map { entry(it) }).single()
		assertEquals(6, stats.count)
		assertEquals(6.0, stats.average, 0.001)
		assertEquals(2, stats.min)
		assertEquals(11, stats.max)
		// in 4 von 5 Stunden mindestens …: 5 von 6 Stunden hatten mindestens 4 Minuten
		assertEquals(4, stats.usually)
		val more = TeacherLatenessCalculator.stats(listOf(1, 4, 5, 5, 6, 7, 7, 8, 9, 12).map { entry(it) }).single()
		// 8 von 10 Stunden hatten mindestens 5 Minuten
		assertEquals(5, more.usually)
	}

	@Test
	fun usuallyOnlyWithEnoughEntries() {
		assertNull(TeacherLatenessCalculator.stats(listOf(3, 5).map { entry(it) }).single().usually)
	}

	@Test
	fun recordsOnlyTeachersWhoTeach() {
		val p = period(8, teachers = listOf(teacher(1, "Herr Alt", replaced = true), teacher(2, "Frau Neu")))
		val entries = TeacherLatenessCalculator.entriesFor(p, 6)
		assertEquals(listOf(2L), entries.map { it.teacherId })
		assertEquals("Frau Neu", entries.single().teacherName)
	}

	@Test
	fun nextPromptSkipsCancelledOtherTeachersAndSecondHalfOfDoubleLesson() {
		val first = period(8)                     // 8:00–8:45, Lehrkraft 7
		val second = period(8, 45)                // 8:45–9:30, gleiche Lehrkraft → Doppelstunde, nicht fragen
		val other = period(9, 50, teachers = listOf(teacher(9, "Herr B")))
		val cancelled = period(10, 40, cancelled = true)
		val later = period(11, 30)
		val periods = listOf(first, second, other, cancelled, later)
		val now = LocalDateTime(2026, 12, 11, 7, 0)
		assertEquals(first.id, TeacherLatenessCalculator.nextPrompt(periods, now, setOf(7), emptySet(), zone)?.id)
		val afterFirst = LocalDateTime(2026, 12, 11, 8, 1)
		assertEquals(later.id, TeacherLatenessCalculator.nextPrompt(periods, afterFirst, setOf(7), emptySet(), zone)?.id)
		assertNull(TeacherLatenessCalculator.nextPrompt(periods, now, emptySet(), emptySet(), zone))
	}

	@Test
	fun askAllAsksForEveryTeacherButNotWithoutTeacher() {
		val noTeacher = period(7, 10, teachers = emptyList())
		val first = period(8)                     // Lehrkraft 7
		val second = period(8, 45)                // Doppelstunde → nicht fragen
		val other = period(9, 50, teachers = listOf(teacher(9, "Herr B")))
		val cancelled = period(10, 40, cancelled = true)
		val periods = listOf(noTeacher, first, second, other, cancelled)
		val now = LocalDateTime(2026, 12, 11, 7, 0)
		// ohne „Alle“ und ohne ausgewählte Lehrkraft: nie fragen
		assertNull(TeacherLatenessCalculator.nextPrompt(periods, now, emptySet(), emptySet(), zone))
		assertEquals(first.id, TeacherLatenessCalculator.nextPrompt(periods, now, emptySet(), emptySet(), zone, askAll = true)?.id)
		val afterFirst = LocalDateTime(2026, 12, 11, 8, 1)
		assertEquals(other.id, TeacherLatenessCalculator.nextPrompt(periods, afterFirst, emptySet(), emptySet(), zone, askAll = true)?.id)
		val afterOther = LocalDateTime(2026, 12, 11, 9, 51)
		assertNull(TeacherLatenessCalculator.nextPrompt(periods, afterOther, emptySet(), emptySet(), zone, askAll = true))
	}
}
