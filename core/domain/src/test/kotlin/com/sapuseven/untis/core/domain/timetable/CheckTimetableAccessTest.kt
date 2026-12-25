package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.holiday.HolidayRepository
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodDetails
import com.sapuseven.untis.core.model.timetable.School
import com.sapuseven.untis.core.model.timetable.SchoolApi
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import com.sapuseven.untis.core.model.timetable.TimeGrid
import com.sapuseven.untis.core.model.timetable.TimeGridDay
import com.sapuseven.untis.core.model.timetable.TimeGridUnit
import com.sapuseven.untis.core.model.timetable.Timetable
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CheckTimetableAccessTest {
	private class NoRight : Throwable("no right")

	private val monday = LocalDate(2026, 11, 30)
	private val me = Element(1, ElementType.STUDENT, "Ich", "Ich", timetableAllowed = true)
	private val user = User(
		id = 1, name = "", displayName = "", school = School("", "", api = SchoolApi("", "", "", "")),
		element = me, rights = emptyList(),
		timeGrid = TimeGrid(DayOfWeek.entries.take(5).map { TimeGridDay(it, listOf(TimeGridUnit("1", LocalTime(8, 0), LocalTime(8, 45)))) }),
	)
	private val lesson = Period(
		id = 7, lessonId = 7,
		startDateTime = LocalDateTime(monday, LocalTime(8, 0)), endDateTime = LocalDateTime(monday, LocalTime(8, 45)),
		foreColor = "", backColor = "", innerForeColor = "", innerBackColor = "",
	)

	private fun teacher(allowed: Boolean) = Element(20, ElementType.TEACHER, "MÜL", "Müller", timetableAllowed = allowed)

	/** Gespeicherte Stammdaten [known], Antwort des Servers [server], lokal gespeicherte Stunden [stored] */
	private inner class Fake(
		val known: Element?,
		val stored: List<Period>? = null,
		val server: () -> List<Period> = { emptyList() },
	) : TimetableRepository, ElementRepository, WeekLogicService, HolidayRepository {
		val requests = mutableListOf<FromCache>()

		override fun getTimetable(user: User, params: TimetableRepository.TimetableParams, fromCache: FromCache, maxAge: Long?): Flow<Timetable> = flow {
			requests += fromCache
			val periods = if (fromCache == FromCache.ONLY) stored ?: throw NoSuchElementException() else server()
			emit(Timetable(params.startDate, params.endDate, Instant.fromEpochMilliseconds(0), periods))
		}

		override fun isAccessDenied(error: Throwable) = error is NoRight
		override suspend fun getElement(key: ElementKey) = known?.takeIf { it.id == key.id && it.type == key.type }
		override suspend fun getHolidays(user: User): List<SchoolHoliday> = emptyList()

		override val weekLength = 5
		override val firstDayOfWeek = DayOfWeek.MONDAY
		override fun currentWeekStartDate(): java.time.LocalDate = java.time.LocalDate.of(2026, 11, 30)
		override fun pageIndexForDate(date: LocalDate, defaultToNext: Boolean) = 0
		override fun startDateForPageIndex(pageIndex: Int, defaultToNext: Boolean) = monday.plus(DatePeriod(days = 7 * pageIndex))

		override val classes = flowOf(emptyList<Element>())
		override val teachers = flowOf(emptyList<Element>())
		override val subjects = flowOf(emptyList<Element>())
		override val rooms = flowOf(emptyList<Element>())
		override val timetableElements = flowOf(emptyMap<ElementType, List<Element>>())
		override suspend fun getAllElements() = listOfNotNull(known)

		override suspend fun getPeriodData(user: User, periods: Set<Period>): Result<Map<Long, PeriodDetails>> = error("unbenutzt")
		override suspend fun postLessonTopic(user: User, periodId: Long, lessonTopic: String): Result<Boolean> = error("unbenutzt")
		override suspend fun postAbsence(user: User, periodId: Long, studentId: Long, startTime: LocalTime, endTime: LocalTime): Result<List<Absence>> = error("unbenutzt")
		override suspend fun deleteAbsence(user: User, absenceId: Long): Result<Boolean> = error("unbenutzt")
		override suspend fun postAbsencesChecked(user: User, periodIds: Set<Long>): Result<Unit> = error("unbenutzt")
	}

	private fun Fake.check(element: Element) = runBlocking {
		CheckTimetableAccessUseCase(this@check, this@check, this@check, GetTimetableUseCase(this@check, MergeTimetablePeriods(), this@check, this@check))(user, element, 0)
	}

	@Test
	fun allowedWithLessons_opensDirectly() =
		assertEquals(TimetableAccess.OPEN, Fake(teacher(true)) { listOf(lesson) }.check(teacher(true)))

	@Test
	fun lockedBySchool_asksWithoutAskingTheServer() {
		val fake = Fake(teacher(false))
		assertEquals(TimetableAccess.LOCKED, fake.check(teacher(false)))
		assertTrue(fake.requests.all { it == FromCache.ONLY })
	}

	@Test
	fun lockedBySchool_butLessonsWereSeenBefore_opensDirectly() =
		assertEquals(TimetableAccess.OPEN, Fake(teacher(false), stored = listOf(lesson)).check(teacher(false)))

	@Test
	fun lockedBySchool_andStoredWeekIsEmpty_asks() =
		assertEquals(TimetableAccess.LOCKED, Fake(teacher(false), stored = emptyList()).check(teacher(false)))

	@Test
	fun masterDataCountsMoreThanTheLesson() =
		assertEquals(TimetableAccess.OPEN, Fake(teacher(true)) { listOf(lesson) }.check(teacher(false)))

	@Test
	fun allowedButEmpty_asks() =
		assertEquals(TimetableAccess.EMPTY, Fake(teacher(true)).check(teacher(true)))

	@Test
	fun serverRefuses_asks() =
		assertEquals(TimetableAccess.LOCKED, Fake(teacher(true)) { throw NoRight() }.check(teacher(true)))

	@Test
	fun offline_opensAsBefore() =
		assertEquals(TimetableAccess.OPEN, Fake(teacher(true)) { throw IOException("offline") }.check(teacher(true)))

	@Test
	fun ownTimetable_isNeverAsked() {
		val fake = Fake(null)
		assertEquals(TimetableAccess.OPEN, fake.check(me.copy(timetableAllowed = false)))
		assertTrue(fake.requests.isEmpty())
	}
}
