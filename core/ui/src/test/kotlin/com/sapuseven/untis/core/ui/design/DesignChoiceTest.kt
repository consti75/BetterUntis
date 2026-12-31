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
		assertFalse(DesignChoice.pending(DesignChoice.old(before, true), supported = true))
		assertFalse(DesignChoice.pending(DesignChoice.liquid(before, before), supported = true))
	}

	@Test
	fun keepOld_fromStable_removesLiquidBar() {
		val old = DesignChoice.old(settings { megaGlassEverywhere = true }, beforeLiquid = true)
		assertFalse(old.megaLiquidGlass)
		assertTrue(old.megaGlassEverywhere)
	}

	@Test
	fun keepOld_fromTestVersion_changesNothingVisible() {
		val before = settings { megaLiquidGlass = true; megaGlassOpacity = 70 }
		assertEquals(before.toBuilder().setMegaDesignAsked(true).build(), DesignChoice.old(before, beforeLiquid = false))
	}

	@Test
	fun tryLiquidAndBack_restoresExactlyTheOldDesign() {
		val before = settings { megaGlassEverywhere = true; megaGlassBlur = false }
		val old = DesignChoice.old(before, beforeLiquid = true)
		val liquid = DesignChoice.liquid(before, old)
		assertTrue(liquid.megaLiquidGlass && liquid.megaLiquidEverywhere && liquid.megaGlassBlur)
		assertFalse(liquid.megaGlassEverywhere)

		val back = DesignChoice.old(liquid, beforeLiquid = false)
		assertFalse(back.megaLiquidGlass || back.megaLiquidEverywhere || back.megaGlassBlur)
		assertTrue(back.megaGlassEverywhere)
	}

	@Test
	fun backWithoutSavedDesign_turnsLiquidOff() {
		val back = DesignChoice.old(settings { megaLiquidEverywhere = true }, beforeLiquid = false)
		assertFalse(back.megaLiquidGlass || back.megaLiquidEverywhere)
	}
}
