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

	/** Note als Text: 1.75 → "2+", 2.25 → "2-", 3.0 → "3", 2.5 → "2–3" (zwischen), sonst mit Komma */
	fun format(value: Double): String {
		val whole = value.roundToInt()
		val base = floor(value).toInt()
		return when {
			abs(value - whole) < 0.001 -> whole.toString()
			abs(value - (whole - 0.25)) < 0.001 -> "$whole+"
			abs(value - (whole + 0.25)) < 0.001 -> "$whole-"
			abs(value - (base + 0.5)) < 0.001 -> "$base–${base + 1}"
			else -> "%.2f".format(value).replace('.', ',')
		}
	}

	/** Schnitt als Text mit zwei Nachkommastellen, z. B. "2,35" */
	fun formatAverage(value: Double): String = "%.2f".format(value).replace('.', ',')

	/** Mögliche Einzelnoten von 1 bis 6 in Schritten von +/- (1, 1-, 2+, 2, 2-, …) */
	val gradeSteps: List<Double> = (4..24).map { it / 4.0 }.filterNot { abs(it % 1.0 - 0.5) < 0.001 }

	/** Gesamtschnitt, wenn noch eine Note [value] der Art „schriftlich“ ([written]) dazukommt */
	fun averageWith(grades: List<Grade>, mainSubject: Boolean, written: Boolean, value: Double, mix: YearMix? = null): Double {
		val type = if (written) com.sapuseven.untis.core.model.grades.GradeType.WRITTEN else com.sapuseven.untis.core.model.grades.GradeType.ORAL
		val extra = Grade(id = -1, subject = "", type = type, value = value, date = kotlinx.datetime.LocalDate(2000, 1, 1))
		val half = average(grades + extra, mainSubject).total ?: value
		return mix?.apply(half) ?: half
	}

	/** Gesamtschnitt, wenn eine schriftliche Note [writtenValue] und eine mündliche [oralValue] dazukommen */
	fun averageWithBoth(grades: List<Grade>, mainSubject: Boolean, writtenValue: Double, oralValue: Double, mix: YearMix? = null): Double {
		val half = average(grades + extraGrade(true, writtenValue) + extraGrade(false, oralValue), mainSubject).total ?: writtenValue
		return mix?.apply(half) ?: half
	}

	/**
	 * Notenrechner, Fall „Arbeit + mündliche Note zusammen“ (z. B. Klassenarbeit, mit der auch gleich
	 * die mündliche Note kommt): Welche Note muss in beiden mindestens stehen (beide gleich)?
	 */
	fun neededGradeBoth(grades: List<Grade>, mainSubject: Boolean, targetReport: Int, mix: YearMix? = null): NeededGrade {
		val limit = targetReport + 0.5 - 0.0001
		val reaching = gradeSteps.filter { averageWithBoth(grades, mainSubject, it, it, mix) <= limit }
		return when {
			reaching.isEmpty() -> NeededGrade.Impossible(averageWithBoth(grades, mainSubject, 1.0, 1.0, mix))
			reaching.max() >= 6.0 -> NeededGrade.Always
			else -> NeededGrade.AtLeast(reaching.max())
		}
	}

	/** Welche mündliche Note reicht noch, wenn die schriftliche Note [writtenValue] ist? */
	fun neededOralWith(grades: List<Grade>, mainSubject: Boolean, writtenValue: Double, targetReport: Int, mix: YearMix? = null): NeededGrade =
		neededGrade(grades + extraGrade(true, writtenValue), mainSubject, written = false, targetReport = targetReport, mix = mix)

	private fun extraGrade(written: Boolean, value: Double) = Grade(
		id = -1, subject = "",
		type = if (written) com.sapuseven.untis.core.model.grades.GradeType.WRITTEN else com.sapuseven.untis.core.model.grades.GradeType.ORAL,
		value = value, date = kotlinx.datetime.LocalDate(2000, 1, 1)
	)

	/**
	 * Notenrechner „Was brauche ich?“ (MEGA Untis): Welche Note muss die nächste
	 * schriftliche bzw. mündliche Note mindestens sein, damit im Zeugnis [targetReport] steht?
	 *
	 * @return die schlechteste Note, die noch reicht; [NeededGrade.Always] wenn jede Note reicht,
	 * [NeededGrade.Impossible] wenn nicht einmal eine 1 reicht
	 */
	fun neededGrade(grades: List<Grade>, mainSubject: Boolean, written: Boolean, targetReport: Int, mix: YearMix? = null): NeededGrade {
		// Genau ,5 entscheidet die Lehrkraft – sicher ist die Wunschnote nur darunter
		val limit = targetReport + 0.5 - 0.0001
		val reaching = gradeSteps.filter { averageWith(grades, mainSubject, written, it, mix) <= limit }
		return when {
			reaching.isEmpty() -> NeededGrade.Impossible(averageWith(grades, mainSubject, written, 1.0, mix))
			reaching.max() >= 6.0 -> NeededGrade.Always
			else -> NeededGrade.AtLeast(reaching.max())
		}
	}

	private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
}

/** Ergebnis des Notenrechners */
sealed interface NeededGrade {
	/** Jede Note reicht */
	data object Always : NeededGrade

	/** Mindestens diese Note (oder besser) */
	data class AtLeast(val value: Double) : NeededGrade

	/** Nicht erreichbar; [bestAverage] = Schnitt selbst mit einer 1 */
	data class Impossible(val bestAverage: Double) : NeededGrade
}
