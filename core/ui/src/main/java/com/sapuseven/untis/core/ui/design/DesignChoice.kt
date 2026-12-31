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

	// Bits in megaDesignBefore (2, 4 und 16 stammen aus Test-Versionen und bedeuten nichts mehr)
	private const val SAVED = 1
	private const val GLASS_EVERYWHERE = 8
	private const val BAR_SWITCHED_ON = 32

	/** Wer die App ganz neu installiert, hat kein altes Design: dann nie ungefragt zeigen */
	fun freshInstall(context: Context): Boolean {
		val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
		if (!prefs.contains(KEY_FRESH)) prefs.edit { putBoolean(KEY_FRESH, Changelog.isFreshInstall(context)) }
		return prefs.getBoolean(KEY_FRESH, false)
	}

	/**
	 * Die Leiste unten ist bei allen von selbst aus Liquid Glass: Jedes Profil bekommt sie genau einmal
	 * eingeschaltet. Danach ändert nur noch der Schalter in den Einstellungen etwas daran.
	 */
	fun needsLiquidBar(settings: UserSettings, supported: Boolean = megaLiquidSupported): Boolean =
		supported && settings.megaDesignBefore and BAR_SWITCHED_ON == 0

	fun switchOnLiquidBar(settings: UserSettings.Builder) {
		settings.megaLiquidGlass = true
		settings.megaGlassBlur = true // ohne sie gibt es kein Liquid Glass
		settings.megaDesignBefore = settings.megaDesignBefore or BAR_SWITCHED_ON
	}

	/** Soll das Fenster für dieses Profil erscheinen? (erst mit eingeschalteter Leiste, damit die Vorschau stimmt) */
	fun pending(settings: UserSettings, supported: Boolean = megaLiquidSupported): Boolean =
		supported && !settings.megaDesignAsked && !settings.megaLiquidEverywhere && !needsLiquidBar(settings, supported)

	/** Einstellungen mit Liquid Glass in der ganzen App; das bisherige Design wird für später gemerkt */
	fun liquid(settings: UserSettings, old: UserSettings): UserSettings = settings.toBuilder().apply {
		megaDesignBefore = SAVED or BAR_SWITCHED_ON or (if (old.megaGlassEverywhere) GLASS_EVERYWHERE else 0)
		megaLiquidGlass = true
		megaLiquidEverywhere = true
		megaGlassBlur = true
		megaGlassEverywhere = false
		megaDesignAsked = true
	}.build()

	/** Einstellungen mit dem alten Design (gemerkt oder das jetzige). Die Leiste unten wird dabei nie verändert. */
	fun old(settings: UserSettings): UserSettings = settings.toBuilder().apply {
		val saved = settings.megaDesignBefore
		if (settings.megaLiquidEverywhere && saved and SAVED != 0) megaGlassEverywhere = saved and GLASS_EVERYWHERE != 0
		megaLiquidEverywhere = false
		megaDesignAsked = true
	}.build()

	/** Welches von beiden ist gerade an? */
	fun isLiquid(settings: UserSettings): Boolean = liquidEverywhereOn(settings)
}
