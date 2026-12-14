package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.model.region.GermanState

/**
 * Erkennt das Bundesland einer Schule aus ihrer Adresse (MEGA Untis):
 * zuerst die Postleitzahl, dann ein Landesname, dann ein bekannter Ort.
 * Schulen in Österreich, der Schweiz oder Italien ergeben `null`.
 */
object GermanStateDetector {
	private val plzStarts: IntArray = GermanStateData.PLZ_STARTS.map { it.take(5).toInt() }.toIntArray()
	private val plzStates: Array<GermanState> = GermanStateData.PLZ_STARTS.map { GermanState.fromCode(it.drop(5))!! }.toTypedArray()
	private val towns: Map<String, GermanState> by lazy {
		GermanStateData.TOWNS.associate { entry ->
			val (name, code) = entry.split('|')
			name.lowercase() to GermanState.fromCode(code)!!
		}
	}

	private val foreignHints = listOf("österreich", "austria", "schweiz", "switzerland", "suisse", "svizzera", "italia", "italien", "südtirol", "alto adige", "liechtenstein", "luxemburg")

	private val stateNames: List<Pair<String, GermanState>> = listOf(
		"baden-württemberg" to GermanState.BW, "baden-wuerttemberg" to GermanState.BW,
		"bayern" to GermanState.BY, "bavaria" to GermanState.BY,
		"brandenburg" to GermanState.BB,
		"mecklenburg-vorpommern" to GermanState.MV, "mecklenburg" to GermanState.MV,
		"niedersachsen" to GermanState.NI,
		"nordrhein-westfalen" to GermanState.NW, "nrw" to GermanState.NW,
		"rheinland-pfalz" to GermanState.RP,
		"saarland" to GermanState.SL,
		"sachsen-anhalt" to GermanState.ST,
		"schleswig-holstein" to GermanState.SH,
		"thüringen" to GermanState.TH, "thueringen" to GermanState.TH,
		"hessen" to GermanState.HE,
		"hamburg" to GermanState.HH,
		"bremen" to GermanState.HB, "bremerhaven" to GermanState.HB,
		"berlin" to GermanState.BE,
		"sachsen" to GermanState.SN,
	)

	private val plzRegex = Regex("""(?<![\d])(\d{5})(?![\d])""")

	fun detect(vararg texts: String?): GermanState? {
		val text = texts.filterNotNull().joinToString(" ").trim()
		if (text.isEmpty()) return null
		val lower = text.lowercase()
		if (foreignHints.any { lower.contains(it) }) return null

		plzRegex.findAll(text).forEach { match -> fromPlz(match.groupValues[1].toInt())?.let { return it } }

		// Landesnamen als ganzes Wort (längere zuerst: „Sachsen-Anhalt“ vor „Sachsen“)
		stateNames.sortedByDescending { it.first.length }.forEach { (name, state) ->
			if (Regex("""(?<![\p{L}-])${Regex.escape(name)}(?![\p{L}-])""").containsMatchIn(lower)) return state
		}

		// Ortsnamen als ganzes Wort, der längste Treffer gewinnt
		return towns.entries
			.filter { (name, _) -> name.length >= 3 && Regex("""(?<!\p{L})${Regex.escape(name)}(?!\p{L})""").containsMatchIn(lower) }
			.maxByOrNull { it.key.length }?.value
	}

	/** Bundesland zu einer Postleitzahl (Bereiche aus den GeoNames-Daten) */
	fun fromPlz(plz: Int): GermanState? {
		if (plz < 1000 || plz > 99999) return null
		var index = plzStarts.binarySearch(plz)
		if (index < 0) index = -index - 2
		return if (index in plzStates.indices) plzStates[index] else null
	}
}
