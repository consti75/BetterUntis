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

	/** Erste Version, in der die Leiste unten von selbst aus Liquid Glass war */
	private const val FIRST_LIQUID_VERSION = "3.2.0"

	private const val SAVED = 1
	private const val BAR = 2
	private const val BLUR = 4
	private const val GLASS_EVERYWHERE = 8

	/** Wer die App ganz neu installiert, hat kein altes Design: dann nie ungefragt zeigen */
	fun freshInstall(context: Context): Boolean {
		val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
		if (!prefs.contains(KEY_FRESH)) prefs.edit { putBoolean(KEY_FRESH, Changelog.isFreshInstall(context)) }
		return prefs.getBoolean(KEY_FRESH, false)
	}

	/** Vor diesem Update gab es noch kein Liquid Glass – muss vor „Was ist neu?“ gefragt werden */
	fun updatedFromBeforeLiquid(context: Context): Boolean = Changelog.lastSeenBefore(context, FIRST_LIQUID_VERSION)

	/** Soll das Fenster für dieses Profil erscheinen? */
	fun pending(settings: UserSettings, supported: Boolean = megaLiquidSupported): Boolean =
		supported && !settings.megaDesignAsked && !settings.megaLiquidEverywhere

	/** Einstellungen mit Liquid Glass in der ganzen App; das bisherige Design wird für später gemerkt */
	fun liquid(settings: UserSettings, old: UserSettings): UserSettings = settings.toBuilder().apply {
		megaDesignBefore = SAVED or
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
	 * Einstellungen mit dem alten Design: das gemerkte, sonst das jetzige ohne Liquid Glass.
	 * [beforeLiquid]: Das Profil kennt Liquid Glass noch gar nicht, auch die Leiste soll also bleiben wie früher.
	 */
	fun old(settings: UserSettings, beforeLiquid: Boolean): UserSettings = settings.toBuilder().apply {
		val saved = settings.megaDesignBefore
		if (settings.megaLiquidEverywhere) {
			if (saved and SAVED != 0) {
				megaLiquidGlass = saved and BAR != 0
				megaGlassBlur = saved and BLUR != 0
				megaGlassEverywhere = saved and GLASS_EVERYWHERE != 0
			} else megaLiquidGlass = false
			megaLiquidEverywhere = false
		} else if (beforeLiquid) megaLiquidGlass = false
		megaDesignAsked = true
	}.build()

	/** Welches von beiden ist gerade an? */
	fun isLiquid(settings: UserSettings): Boolean = liquidEverywhereOn(settings)
}
