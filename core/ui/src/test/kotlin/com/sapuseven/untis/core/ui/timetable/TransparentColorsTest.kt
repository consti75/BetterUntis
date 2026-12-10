package com.sapuseven.untis.core.ui.timetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransparentColorsTest {
	@Test
	fun opaqueKeepsSolidColors() {
		assertEquals(0xFF123456.toInt(), TimetableColorDefaults.opaque(0xFF123456.toInt(), 0xFF000000.toInt()))
	}

	@Test
	fun opaqueMixesOverBackground() {
		// 50 % Weiß über Schwarz -> mittleres Grau, voll deckend
		val c = TimetableColorDefaults.opaque(0x80FFFFFF.toInt(), 0xFF000000.toInt())
		assertEquals(0xFF, c ushr 24)
		assertEquals(0x80, (c shr 16) and 0xFF)
		assertEquals(0x80, c and 0xFF)
	}

	@Test
	fun glassPalettesAreTransparentAndStable() {
		assertTrue(SubjectPalettes.PASTEL_GLASS.colors.all { TimetableColorDefaults.isTransparent(it) })
		assertTrue(SubjectPalettes.NEON_GLASS.colors.all { TimetableColorDefaults.isTransparent(it) })
		assertFalse(SubjectPalettes.STANDARD.colors.any { TimetableColorDefaults.isTransparent(it) })
		// gespeicherte IDs dürfen sich nicht verschieben
		assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7), SubjectPalettes.ALL.map { it.id })
	}
}
