package com.sapuseven.untis.core.ui.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
	@Test
	fun buildNumberDecidesForCiBuilds() {
		assertTrue(UpdateVersion.isNewer("build-46", "2.1.0", "2.1.0", currentBuild = 45))
		assertFalse(UpdateVersion.isNewer("build-45", "2.1.0", "2.1.0", currentBuild = 45))
		assertFalse(UpdateVersion.isNewer("build-44", "2.2.0", "2.1.0", currentBuild = 45))
	}

	@Test
	fun versionDecidesForSelfBuilt() {
		assertTrue(UpdateVersion.isNewer("build-46", "2.1.1", "2.1.0-DEBUG", currentBuild = 0))
		assertFalse(UpdateVersion.isNewer("build-46", "2.1.0", "2.1.0", currentBuild = 0))
		assertTrue(UpdateVersion.isNewer("build-46", "2.10", "2.9.9", currentBuild = 0))
		assertFalse(UpdateVersion.isNewer("x", "kaputt", "2.1.0", currentBuild = 0))
	}

	@Test
	fun picksPhoneApkNotWatch() {
		assertEquals(
			"MEGA-Untis-2.1.0-build46.apk",
			UpdateVersion.phoneApk(listOf("MEGA-Untis-Uhr-2.1.0-build46.apk", "MEGA-Untis-2.1.0-build46.apk"))
		)
		assertNull(UpdateVersion.phoneApk(listOf("MEGA-Untis-Uhr-2.1.0-build46.apk")))
	}

	@Test
	fun parsesVersionAndBuild() {
		assertEquals(listOf(2, 1, 0), UpdateVersion.versionOf("MEGA Untis 2.1.0"))
		assertEquals(46, UpdateVersion.buildOf("build-46"))
		assertNull(UpdateVersion.buildOf("v2.1.0"))
	}

	@Test
	fun notesWithoutInstallSection() {
		val body = "## Neue Funktionen\n\n- **Wecker**\n\n### Installieren\n- Handy\n\n<sub>Build 46</sub>"
		assertEquals("Neue Funktionen\n\n- Wecker", UpdateVersion.cleanNotes(body))
	}

	@Test
	fun historyPerVersionNewestFirst() {
		val releases = listOf(
			Triple(47, "2.5.0", "Version 2.5.0"),
			Triple(49, "2.6.0", "Version 2.6.0 (master)"),
			Triple(48, "2.6.0", "Version 2.6.0 (Zweig)"),
			Triple(45, "2.4.0", ""),
		)
		assertEquals(
			listOf("2.6.0" to "Version 2.6.0 (master)", "2.5.0" to "Version 2.5.0"),
			UpdateVersion.historyOf(releases)
		)
	}

	@Test
	fun changelogBetweenVersions() {
		val versions = com.sapuseven.untis.core.ui.changelog.Changelog.between("2.4.0", "2.6.0").map { it.version }
		assertEquals(listOf("2.6.0", "2.5.0"), versions)
		val all = com.sapuseven.untis.core.ui.changelog.Changelog.between(null, "2.6.0-DEBUG")
		assertEquals("2.6.0", all.first().version)
		assertEquals("1.0.0", all.last().version)
		assertEquals(emptyList<Any>(), com.sapuseven.untis.core.ui.changelog.Changelog.between("2.6.0", "2.6.0"))
	}
}
