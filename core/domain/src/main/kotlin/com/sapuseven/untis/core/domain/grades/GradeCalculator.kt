package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Notenschnitt eines Fachs.
 *
 * @property oral Schnitt der mündlichen Noten (inkl. Vokabeltests, Kurztests, Referate)
 * @property written Schnitt der schriftlichen Noten
 * @property total Gewichteter Gesamtschnitt
 */
data class SubjectAverage(
	val oral: Double?,
	val written: Double?,
	val total: Double?,
	val oralWeight: Int,
	val writtenWeight: Int,
)

object GradeCalculator {
	/** Gewichtung Hauptfach: 50 % schriftlich, 50 % mündlich */
	const val MAIN_WRITTEN_PERCENT = 50

	/** Gewichtung Nebenfach: 30 % schriftlich, 70 % mündlich */
	const val SIDE_WRITTEN_PERCENT = 30

	private val mainSubjectNames = listOf(
		"deutsch", "mathe", "englisch", "französisch", "franzoesisch", "latein", "spanisch",
		"italienisch", "russisch", "griechisch", "chinesisch", "japanisch", "türkisch", "polnisch"
	)
	private val mainSubjectShortNames = setOf(
		"d", "de", "deu", "m", "ma", "mat", "e", "en", "eng", "f", "fr", "frz", "fra", "l", "la", "lat",
		"spa", "it", "ita", "ru", "rus", "gr", "grc"
	)

	/** Schätzt, ob ein Fach ein Hauptfach ist (Deutsch, Mathe, Fremdsprachen) */
	fun guessMainSubject(shortName: String, longName: String): Boolean {
		val long = longName.lowercase()
		if (mainSubjectNames.any { long.contains(it) }) return true
		// Kurznamen wie "E" oder "M5a" – nur den Buchstabenteil vergleichen
		val short = shortName.lowercase().takeWhile { it.isLetter() }
		return short in mainSubjectShortNames
	}

	fun isMainSubject(book: GradeBook, shortName: String, longName: String): Boolean =
		book.mainSubjects[shortName] ?: guessMainSubject(shortName, longName)

	fun average(grades: List<Grade>, mainSubject: Boolean): SubjectAverage {
		val writtenPercent = if (mainSubject) MAIN_WRITTEN_PERCENT else SIDE_WRITTEN_PERCENT
		val oral = grades.filter { !it.type.written }.map { it.value }.averageOrNull()
		val written = grades.filter { it.type.written }.map { it.value }.averageOrNull()
		val total = when {
			oral != null && written != null -> (written * writtenPercent + oral * (100 - writtenPercent)) / 100.0
			else -> written ?: oral
		}
		return SubjectAverage(oral, written, total, 100 - writtenPercent, writtenPercent)
	}

	/**
	 * Voraussichtliche Zeugnisnote: ganze Note, bei genau ,5 beide Noten (z. B. "2–3"),
	 * weil die Lehrkraft dann entscheidet.
	 */
	fun reportGrade(total: Double): String {
		val clamped = total.coerceIn(1.0, 6.0)
		val base = floor(clamped).toInt()
		val fraction = clamped - base
		return when {
			abs(fraction - 0.5) < 0.005 -> "$base–${base + 1}"
			else -> clamped.roundToInt().toString()
		}
	}

	/** Note als Text: 1.75 → "2+", 2.25 → "2-", 3.0 → "3", sonst mit Komma */
	fun format(value: Double): String {
		val whole = value.roundToInt()
		return when {
			abs(value - whole) < 0.001 -> whole.toString()
			abs(value - (whole - 0.25)) < 0.001 -> "$whole+"
			abs(value - (whole + 0.25)) < 0.001 -> "$whole-"
			else -> "%.2f".format(value).replace('.', ',')
		}
	}

	/** Schnitt als Text mit zwei Nachkommastellen, z. B. "2,35" */
	fun formatAverage(value: Double): String = "%.2f".format(value).replace('.', ',')

	private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
}
