package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.holiday.HessenHolidays
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodState
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimetableProjectionTest {
	private var id = 1L
	private fun el(type: ElementType, name: String, replaced: Boolean = false) =
		Element(id++, type, name, name, replaced = replaced, timetableAllowed = true)

	private fun p(date: LocalDate, hour: Int, subject: String, teacher: String, states: List<PeriodState> = emptyList(), extra: List<Element> = emptyList()) =
		Period(
			id = id++, lessonId = 0,
			startDateTime = LocalDateTime(date, LocalTime(hour, 0)), endDateTime = LocalDateTime(date, LocalTime(hour, 45)),
			foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
			elements = listOf(el(ElementType.SUBJECT, subject), el(ElementType.TEACHER, teacher)) + extra,
			states = states,
		)

	private val today = LocalDate(2026, 12, 6)       // Sonntag
	private val targetMon = LocalDate(2026, 12, 14)
	private val targetFri = LocalDate(2026, 12, 18)

	@Test
	fun emptyFutureWeek_isFilledWithRegularPlan() {
		val lastWeekMon = LocalDate(2026, 12, 7)
		val sources = mapOf(
			1 to listOf(
				p(lastWeekMon, 8, "M", "MÜL"),
				// Vertretung: SCH statt MÜL – in der Vorschau soll wieder MÜL stehen
				p(lastWeekMon, 9, "D", "SCH", listOf(PeriodState.IRREGULAR), extra = listOf(el(ElementType.TEACHER, "MÜL", replaced = true))),
				// Zusatzstunde ohne Gegenstück – gehört nicht zum normalen Plan
				p(lastWeekMon, 14, "AG", "XYZ", listOf(PeriodState.IRREGULAR)),
			)
		)
		val result = TimetableProjection.project(targetMon, targetFri, emptyList(), sources, emptyList(), today)
		assertEquals(2, result.size)
		assertTrue(result.all { it.states == listOf(PeriodState.PROJECTED) && it.startDateTime.date == targetMon && it.id < 0 })
		val german = result.single { it.startDateTime.time.hour == 9 }
		assertEquals(listOf("MÜL"), german.teachers.map { it.shortName })
	}

	@Test
	fun prefersTwoWeeksBack_forAbWeeks() {
		val sources = mapOf(
			1 to listOf(p(LocalDate(2026, 12, 7), 8, "B-WOCHE", "X")),
			2 to listOf(p(LocalDate(2026, 11, 30), 8, "A-WOCHE", "Y")),
		)
		val result = TimetableProjection.project(targetMon, targetFri, emptyList(), sources, emptyList(), today)
		assertEquals("A-WOCHE", result.single().subjects.single().shortName)
	}

	@Test
	fun noProjectionOnHolidays_orForDaysWithData() {
		val sources = mapOf(1 to (7..11).map { p(LocalDate(2026, 12, it), 8, "M", "MÜL") })
		val holidays = listOf(SchoolHoliday("Testferien", LocalDate(2026, 12, 17), LocalDate(2026, 12, 31)))
		val existing = listOf(p(LocalDate(2026, 12, 15), 8, "M", "MÜL")) // Di hat schon echte Daten
		val result = TimetableProjection.project(targetMon, targetFri, existing, sources, holidays, today)
		// Mo + Di: vor/am letzten Datentag -> nein; Mi -> ja; Do + Fr: Ferien -> nein
		assertEquals(listOf(LocalDate(2026, 12, 16)), result.map { it.startDateTime.date })
	}

	/** Fehler aus dem Video: geteilte Deutsch-Doppelstunde (Vertretung + Ausfall) wurde doppelt übernommen */
	@Test
	fun splitDoubleLesson_isNotDuplicated() {
		fun pp(date: LocalDate, from: LocalTime, to: LocalTime, subject: String, teacher: String, states: List<PeriodState> = emptyList(), extra: List<Element> = emptyList()) =
			p(date, 8, subject, teacher, states, extra).copy(startDateTime = LocalDateTime(date, from), endDateTime = LocalDateTime(date, to))
		val dec7 = LocalDate(2026, 12, 7)
		val nov30 = LocalDate(2026, 11, 30)
		val sources = mapOf(
			2 to listOf(
				pp(dec7, LocalTime(9, 50), LocalTime(10, 35), "D", "SHÄH", listOf(PeriodState.IRREGULAR), listOf(el(ElementType.TEACHER, "POSA", replaced = true))),
				pp(dec7, LocalTime(10, 35), LocalTime(11, 20), "S", "RAU", listOf(PeriodState.IRREGULAR)),
				pp(dec7, LocalTime(10, 35), LocalTime(11, 20), "D", "POSA", listOf(PeriodState.CANCELLED)),
			),
			3 to listOf(pp(nov30, LocalTime(9, 50), LocalTime(11, 20), "D", "POSA")),
		)
		val target = LocalDate(2026, 12, 21)
		val result = TimetableProjection.project(target, LocalDate(2026, 12, 25), emptyList(), sources, emptyList(), today)
		assertEquals(1, result.size)
		assertEquals(LocalTime(9, 50), result[0].startDateTime.time)
		assertEquals(LocalTime(11, 20), result[0].endDateTime.time)
		assertEquals(listOf("POSA"), result[0].teachers.map { it.shortName })
	}

	@Test
	fun hessenHolidays() {
		assertEquals(LocalDate(2027, 3, 28), HessenHolidays.easterSunday(2027))
		assertEquals(LocalDate(2026, 4, 5), HessenHolidays.easterSunday(2026))
		val names = HessenHolidays.forYear(2027).associate { it.name to it.start }
		assertEquals(LocalDate(2027, 5, 27), names["Fronleichnam"])
		assertEquals(LocalDate(2027, 5, 6), names["Christi Himmelfahrt"])
	}
}
