package com.sapuseven.untis.core.ui.utils

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * MEGA Untis: Sprache der App.
 *
 * Standard ist „automatisch“ – dann folgt die App der Sprache des Handys.
 * Ab Android 13 übernimmt das System die Einstellung (sie erscheint auch in den
 * App-Einstellungen des Handys), davor wird die Sprache beim Start der Activity gesetzt.
 */
object AppLanguage {
	/** Leerer Wert = Gerätesprache */
	const val SYSTEM = ""

	/** Angebotene Sprachen (Sprach-Tag zu Name in der jeweiligen Sprache) */
	val available: List<Pair<String, String>> = listOf(
		"de" to "Deutsch",
		"en" to "English",
		"es" to "Español",
		"eu" to "Euskara",
		"fr" to "Français",
		"hr" to "Hrvatski",
		"hu" to "Magyar",
		"nl" to "Nederlands",
		"nb" to "Norsk bokmål",
		"pl" to "Polski",
		"tr" to "Türkçe",
		"ru" to "Русский",
		"zh-CN" to "中文（简体）",
	)

	private const val PREFS = "mega_app_language"
	private const val KEY = "tag"

	/** Aktuell gewählte Sprache ("" = automatisch) */
	fun current(context: Context): String {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
			if (locales == null || locales.isEmpty) return SYSTEM
			val locale = locales[0]
			return available.firstOrNull { (tag, _) -> Locale.forLanguageTag(tag).language == locale.language }?.first
				?: locale.toLanguageTag()
		}
		return stored(context)
	}

	/** Sprache setzen und die Oberfläche neu aufbauen */
	fun set(activity: Activity, tag: String) {
		activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			// Das System baut die App danach selbst neu auf
			activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
				if (tag == SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
		} else {
			activity.recreate()
		}
	}

	/** Für Android 12 und älter: Sprache in den Context der Activity einsetzen */
	fun wrap(base: Context): Context {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
		val tag = stored(base)
		if (tag == SYSTEM) return base
		val locale = Locale.forLanguageTag(tag)
		Locale.setDefault(locale)
		val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
		return base.createConfigurationContext(config)
	}

	/**
	 * Context in der gewählten App-Sprache für Texte außerhalb einer Activity
	 * (Benachrichtigungen, Hintergrund-Aufgaben). Ab Android 13 macht das schon das System.
	 */
	fun localized(context: Context): Context {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
		val tag = stored(context)
		if (tag == SYSTEM) return context
		val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
		return context.createConfigurationContext(config)
	}

	private fun stored(context: Context): String =
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM
}
