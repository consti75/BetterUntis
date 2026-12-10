package com.sapuseven.untis.feature.timetable.user

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileQrExportTest {
	@Test
	fun officialOrderAndEncoding() {
		assertEquals(
			"untis://setschool?url=nessa.webuntis.com&school=Gym%20M%C3%BCnchen&user=max.muster&key=ABC%2B123",
			ProfileQrExport.buildUri("nessa.webuntis.com", "Gym München", "max.muster", "ABC+123")
		)
	}

	@Test
	fun skipsEmptyValues() {
		assertEquals("untis://setschool?school=demo", ProfileQrExport.buildUri(null, "demo", "", null))
		assertEquals("untis://setschool", ProfileQrExport.buildUri(null, null, null, null))
	}

	@Test
	fun hostFromApiUrl() {
		assertEquals("nessa.webuntis.com", ProfileQrExport.hostOf("https://nessa.webuntis.com/WebUntis"))
		assertEquals(null, ProfileQrExport.hostOf("kein-link"))
	}
}
