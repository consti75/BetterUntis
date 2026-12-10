package com.sapuseven.untis.feature.notifications.changes

import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

class ChangeWatchIntervalTest {
	@Test
	fun normalIntervalsUnchanged() {
		assertEquals(1.minutes, ChangeWatchService.intervalAt(LocalTime(7, 0)))
		assertEquals(2.minutes, ChangeWatchService.intervalAt(LocalTime(10, 0)))
		assertEquals(15.minutes, ChangeWatchService.intervalAt(LocalTime(23, 0)))
		assertEquals(15.minutes, ChangeWatchService.intervalAt(LocalTime(10, 0), batterySaver = true))
	}

	@Test
	fun wifiOnlyFallsBackToRareChecks() {
		assertEquals(30.minutes, ChangeWatchService.intervalAt(LocalTime(7, 0), restricted = true))
		assertEquals(30.minutes, ChangeWatchService.intervalAt(LocalTime(10, 0), batterySaver = true, restricted = true))
		assertEquals(60.minutes, ChangeWatchService.intervalAt(LocalTime(23, 0), restricted = true))
	}
}
