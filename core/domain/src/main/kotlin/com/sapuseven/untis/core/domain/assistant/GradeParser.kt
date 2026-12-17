package com.sapuseven.untis.core.domain.assistant

import com.sapuseven.untis.core.model.grades.GradeType

/** Versteht Noten und Prüfungsarten in Worten: „2+“, „eine Drei minus“, „13 Punkte“, „Klassenarbeit“ */
object GradeParser {
	private val WORDS = mapOf(
		"eins" to 1, "einser" to 1, "zwei" to 2, "zweier" to 2, "drei" to 3, "dreier" to 3,
		"vier" to 4, "vierer" to 4, "fünf" to 5, "fünfer" to 5, "sechs" to 6, "sechser" to 6,
	)

	/** Note als Zahl wie in der App (1.75 = „2+“); Punkte (0–15) werden umgerechnet. null = unklar */
	fun parseValue(input: String?): Double? {
		if (input.isNullOrBlank()) return null
		val text = input.lowercase().replace("ue", "ü").trim()
		val points = Regex("""(\d{1,2})\s*(?:punkte?|pkt|np)${B}""").find(text)?.groupValues?.get(1)?.toIntOrNull()
		if (points != null && points in 0..15) return fromPoints(points)

		Regex("""([1-6])\s*[,.]\s*(\d{1,2})""").find(text)?.let { m ->
			val v = "${m.groupValues[1]}.${m.groupValues[2]}".toDouble()
			if (v in 1.0..6.0) return v
		}
		val match = Regex("""(?<![\d,.])([1-6])(?![\d,.])\s*([+\-–]|plus|minus)?""").find(text)
		val (whole, sign) = if (match != null) match.groupValues[1].toInt() to match.groupValues[2]
		else {
			val word = WORDS.entries.firstOrNull { Regex("""${B}${it.key}${B}""").containsMatchIn(text) } ?: return null
			val after = text.substringAfter(word.key)
			word.value to when {
				after.trimStart().startsWith("plus") || after.trimStart().startsWith("+") -> "+"
				after.trimStart().startsWith("minus") || after.trimStart().startsWith("-") -> "-"
				else -> ""
			}
		}
		val tendency = when (sign) {
			"+", "plus" -> -0.25
			"-", "–", "minus" -> 0.25
			else -> 0.0
		}
		// Die App kennt Noten von 1 bis 6 („1+“ gibt es dort nicht)
		return (whole + tendency).coerceIn(1.0, 6.0)
	}

	/** 15/14/13 Punkte = 1+/1/1-, … 0 Punkte = 6 */
	fun fromPoints(points: Int): Double {
		if (points <= 0) return 6.0
		val whole = (18 - points) / 3
		val step = (18 - points) % 3
		return (whole + (step - 1) * 0.25).coerceAtLeast(1.0)
	}

	fun parseType(input: String?, default: GradeType): GradeType {
		if (input.isNullOrBlank()) return default
		val t = input.lowercase()
		return when {
			listOf("vokabel", "vokabeltest", "vokabeln").any { t.contains(it) } -> GradeType.VOCAB
			listOf("klassenarbeit", "klausur", "schulaufgabe", "arbeit", "lk", "lernkontrolle").any { t.contains(it) } -> GradeType.WRITTEN
			listOf("test", "kurztest", "ex", "stegreif", "hü", "hausaufgabenüberprüfung", "abfrage").any { Regex("""${B}$it""").containsMatchIn(t) } -> GradeType.SHORT_TEST
			listOf("referat", "präsentation", "vortrag", "gfs", "plakat").any { t.contains(it) } -> GradeType.PRESENTATION
			listOf("mündlich", "mitarbeit", "epochal", "sonstige mitarbeit").any { t.contains(it) } -> GradeType.ORAL
			else -> default
		}
	}
}
