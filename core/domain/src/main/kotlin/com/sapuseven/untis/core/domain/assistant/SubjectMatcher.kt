package com.sapuseven.untis.core.domain.assistant

/** Ein eigenes Fach aus dem Stundenplan */
data class SubjectRef(val short: String, val long: String) {
	val name: String get() = long.ifBlank { short }
}

/**
 * Findet zu einem gesprochenen Fachnamen („Mathe“, „Reli“, „Politik und Wirtschaft“) das passende
 * eigene Fach aus dem Stundenplan. Gibt null zurück, wenn nichts sicher genug passt – dann fragt
 * die Bestätigungskarte nach.
 */
object SubjectMatcher {
	/** Umgangssprache → Wortanfang des offiziellen Namens */
	private val SYNONYMS = mapOf(
		"mathe" to listOf("mathematik"), "matte" to listOf("mathematik"),
		"reli" to listOf("religion", "evangelisch", "katholisch"), "religion" to listOf("religion", "evangelisch", "katholisch"),
		"bio" to listOf("biologie"), "info" to listOf("informatik"), "chemie" to listOf("chemie"),
		"geo" to listOf("geographie", "geografie", "erdkunde"), "erdkunde" to listOf("erdkunde", "geographie", "geografie"),
		"powi" to listOf("politik und wirtschaft", "politik"), "politik" to listOf("politik", "sozialkunde", "gemeinschaftskunde"),
		"sowi" to listOf("sozialwissenschaft", "sozialkunde"), "gemeinschaftskunde" to listOf("gemeinschaftskunde", "politik"),
		"wirtschaft" to listOf("wirtschaft", "politik und wirtschaft"),
		"franze" to listOf("französisch"), "franz" to listOf("französisch"), "französisch" to listOf("französisch"),
		"englisch" to listOf("englisch"), "deutsch" to listOf("deutsch"), "latein" to listOf("latein"),
		"spanisch" to listOf("spanisch"), "geschichte" to listOf("geschichte"), "gesch" to listOf("geschichte"),
		"physik" to listOf("physik"), "kunst" to listOf("kunst", "bildende kunst"), "musik" to listOf("musik"),
		"sport" to listOf("sport"), "ethik" to listOf("ethik", "werte und normen", "philosophie"),
		"philo" to listOf("philosophie"), "nawi" to listOf("naturwissenschaft"), "darstellendes spiel" to listOf("darstellendes spiel"),
		"ds" to listOf("darstellendes spiel"), "werken" to listOf("werken", "technik"), "technik" to listOf("technik"),
	)

	private fun norm(s: String) = s.lowercase()
		.replace("ae", "ä").replace("oe", "ö").replace("ue", "ü")
		.replace(Regex("""[^a-zäöüß0-9 ]"""), " ").replace(Regex("""\s+"""), " ").trim()

	private fun compact(s: String) = norm(s).replace(" ", "")

	fun match(spoken: String?, subjects: List<SubjectRef>): SubjectRef? {
		if (spoken.isNullOrBlank() || subjects.isEmpty()) return null
		val said = norm(spoken).removePrefix("in ").removePrefix("im ").removePrefix("fach ").trim()
		if (said.isEmpty()) return null
		val scored = subjects.map { it to score(said, it) }
		val best = scored.maxByOrNull { it.second } ?: return null
		return best.first.takeIf { best.second >= 50 }
	}

	private fun score(said: String, subject: SubjectRef): Int {
		val short = norm(subject.short)
		val long = norm(subject.long)
		val saidCompact = said.replace(" ", "")
		if (saidCompact == short.replace(" ", "") || (long.isNotEmpty() && said == long)) return 100
		val expansions = SYNONYMS.entries.filter { (k, _) -> said == k || said.startsWith("$k ") }.flatMap { it.value }
		if (long.isNotEmpty() && expansions.any { long.startsWith(it) }) return 95
		if (long.isNotEmpty() && said.length >= 3 && long.startsWith(said)) return 85
		// „Politik und Wirtschaft“ → „PoWi“ (je Wort zwei Buchstaben)
		val words = said.split(' ').filter { it.length > 3 || it !in setOf("und", "der", "die", "das") }
		if (words.size >= 2 && words.joinToString("") { it.take(2) } == compact(subject.short)) return 85
		if (long.isNotEmpty() && said.length >= 4 && long.contains(said)) return 70
		if (long.isNotEmpty() && said.length >= 3 && said.startsWith(long)) return 70
		if (short.length >= 2 && saidCompact.startsWith(short.replace(" ", "")) && short.length * 2 >= saidCompact.length) return 60
		if (long.isNotEmpty() && similarity(said, long) >= 0.75) return 55
		return 0
	}

	/** Ähnlichkeit 0..1 (Levenshtein), für Tippfehler aus der Spracheingabe */
	internal fun similarity(a: String, b: String): Double {
		if (a.isEmpty() || b.isEmpty()) return 0.0
		val prev = IntArray(b.length + 1) { it }
		val cur = IntArray(b.length + 1)
		for (i in 1..a.length) {
			cur[0] = i
			for (j in 1..b.length) {
				val cost = if (a[i - 1] == b[j - 1]) 0 else 1
				cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
			}
			cur.copyInto(prev)
		}
		return 1.0 - prev[b.length].toDouble() / maxOf(a.length, b.length)
	}
}
