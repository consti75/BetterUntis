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

	private val courseSuffix = Regex("[-_ ]*(LK|GK|lk|gk)\\d*$")

	/**
	 * Oberstufe: Schätzt, ob Klausuren die Hälfte zählen – Leistungskurse („PH-LK1“), Deutsch und Mathe,
	 * Fremdsprachen (außer als Grundkurs „E-GK“). Alle anderen Fächer: ein Drittel.
	 */
	fun guessHalfWritten(shortName: String, longName: String): Boolean {
		val course = courseSuffix.find(shortName)?.groupValues?.get(1)?.lowercase()
			?: when {
				longName.contains("Leistungskurs", ignoreCase = true) || longName.contains(Regex("\\bLK\\d*\\b")) -> "lk"
				longName.contains("Grundkurs", ignoreCase = true) || longName.contains(Regex("\\bGK\\d*\\b")) -> "gk"
				else -> null
			}
		if (course == "lk") return true
		val short = shortName.replace(courseSuffix, "")
		if (course == "gk") {
			val letters = short.lowercase().takeWhile { it.isLetter() }
			val long = longName.lowercase()
			return long.contains("deutsch") || long.contains("mathe") || letters in setOf("d", "de", "deu", "m", "ma", "mat")
		}
		return guessMainSubject(short, longName)
	}

	fun average(grades: List<Grade>, mainSubject: Boolean, scale: GradeScale = GradeScale.NOTES): SubjectAverage {
		val (writtenWeight, oralWeight) = scale.weights(mainSubject)
		val oral = grades.filter { !it.type.written }.map(scale::valueOf).averageOrNull()
		val written = grades.filter { it.type.written }.map(scale::valueOf).averageOrNull()
		val total = when {
			oral != null && written != null -> (written * writtenWeight + oral * oralWeight) / (writtenWeight + oralWeight).toDouble()
			else -> written ?: oral
		}
		val percent = scale.writtenPercent(mainSubject)
		return SubjectAverage(oral, written, total, 100 - percent, percent)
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
	fun averageWith(grades: List<Grade>, mainSubject: Boolean, written: Boolean, value: Double, mix: YearMix? = null, scale: GradeScale = GradeScale.NOTES): Double {
		val half = average(grades + extraGrade(written, value, scale), mainSubject, scale).total ?: value
		return mix?.apply(half) ?: half
	}

	/** Gesamtschnitt, wenn eine schriftliche Note [writtenValue] und eine mündliche [oralValue] dazukommen */
	fun averageWithBoth(grades: List<Grade>, mainSubject: Boolean, writtenValue: Double, oralValue: Double, mix: YearMix? = null, scale: GradeScale = GradeScale.NOTES): Double {
		val half = average(grades + extraGrade(true, writtenValue, scale) + extraGrade(false, oralValue, scale), mainSubject, scale).total ?: writtenValue
		return mix?.apply(half) ?: half
	}

	/**
	 * Notenrechner, Fall „Arbeit + mündliche Note zusammen“ (z. B. Klassenarbeit, mit der auch gleich
	 * die mündliche Note kommt): Welche Note muss in beiden mindestens stehen (beide gleich)?
	 */
	fun neededGradeBoth(grades: List<Grade>, mainSubject: Boolean, targetReport: Int, mix: YearMix? = null, scale: GradeScale = GradeScale.NOTES): NeededGrade =
		needed(scale, targetReport) { averageWithBoth(grades, mainSubject, it, it, mix, scale) }

	/** Schlechtester Wert, mit dem [averageFor] noch für [targetReport] reicht */
	private fun needed(scale: GradeScale, targetReport: Int, averageFor: (Double) -> Double): NeededGrade {
		// Genau ,5 entscheidet die Lehrkraft – sicher ist die Wunschnote nur, wenn der Schnitt besser ist
		val worst = scale.steps.lastOrNull { scale.reaches(averageFor(it), targetReport) }
		return when (worst) {
			null -> NeededGrade.Impossible(averageFor(scale.best))
			scale.worst -> NeededGrade.Always
			else -> NeededGrade.AtLeast(worst)
		}
	}

	/** Welche mündliche Note reicht noch, wenn die schriftliche Note [writtenValue] ist? */
	fun neededOralWith(grades: List<Grade>, mainSubject: Boolean, writtenValue: Double, targetReport: Int, mix: YearMix? = null, scale: GradeScale = GradeScale.NOTES): NeededGrade =
		neededGrade(grades + extraGrade(true, writtenValue, scale), mainSubject, written = false, targetReport = targetReport, mix = mix, scale = scale)

	private fun extraGrade(written: Boolean, value: Double, scale: GradeScale) = Grade(
		id = -1, subject = "",
		type = if (written) com.sapuseven.untis.core.model.grades.GradeType.WRITTEN else com.sapuseven.untis.core.model.grades.GradeType.ORAL,
		value = value, date = kotlinx.datetime.LocalDate(2000, 1, 1), points = scale == GradeScale.POINTS
	)

	/**
	 * Notenrechner „Was brauche ich?“ (MEGA Untis): Welche Note muss die nächste
	 * schriftliche bzw. mündliche Note mindestens sein, damit im Zeugnis [targetReport] steht?
	 *
	 * @return die schlechteste Note, die noch reicht; [NeededGrade.Always] wenn jede Note reicht,
	 * [NeededGrade.Impossible] wenn nicht einmal eine 1 reicht
	 */
	fun neededGrade(grades: List<Grade>, mainSubject: Boolean, written: Boolean, targetReport: Int, mix: YearMix? = null, scale: GradeScale = GradeScale.NOTES): NeededGrade =
		needed(scale, targetReport) { averageWith(grades, mainSubject, written, it, mix, scale) }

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
