package com.sapuseven.untis.feature.timetable.mega

import com.sapuseven.untis.feature.timetable.weekview.EventStyle
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class GlanceMemoryTest {
	private fun lesson(id: Long, start: String, end: String) = RememberedLesson(id, "Kunst", "MerL", "07-04", start, end, 0)

	private val saved = RememberedGlance(
		1, listOf(
			lesson(1, "2026-12-07T08:00", "2026-12-07T08:45"),
			lesson(2, "2026-12-07T08:50", "2026-12-07T09:35"),
		)
	)

	private fun glance(page: Int) = LessonGlance(
		null,
		LessonGlanceItem(
			WeekViewEvent(9, "M", eventStyle = EventStyle.ThemePrimary, start = LocalDateTime.parse("2026-12-14T08:00"), end = LocalDateTime.parse("2026-12-14T08:45")),
			page
		),
		false
	)

	@Test
	fun remembered_followsTheClock() {
		val during = saved.glanceAt(LocalDateTime.parse("2026-12-07T08:10"))!!
		assertEquals(1L, during.now?.event?.id)
		assertEquals(2L, during.next?.event?.id)
		val pause = saved.glanceAt(LocalDateTime.parse("2026-12-07T08:47"))!!
		assertNull(pause.now)
		assertEquals(2L, pause.next?.event?.id)
		assertNull(saved.glanceAt(LocalDateTime.parse("2026-12-07T10:00")))
	}

	@Test
	fun nothingLoaded_showsRemembered() {
		val remembered = glance(0)
		assertSame(remembered, chooseGlance(null, emptySet(), remembered))
		assertSame(remembered, chooseGlance(null, setOf(0), remembered))
	}

	@Test
	fun laterWeekLoadedFirst_waitsForTheWeeksBefore() {
		val remembered = glance(1)
		val live = glance(2)
		assertSame(remembered, chooseGlance(live, setOf(0, 2), remembered))
		assertSame(live, chooseGlance(live, setOf(0, 1, 2), remembered))
		// nichts gemerkt (erstes Öffnen): lieber das Geladene als gar nichts
		assertSame(live, chooseGlance(live, setOf(0, 2), null))
	}

	@Test
	fun allLoadedWithoutLessons_hidesRemembered() {
		assertNull(chooseGlance(null, setOf(0, 1, 2, 3), glance(1)))
	}
}
