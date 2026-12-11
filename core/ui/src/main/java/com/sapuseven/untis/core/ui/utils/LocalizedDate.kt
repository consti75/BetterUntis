package com.sapuseven.untis.core.ui.utils

import android.text.format.DateFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * MEGA Untis: Datumsformat passend zur Sprache.
 *
 * Statt eines festen deutschen Musters wie „EEEE, d. MMMM“ wird ein Skelett angegeben
 * (z. B. "EEEEdMMMM"); Android baut daraus die übliche Schreibweise der Sprache:
 * „Montag, 3. März“, „Monday, March 3“, „lundi 3 mars“ …
 */
object LocalizedDate {
	private val cache = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

	fun formatter(skeleton: String, locale: Locale = Locale.getDefault()): DateTimeFormatter =
		cache.getOrPut(locale to skeleton) {
			val pattern = runCatching { DateFormat.getBestDateTimePattern(locale, skeleton) }.getOrNull() ?: skeleton
			DateTimeFormatter.ofPattern(pattern, locale)
		}
}
