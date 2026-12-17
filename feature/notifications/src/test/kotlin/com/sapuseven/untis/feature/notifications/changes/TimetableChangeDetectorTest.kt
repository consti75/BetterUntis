package com.sapuseven.untis.feature.notifications.changes

import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import com.sapuseven.untis.core.model.timetable.TimeGrid
import com.sapuseven.untis.core.model.timetable.TimeGridDay
import com.sapuseven.untis.core.model.timetable.TimeGridUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimetableChangeDetectorTest {
	private val monday = LocalDate(2026, 12, 7)
	private val tuesday = LocalDate(2026, 12, 8)
	private val range = monday to LocalDate(2026, 12, 14)
	private var nextId = 1L

	private fun el(type: ElementType, name: String, long: String = name, replaced: Boolean = false) =
		Element(nextId++, type, name, long, replaced = replaced, timetableAllowed = true)

	private fun period(
		date: LocalDate, start: LocalTime, end: LocalTime,
		subject: String, teacher: String, room: String,
		states: List<PeriodState> = emptyList(),
		extra: List<Element> = emptyList(),
	) = Period(
		id = nextId++, lessonId = 0,
		startDateTime = LocalDateTime(date, start), endDateTime = LocalDateTime(date, end),
		foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
		elements = listOf(el(ElementType.SUBJECT, subject, if (subject == "GE") "Geschichte" else subject), el(ElementType.TEACHER, teacher), el(ElementType.ROOM, room)) + extra,
		states = states,
	)

	private fun snap(vararg periods: Period) = TimetableChangeDetector.snapshot(periods.toList(), range.first, range.second)

	private val first = LocalTime(8, 0) to LocalTime(8, 45)
	private val second = LocalTime(8, 50) to LocalTime(9, 35)
	private val third = LocalTime(9, 40) to LocalTime(10, 25)
	private val nowMondayEvening = LocalDateTime(monday, LocalTime(18, 30))

	@Test
	fun noChange_noNotification() {
		val a = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104"))
		val b = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104"))
		assertTrue(TimetableChangeDetector.diff(a, b, nowMondayEvening).isEmpty())
	}

	@Test
	fun teacherChangeTomorrowThirdPeriod() {
		val a = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104"))
		val b = snap(
			period(
				tuesday, third.first, third.second, "M", "SCH", "A104", listOf(PeriodState.IRREGULAR),
				extra = listOf(el(ElementType.TEACHER, "MÜL", replaced = true))
			)
		)
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(1, changes.size)
		assertEquals("Vertretung", changes[0].headline)
		assertEquals(listOf("Lehrkraft: MÜL → SCH"), changes[0].details)

		val grid = TimeGrid(listOf(TimeGridDay(DayOfWeek.TUESDAY, listOf(
			TimeGridUnit("1", first.first, first.second),
			TimeGridUnit("2", second.first, second.second),
			TimeGridUnit("3", third.first, third.second),
		))))
		assertEquals("Morgen, 3. Std · M", ChangeNotifier.title(changes[0], grid, monday))
	}

	@Test
	fun historyCancelledTomorrow() {
		val a = snap(period(tuesday, second.first, second.second, "GE", "HOF", "A003"))
		val b = snap(period(tuesday, second.first, second.second, "GE", "HOF", "A003", listOf(PeriodState.CANCELLED)))
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(1, changes.size)
		assertEquals(LessonChange.Kind.CANCELLED, changes[0].kind)
		assertEquals("Morgen, 08:50 · Geschichte", ChangeNotifier.title(changes[0], null, monday))
		assertEquals("Fällt aus", ChangeNotifier.text(changes[0]))
	}

	@Test
	fun sameDayCancellationAt0720_onlyUpcomingLessonsReported() {
		val now = LocalDateTime(tuesday, LocalTime(7, 20))
		val a = snap(
			period(monday, first.first, first.second, "D", "SCH", "B12"),
			period(tuesday, first.first, first.second, "E", "WEB", "A201"),
			period(tuesday, second.first, second.second, "E", "WEB", "A201"),
		)
		val b = snap(
			period(monday, first.first, first.second, "D", "SCH", "B12", listOf(PeriodState.CANCELLED)), // gestern: egal
			period(tuesday, first.first, first.second, "E", "WEB", "A201", listOf(PeriodState.CANCELLED)),
			period(tuesday, second.first, second.second, "E", "WEB", "A201", listOf(PeriodState.CANCELLED)),
		)
		val changes = TimetableChangeDetector.diff(a, b, now)
		assertEquals(2, changes.size)
		assertTrue(changes.all { it.kind == LessonChange.Kind.CANCELLED && it.lesson.start.date == tuesday })
		assertEquals("Heute", ChangeNotifier.dayLabel(tuesday, tuesday))
	}

	@Test
	fun roomChangeAndExam() {
		val a = snap(
			period(tuesday, first.first, first.second, "BIO", "KLE", "NW1"),
			period(tuesday, second.first, second.second, "PH", "KLE", "NW2"),
		)
		val b = snap(
			period(tuesday, first.first, first.second, "BIO", "KLE", "NW1", listOf(PeriodState.EXAM)),
			period(tuesday, second.first, second.second, "PH", "KLE", "A104", listOf(PeriodState.IRREGULAR),
				extra = listOf(el(ElementType.ROOM, "NW2", replaced = true))),
		)
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(listOf("Prüfung eingetragen", "Raumänderung"), changes.map { it.headline })
		assertEquals(listOf("Raum: NW2 → A104"), changes[1].details)
	}

	@Test
	fun cancelledPlusAdditionalSubstituteLesson() {
		val a = snap(period(tuesday, third.first, third.second, "GE", "HOF", "A003"))
		val b = snap(
			period(tuesday, third.first, third.second, "GE", "HOF", "A003", listOf(PeriodState.CANCELLED)),
			period(tuesday, third.first, third.second, "M", "MÜL", "A104", listOf(PeriodState.IRREGULAR)),
		)
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(setOf(LessonChange.Kind.CANCELLED, LessonChange.Kind.ADDED), changes.map { it.kind }.toSet())
	}

	@Test
	fun lessonsOutsideOldRangeAreNotReportedAsNew() {
		val a = TimetableChangeDetector.snapshot(emptyList(), monday, LocalDate(2026, 12, 13))
		val b = snap(period(LocalDate(2026, 12, 14), first.first, first.second, "M", "MÜL", "A104"))
		assertTrue(TimetableChangeDetector.diff(a, b, nowMondayEvening).isEmpty())
	}

	private val grid = TimeGrid(listOf(TimeGridDay(DayOfWeek.TUESDAY, listOf(
		TimeGridUnit("", first.first, first.second),
		TimeGridUnit("", second.first, second.second),
		TimeGridUnit("", third.first, third.second),
	))))

	@Test
	fun doubleLessonCancelled_showsBothPeriods() {
		val a = snap(period(tuesday, first.first, second.second, "KU", "ABC", "07-04"))
		val b = snap(period(tuesday, first.first, second.second, "KU", "ABC", "07-04", listOf(PeriodState.CANCELLED)))
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(1, changes.size)
		assertEquals("Morgen, 1.–2. Std · KU", ChangeNotifier.title(changes[0], grid, monday))
	}

	@Test
	fun unlabelledGrid_isCounted() {
		val a = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104"))
		val b = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104", listOf(PeriodState.CANCELLED)))
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals("Morgen, 3. Std · M", ChangeNotifier.title(changes[0], grid, monday))
	}

	@Test
	fun doubleLessonSplit_isNotAnExtraLesson() {
		val a = snap(period(tuesday, first.first, second.second, "KU", "ABC", "07-04"))
		val b = snap(
			period(tuesday, first.first, first.second, "KU", "ABC", "07-04", listOf(PeriodState.CANCELLED)),
			period(tuesday, second.first, second.second, "KU", "ABC", "07-04"),
		)
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(1, changes.size)
		assertEquals(LessonChange.Kind.CANCELLED, changes[0].kind)
		assertEquals("Morgen, 1. Std · KU", ChangeNotifier.title(changes[0], grid, monday))
	}

	@Test
	fun splitPartMergedIntoCancelledLesson_saysCancelled() {
		val a = snap(
			period(tuesday, first.first, first.second, "KU", "ABC", "07-04", listOf(PeriodState.CANCELLED)),
			period(tuesday, second.first, second.second, "KU", "ABC", "07-04"),
		)
		val b = snap(period(tuesday, first.first, second.second, "KU", "ABC", "07-04", listOf(PeriodState.CANCELLED)))
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(1, changes.size)
		assertEquals("fällt aus", changes[0].headline)
		assertEquals("Morgen, 2. Std · KU", ChangeNotifier.title(changes[0], grid, monday))
	}

	@Test
	fun reallyRemovedLesson_stillReported() {
		val a = snap(period(tuesday, third.first, third.second, "M", "MÜL", "A104"))
		val b = snap()
		val changes = TimetableChangeDetector.diff(a, b, nowMondayEvening)
		assertEquals(LessonChange.Kind.REMOVED, changes.single().kind)
	}

	@Test
	fun hiddenZeroPeriod_countsLikeTimetable() {
		// Schule hat eine 0. Stunde vor 8 Uhr, im Stundenplan ausgeblendet (Bereich 2–4, neu bei 1 beginnen)
		val withZero = TimeGrid(listOf(TimeGridDay(DayOfWeek.TUESDAY, listOf(
			TimeGridUnit("", LocalTime(7, 10), LocalTime(7, 55)),
			TimeGridUnit("", first.first, first.second),
			TimeGridUnit("", second.first, second.second),
			TimeGridUnit("", third.first, third.second),
		))))
		val a = snap(period(tuesday, second.first, third.second, "SP", "RAD", "Forum 1"))
		val b = snap(period(tuesday, second.first, third.second, "SP", "RAD", "42-Matten"))
		val change = TimetableChangeDetector.diff(a, b, nowMondayEvening).single()
		assertEquals("Morgen, 3.–4. Std · SP", ChangeNotifier.title(change, withZero, monday))
		assertEquals(
			"Morgen, 2.–3. Std · SP",
			ChangeNotifier.title(change, withZero, monday, numbering = HourNumbering(HourNumbering.parseRange("2-4"), restartAtOne = true))
		)
	}
}
