package com.sapuseven.untis.core.domain.assistant

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Versteht deutsche Zeitangaben, wie sie das Modell aus dem Satz übernimmt:
 * „morgen“, „nächsten Mittwoch“, „nächste Woche Donnerstag“, „19.12.“, „3. März“, „in 2 Wochen“ …
 *
 * Bewusst ohne KI: Das Modell kopiert nur den Wortlaut, gerechnet wird hier.
 */
/** Wortgrenze, die auch Umlaute als Buchstaben zählt (\b tut das in Java nicht) */
internal const val B = """(?:(?<![\p{L}\d])(?=[\p{L}\d])|(?<=[\p{L}\d])(?![\p{L}\d]))"""

object GermanDates {
	private val WEEKDAYS = listOf(
		"montag" to DayOfWeek.MONDAY, "dienstag" to DayOfWeek.TUESDAY, "mittwoch" to DayOfWeek.WEDNESDAY,
		"donnerstag" to DayOfWeek.THURSDAY, "freitag" to DayOfWeek.FRIDAY, "samstag" to DayOfWeek.SATURDAY,
		"sonnabend" to DayOfWeek.SATURDAY, "sonntag" to DayOfWeek.SUNDAY,
	)
	private val WEEKDAY_SHORT = mapOf(
		"mo" to DayOfWeek.MONDAY, "di" to DayOfWeek.TUESDAY, "mi" to DayOfWeek.WEDNESDAY,
		"do" to DayOfWeek.THURSDAY, "fr" to DayOfWeek.FRIDAY, "sa" to DayOfWeek.SATURDAY,
	)
	private val MONTHS = listOf(
		"januar", "februar", "märz", "april", "mai", "juni", "juli", "august", "september", "oktober", "november", "dezember"
	)
	private val MONTH_SHORT = listOf("jan", "feb", "mär", "apr", "mai", "jun", "jul", "aug", "sep", "okt", "nov", "dez")
	private val NUMBER_WORDS = mapOf(
		"einem" to 1, "einer" to 1, "einen" to 1, "ein" to 1, "eins" to 1, "zwei" to 2, "drei" to 3, "vier" to 4,
		"fünf" to 5, "sechs" to 6, "sieben" to 7, "acht" to 8, "neun" to 9, "zehn" to 10, "elf" to 11, "zwölf" to 12,
	)

	private val NUMERIC_DATE = Regex("""(\d{1,2})\.\s*(\d{1,2})\.?(?:\s*(\d{2,4}))?""")
	private val NAMED_DATE = Regex("""(\d{1,2})\.?\s*([a-zä]{3,})\.?(?:\s*(\d{4}))?""")
	private val IN_DAYS = Regex("""in\s+(\S+)\s+(tag|tagen|woche|wochen|monat|monaten)${B}""")
	private val NEXT_N = Regex("""(?:nächsten|kommenden|folgenden)\s+(\S+)\s+(tage|wochen)${B}""")

	private fun norm(text: String) = text.lowercase()
		.replace("ae", "ä").replace("oe", "ö").replace("ue", "ü")
		.replace(Regex("""[,;!?()]"""), " ").replace(Regex("""\s+"""), " ").trim()

	private fun number(word: String): Int? = word.toIntOrNull() ?: NUMBER_WORDS[word]

	private fun mondayOf(date: LocalDate) = date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

	private fun weekday(text: String): DayOfWeek? {
		WEEKDAYS.firstOrNull { (name, _) -> Regex("""${B}$name""").containsMatchIn(text) }?.let { return it.second }
		return Regex("""${B}(mo|di|mi|do|fr|sa)${B}\.?""").find(text)?.let { WEEKDAY_SHORT[it.groupValues[1]] }
	}

	/** Wochen-Verschiebung aus „nächste Woche“, „übernächste Woche“, „letzte Woche“; null = keine Angabe */
	private fun weekShift(text: String): Int? = when {
		Regex("""übernächste[nrm]?\s+woche""").containsMatchIn(text) -> 2
		Regex("""(nächste[nrm]?|kommende[nrm]?|folgende[nrm]?)\s+woche""").containsMatchIn(text) -> 1
		Regex("""(diese[nrm]?|der)\s+woche""").containsMatchIn(text) -> 0
		Regex("""(letzte[nrm]?|vergangene[nrm]?|vorige[nrm]?)\s+woche""").containsMatchIn(text) -> -1
		else -> null
	}

	/**
	 * Ein einzelner Tag.
	 * @param preferPast bei „Montag“ ohne Zusatz den letzten statt den nächsten Montag nehmen (z. B. für Noten)
	 */
	fun parseDay(input: String?, today: LocalDate, preferPast: Boolean = false): LocalDate? {
		if (input.isNullOrBlank()) return null
		val text = norm(input)

		when {
			Regex("""${B}vorgestern${B}""").containsMatchIn(text) -> return today.minus(2, DateTimeUnit.DAY)
			Regex("""${B}gestern${B}""").containsMatchIn(text) -> return today.minus(1, DateTimeUnit.DAY)
			Regex("""${B}übermorgen${B}""").containsMatchIn(text) -> return today.plus(2, DateTimeUnit.DAY)
			Regex("""${B}morgen${B}""").containsMatchIn(text) && !text.contains("morgens") -> return today.plus(1, DateTimeUnit.DAY)
			Regex("""${B}heute${B}""").containsMatchIn(text) -> return today
		}

		NUMERIC_DATE.find(text)?.let { m ->
			val day = m.groupValues[1].toInt()
			val month = m.groupValues[2].toInt()
			val year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
			dateOrNull(day, month, year, today, preferPast)?.let { return it }
		}
		NAMED_DATE.findAll(text).forEach { m ->
			val word = m.groupValues[2]
			val month = MONTHS.indexOfFirst { word.startsWith(it) }.takeIf { it >= 0 }
				?: MONTH_SHORT.indexOfFirst { word.startsWith(it) }.takeIf { it >= 0 }
			if (month != null) {
				val year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()
				dateOrNull(m.groupValues[1].toInt(), month + 1, year, today, preferPast)?.let { return it }
			}
		}

		IN_DAYS.find(text)?.let { m ->
			val n = number(m.groupValues[1]) ?: return@let
			return when {
				m.groupValues[2].startsWith("tag") -> today.plus(n, DateTimeUnit.DAY)
				m.groupValues[2].startsWith("woche") -> today.plus(n * 7, DateTimeUnit.DAY)
				else -> today.plus(n, DateTimeUnit.MONTH)
			}
		}

		val day = weekday(text)
		val shift = weekShift(text)
		if (day != null) {
			if (shift != null) return mondayOf(today).plus(shift * 7 + day.isoDayNumber - 1, DateTimeUnit.DAY)
			val ahead = (day.isoDayNumber - today.dayOfWeek.isoDayNumber + 7) % 7
			val explicitNext = Regex("""(nächste[nrm]?|kommende[nrm]?)\s""").containsMatchIn(text)
			val explicitLast = Regex("""(letzte[nrm]?|vergangene[nrm]?|vorige[nrm]?)\s""").containsMatchIn(text)
			return when {
				explicitLast -> today.minus(if (ahead == 0) 7 else 7 - ahead, DateTimeUnit.DAY)
				explicitNext -> today.plus(if (ahead == 0) 7 else ahead, DateTimeUnit.DAY)
				preferPast -> today.minus((7 - ahead) % 7, DateTimeUnit.DAY)
				else -> today.plus(ahead, DateTimeUnit.DAY)
			}
		}
		// „nächste Woche“ ohne Tag: Montag der Woche
		if (shift != null) return mondayOf(today).plus(shift * 7, DateTimeUnit.DAY).let { if (shift == 0) today else it }
		return null
	}

	/** Ein Zeitraum, z. B. „diese Woche“, „nächste Woche“, „bis Freitag“, „morgen“ */
	fun parseRange(input: String?, today: LocalDate): ClosedRange<LocalDate>? {
		if (input.isNullOrBlank()) return null
		val text = norm(input)
		val monday = mondayOf(today)

		NEXT_N.find(text)?.let { m ->
			val n = number(m.groupValues[1]) ?: return@let
			val days = if (m.groupValues[2] == "tage") n else n * 7
			return today..today.plus(days, DateTimeUnit.DAY)
		}
		if (Regex("""${B}bis${B}""").containsMatchIn(text)) {
			parseDay(text.substringAfter("bis"), today)?.let { end -> return today..maxOf(today, end) }
		}
		when {
			Regex("""(diese[nrms]?|kommende[nrms]?)\s+wochenende""").containsMatchIn(text) || text == "wochenende" -> {
				val saturday = monday.plus(5, DateTimeUnit.DAY)
				return maxOf(today, saturday)..monday.plus(6, DateTimeUnit.DAY)
			}
			Regex("""(diese[nrm]?|der)\s+monat""").containsMatchIn(text) -> {
				val first = LocalDate(today.year, today.month, 1)
				return today..first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
			}
			Regex("""(nächste[nrm]?|kommende[nrm]?)\s+monat""").containsMatchIn(text) -> {
				val first = LocalDate(today.year, today.month, 1).plus(1, DateTimeUnit.MONTH)
				return first..first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
			}
		}
		val shift = weekShift(text)
		if (shift != null && weekday(text) == null) {
			val start = monday.plus(shift * 7, DateTimeUnit.DAY)
			return maxOf(start, if (shift >= 0) today else start)..start.plus(6, DateTimeUnit.DAY)
		}
		return parseDay(text, today)?.let { it..it }
	}

	/** Ohne Jahr: das Jahr, das am nächsten an heute liegt (in Zukunft oder – für Noten – Vergangenheit) */
	private fun dateOrNull(day: Int, month: Int, year: Int?, today: LocalDate, preferPast: Boolean): LocalDate? {
		if (year != null) return runCatching { LocalDate(year, month, day) }.getOrNull()
		val candidates = listOf(today.year - 1, today.year, today.year + 1)
			.mapNotNull { runCatching { LocalDate(it, month, day) }.getOrNull() }
		return if (preferPast) candidates.filter { it <= today }.maxOrNull() ?: candidates.minByOrNull { distance(it, today) }
		else candidates.filter { distance(it, today) <= 200 || it >= today }.minByOrNull {
			// knapp vergangene Tage (bis 2 Wochen) bleiben in diesem Jahr, sonst das nächste Mal
			if (it < today && distance(it, today) > 14) Int.MAX_VALUE else distance(it, today)
		}
	}

	private fun distance(a: LocalDate, b: LocalDate): Int = kotlin.math.abs(a.toEpochDays() - b.toEpochDays()).toInt()

	/** „5./6.“, „5. Stunde“, „in der fünften“ → 5 (und 6) */
	fun parsePeriods(input: String?): IntRange? {
		if (input.isNullOrBlank()) return null
		val text = norm(input)
		val numbers = Regex("""\d{1,2}""").findAll(text).map { it.value.toInt() }.toList()
			.ifEmpty {
				val ordinals = listOf("ersten", "zweiten", "dritten", "vierten", "fünften", "sechsten", "siebten", "achten", "neunten", "zehnten", "elften", "zwölften")
				ordinals.withIndex().filter { (_, w) -> text.contains(w.dropLast(1)) }.map { it.index + 1 }
			}
		if (numbers.isEmpty()) return null
		val first = numbers.first()
		val last = numbers.getOrNull(1)?.takeIf { it >= first && it - first <= 4 } ?: first
		return first..last
	}
}
