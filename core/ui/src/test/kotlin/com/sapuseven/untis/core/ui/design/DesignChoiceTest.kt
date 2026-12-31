package com.sapuseven.untis.core.ui.design

import com.sapuseven.untis.core.datastore.model.UserSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DesignChoiceTest {
	private fun settings(block: UserSettings.Builder.() -> Unit = {}) = UserSettings.newBuilder().apply(block).build()

	/** Wie beim ersten Öffnen nach dem Update */
	private fun UserSettings.updated() = toBuilder().also(DesignChoice::switchOnLiquidBar).build()

	@Test
	fun asksOnlyOnceAndOnlyWithoutLiquidGlass() {
		val before = settings().updated()
		assertTrue(DesignChoice.pending(before, supported = true))
		assertFalse(DesignChoice.pending(settings(), supported = true)) // erst die Leiste, dann das Fenster
		assertFalse(DesignChoice.pending(before, supported = false))
		assertFalse(DesignChoice.pending(settings { megaLiquidEverywhere = true }.updated(), supported = true))
		assertFalse(DesignChoice.pending(DesignChoice.old(before), supported = true))
		assertFalse(DesignChoice.pending(DesignChoice.liquid(before, before), supported = true))
	}

	@Test
	fun everyoneGetsLiquidBarExactlyOnce() {
		listOf(
			settings(),
			settings { megaLiquidGlass = false; megaGlassBlur = false },
			settings { megaDesignAsked = true; megaLiquidGlass = false; megaDesignBefore = 16 }, // aus 3.6.1
		).forEach { before ->
			assertTrue(DesignChoice.needsLiquidBar(before, supported = true))
			assertFalse(DesignChoice.needsLiquidBar(before, supported = false))
			val after = before.updated()
			assertTrue(after.megaLiquidGlass && after.megaGlassBlur)
			// danach in den Einstellungen ausgeschaltet: bleibt aus, auch nach der Design-Auswahl
			val off = after.toBuilder().setMegaLiquidGlass(false).build()
			assertFalse(DesignChoice.needsLiquidBar(off, supported = true))
			val kept = DesignChoice.old(off)
			assertFalse(kept.megaLiquidGlass)
			assertFalse(DesignChoice.needsLiquidBar(kept, supported = true))
		}
	}

	@Test
	fun keepOld_changesNothingVisible() {
		val before = settings { megaGlassEverywhere = true; megaGlassOpacity = 70 }.updated()
		assertEquals(before, DesignChoice.old(before).toBuilder().clearMegaDesignAsked().clearMegaLiquidEverywhere().build())
	}

	@Test
	fun tryLiquidAndBack_restoresOldDesignWithLiquidBar() {
		val before = settings { megaGlassEverywhere = true }.updated()
		val liquid = DesignChoice.liquid(before, DesignChoice.old(before))
		assertTrue(liquid.megaLiquidGlass && liquid.megaLiquidEverywhere && liquid.megaGlassBlur)
		assertFalse(liquid.megaGlassEverywhere)
		assertFalse(DesignChoice.needsLiquidBar(liquid, supported = true))

		val back = DesignChoice.old(liquid)
		assertTrue(back.megaLiquidGlass && back.megaGlassBlur && back.megaGlassEverywhere)
		assertFalse(back.megaLiquidEverywhere)
	}
}
