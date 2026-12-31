package com.sapuseven.untis.core.ui.design

import com.sapuseven.untis.core.datastore.model.UserSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DesignChoiceTest {
	private fun settings(block: UserSettings.Builder.() -> Unit = {}) = UserSettings.newBuilder().apply(block).build()

	@Test
	fun asksOnlyOnceAndOnlyWithoutLiquidGlass() {
		val before = settings()
		assertTrue(DesignChoice.pending(before, supported = true))
		assertFalse(DesignChoice.pending(before, supported = false))
		assertFalse(DesignChoice.pending(settings { megaLiquidEverywhere = true }, supported = true))
		assertFalse(DesignChoice.pending(DesignChoice.old(before), supported = true))
		assertFalse(DesignChoice.pending(DesignChoice.liquid(before, before), supported = true))
	}

	@Test
	fun keepOld_changesNothingVisibleAndKeepsLiquidBar() {
		val before = settings { megaGlassEverywhere = true; megaGlassOpacity = 70 }
		val old = DesignChoice.old(before)
		assertTrue(old.megaLiquidGlass)
		assertEquals(before, old.toBuilder().clearMegaDesignAsked().clearMegaDesignBefore().clearMegaLiquidEverywhere().build())
	}

	@Test
	fun tryLiquidAndBack_restoresExactlyTheOldDesign() {
		val before = settings { megaGlassEverywhere = true; megaGlassBlur = false; megaLiquidGlass = false }
		val liquid = DesignChoice.liquid(before, DesignChoice.old(before))
		assertTrue(liquid.megaLiquidGlass && liquid.megaLiquidEverywhere && liquid.megaGlassBlur)
		assertFalse(liquid.megaGlassEverywhere)

		val back = DesignChoice.old(liquid)
		assertFalse(back.megaLiquidGlass || back.megaLiquidEverywhere || back.megaGlassBlur)
		assertTrue(back.megaGlassEverywhere)
	}

	@Test
	fun backWithoutSavedDesign_keepsLiquidBar() {
		val back = DesignChoice.old(settings { megaLiquidEverywhere = true })
		assertTrue(back.megaLiquidGlass)
		assertFalse(back.megaLiquidEverywhere)
	}

	@Test
	fun barSwitchedOffBy360_comesBackOnlyOnce() {
		val from360 = settings { megaDesignAsked = true; megaLiquidGlass = false }
		assertTrue(DesignChoice.needsBarRepair(from360))
		val repaired = from360.toBuilder().also(DesignChoice::repairBar).build()
		assertTrue(repaired.megaLiquidGlass)
		// danach selbst ausgeschaltet: bleibt aus
		assertFalse(DesignChoice.needsBarRepair(repaired.toBuilder().setMegaLiquidGlass(false).build()))
		assertFalse(DesignChoice.needsBarRepair(settings()))
		assertFalse(DesignChoice.needsBarRepair(DesignChoice.old(settings { megaLiquidGlass = false })))
	}
}
