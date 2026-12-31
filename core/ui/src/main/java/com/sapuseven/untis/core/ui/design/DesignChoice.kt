package com.sapuseven.untis.core.ui.design

import android.content.Context
import androidx.core.content.edit
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.changelog.Changelog
import com.sapuseven.untis.core.ui.mega.liquidEverywhereOn
import com.sapuseven.untis.core.ui.mega.megaLiquidSupported

/**
 * MEGA Untis: Auswahl „Liquid Glass testen“ oder „Altes Design behalten“ (einmal je Profil nach einem Update,
 * jederzeit wieder unter Einstellungen → Design → Glas-Optik).
 */
object DesignChoice {
	private const val PREFS = "mega_design_choice"
	private const val KEY_FRESH = "fresh_install"

	private const val SAVED = 1
	private const val BAR = 2
	private const val BLUR = 4
	private const val GLASS_EVERYWHERE = 8

	/** Gespeichert ab 3.6.1: Das alte Design lässt die Liquid-Glass-Leiste an */
	private const val BAR_KEPT = 16

	/** Wer die App ganz neu installiert, hat kein altes Design: dann nie ungefragt zeigen */
	fun freshInstall(context: Context): Boolean {
		val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
		if (!prefs.contains(KEY_FRESH)) prefs.edit { putBoolean(KEY_FRESH, Changelog.isFreshInstall(context)) }
		return prefs.getBoolean(KEY_FRESH, false)
	}

	/** Soll das Fenster für dieses Profil erscheinen? */
	fun pending(settings: UserSettings, supported: Boolean = megaLiquidSupported): Boolean =
		supported && !settings.megaDesignAsked && !settings.megaLiquidEverywhere

	/** Einstellungen mit Liquid Glass in der ganzen App; das bisherige Design wird für später gemerkt */
	fun liquid(settings: UserSettings, old: UserSettings): UserSettings = settings.toBuilder().apply {
		megaDesignBefore = SAVED or BAR_KEPT or
			(if (old.megaLiquidGlass) BAR else 0) or
			(if (old.megaGlassBlur) BLUR else 0) or
			(if (old.megaGlassEverywhere) GLASS_EVERYWHERE else 0)
		megaLiquidGlass = true
		megaLiquidEverywhere = true
		megaGlassBlur = true
		megaGlassEverywhere = false
		megaDesignAsked = true
	}.build()

	/**
	 * Einstellungen mit dem alten Design: das gemerkte, sonst das jetzige ohne Liquid Glass in der ganzen App.
	 * Die Leiste unten bleibt dabei aus Liquid Glass, außer man hat sie selbst ausgeschaltet.
	 */
	fun old(settings: UserSettings): UserSettings = settings.toBuilder().apply {
		val saved = settings.megaDesignBefore
		if (settings.megaLiquidEverywhere && saved and SAVED != 0) {
			megaLiquidGlass = saved and BAR != 0 || saved and BAR_KEPT == 0
			megaGlassBlur = saved and BLUR != 0
			megaGlassEverywhere = saved and GLASS_EVERYWHERE != 0
		}
		megaLiquidEverywhere = false
		megaDesignBefore = saved or BAR_KEPT
		megaDesignAsked = true
	}.build()

	/** 3.6.0 (Test) hat mit dem alten Design auch die Liquid-Glass-Leiste ausgeschaltet: einmal wieder einschalten */
	fun needsBarRepair(settings: UserSettings): Boolean =
		settings.megaDesignAsked && settings.megaDesignBefore and BAR_KEPT == 0

	fun repairBar(settings: UserSettings.Builder) {
		settings.megaLiquidGlass = true
		settings.megaDesignBefore = (settings.megaDesignBefore or BAR_KEPT).let { if (it and SAVED != 0) it or BAR else it }
	}

	/** Welches von beiden ist gerade an? */
	fun isLiquid(settings: UserSettings): Boolean = liquidEverywhereOn(settings)
}
