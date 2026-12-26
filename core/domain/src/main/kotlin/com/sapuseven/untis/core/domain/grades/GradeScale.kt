package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Womit gerechnet wird (MEGA Untis): Noten von 1 bis 6 oder – im Oberstufenmodus – Punkte von 15 bis 0.
 *
 * Umrechnung nach der Vereinbarung der Kultusministerkonferenz (Ziffer 9.2), in ganz Deutschland gleich:
 * 15/14/13 = 1, 12/11/10 = 2, 9/8/7 = 3, 6/5/4 = 4, 3/2/1 = 5 (je nach Tendenz +, glatt, −), 0 = 6.
 *
 * Jede Note behält den Wert, mit dem sie eingetragen wurde. Umgerechnet wird nur beim Anzeigen –
 * der Schalter lässt sich also jederzeit ohne Verlust zurückstellen.
 */
enum class GradeScale {
	NOTES,
	POINTS;

	/** Mögliche Einzelwerte, der beste zuerst */
	val steps: List<Double>
		get() = when (this) {
			NOTES -> GradeCalculator.gradeSteps
			POINTS -> (MAX_POINTS downTo 0).map { it.toDouble() }
		}

	val best: Double get() = steps.first()
	val worst: Double get() = steps.last()

	/** Wert einer eingetragenen Note in diesem System */
	fun valueOf(grade: Grade): Double = when {
		grade.points == (this == POINTS) -> grade.value
		this == POINTS -> notesToPoints(grade.value)
		else -> pointsToNotes(grade.value)
	}

	/**
	 * Gewichtung schriftlich : mündlich. In der Oberstufe zählen Klausuren die Hälfte (Leistungskurse und Fächer
	 * mit zwei Klausuren im Halbjahr) oder ein Drittel (Fächer mit einer Klausur).
	 */
	fun weights(main: Boolean): Pair<Int, Int> = when (this) {
		NOTES -> (if (main) GradeCalculator.MAIN_WRITTEN_PERCENT else GradeCalculator.SIDE_WRITTEN_PERCENT).let { it to 100 - it }
		POINTS -> if (main) 1 to 1 else 1 to 2
	}

	/** Anteil der schriftlichen Noten in Prozent (gerundet, zum Anzeigen) */
	fun writtenPercent(main: Boolean): Int = weights(main).let { (written, oral) -> (written * 100.0 / (written + oral)).roundToInt() }

	/** Reicht dieser Schnitt sicher für [target] im Zeugnis? Genau ,5 entscheidet die Lehrkraft und zählt nicht. */
	fun reaches(average: Double, target: Int): Boolean = when (this) {
		NOTES -> average <= target + 0.5 - 0.0001
		POINTS -> average >= target - 0.5 + 0.0001
	}

	/** Als Note von 1 bis 6 (für Farben und „Note 1,9“); bei Punkten die Formel des Abiturschnitts */
	fun asNote(value: Double): Double = when (this) {
		NOTES -> value
		POINTS -> ((17 - value) / 3).coerceIn(1.0, 6.0)
	}

	/** Einzelne Note als Text: "2+", "2–3" bzw. "11", "9–10" */
	fun format(value: Double): String = when (this) {
		NOTES -> GradeCalculator.format(value)
		POINTS -> if (abs(value - floor(value) - 0.5) < 0.001) "${floor(value).toInt()}–${ceil(value).toInt()}"
		else if (abs(value - value.roundToInt()) < 0.001) value.roundToInt().toString()
		else GradeCalculator.formatAverage(value)
	}

	/** Voraussichtlich im Zeugnis: ganze Note bzw. ganze Punkte, bei genau ,5 beide */
	fun report(total: Double): String = when (this) {
		NOTES -> GradeCalculator.reportGrade(total)
		POINTS -> reportPoints(total).let { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" }
	}

	companion object {
		const val MAX_POINTS = 15

		/** Voraussichtliche Punkte im Zeugnis; bei genau ,5 beide Möglichkeiten */
		fun reportPoints(total: Double): IntRange {
			val clamped = total.coerceIn(0.0, MAX_POINTS.toDouble())
			val base = floor(clamped).toInt()
			return if (abs(clamped - base - 0.5) < 0.005) base..base + 1 else clamped.roundToInt().let { it..it }
		}

		/** Note mit Tendenz zu ganzen Punkten: 12 → "2+", 11 → "2", 10 → "2-", 0 → "6" */
		fun noteOf(points: Int): String {
			val p = points.coerceIn(0, MAX_POINTS)
			if (p == 0) return "6"
			return "${digitOf(p)}" + when ((MAX_POINTS - p) % 3) {
				0 -> "+"
				1 -> ""
				else -> "-"
			}
		}

		/** Note zu einem Bereich: 11..11 → "2", 10..11 → "2", 9..10 → "2–3" */
		fun noteOf(points: IntRange): String {
			if (points.first == points.last) return noteOf(points.first)
			val better = digitOf(points.last)
			val worse = digitOf(points.first)
			return if (better == worse) "$better" else "$better–$worse"
		}

		private fun digitOf(points: Int): Int = if (points <= 0) 6 else 1 + (MAX_POINTS - points) / 3

		/** 2+ → 12, 2 → 11, 2- → 10, 2–3 → 9,5, 6 → 0 */
		fun notesToPoints(note: Double): Double {
			val raw = 17 - 3 * note
			val between = abs(note - floor(note) - 0.5) < 0.001
			return (if (between) raw else raw.roundToInt().toDouble()).coerceIn(0.0, MAX_POINTS.toDouble())
		}

		/** 12 → 2+ (1,75), 11 → 2, 10 → 2- (2,25), 9,5 → 2–3 (2,5), 0 → 6 */
		fun pointsToNotes(points: Double): Double {
			fun whole(p: Int): Double = if (p <= 0) 6.0 else digitOf(p) + ((MAX_POINTS - p) % 3 - 1) * 0.25
			val p = points.coerceIn(0.0, MAX_POINTS.toDouble())
			return (whole(floor(p).toInt()) + whole(ceil(p).toInt())) / 2
		}
	}
}

/** Noten oder Punkte? Gilt je Schuljahr; ein neues Schuljahr übernimmt die letzte Einstellung. */
fun GradeBook.scaleOf(schoolYear: Int): GradeScale {
	val year = pointYears.keys.filter { it <= schoolYear }.maxOrNull()
	return if (year != null && pointYears[year] == true) GradeScale.POINTS else GradeScale.NOTES
}

/** Stellt nur das Schuljahr [schoolYear] um – spätere Jahre (bis [currentYear]) bleiben, wie sie sind. */
fun GradeBook.withScale(schoolYear: Int, scale: GradeScale, currentYear: Int): GradeBook {
	val next = schoolYear + 1
	val keep = if (next <= currentYear && next !in pointYears) mapOf(next to (scaleOf(next) == GradeScale.POINTS)) else emptyMap()
	return copy(pointYears = pointYears + keep + (schoolYear to (scale == GradeScale.POINTS)))
}

/**
 * Hauptfach (Noten) bzw. „Klausuren zählen die Hälfte“ (Punkte)? Bei Punkten je Halbjahr, denn mit den
 * Leistungskursen ändert sich die Gewichtung mitten in der Oberstufe – und in Q4 noch einmal.
 */
fun GradeBook.isMain(scale: GradeScale, period: HalfYearPeriod, short: String, long: String): Boolean = when (scale) {
	GradeScale.NOTES -> GradeCalculator.isMainSubject(this, short, long)
	GradeScale.POINTS -> pointWeights.keys.filter { it <= period.key }.sortedDescending()
		.firstNotNullOfOrNull { pointWeights[it]?.get(short) }
		?: GradeCalculator.guessHalfWritten(short, long)
}

fun GradeBook.withMain(scale: GradeScale, period: HalfYearPeriod, short: String, main: Boolean): GradeBook = when (scale) {
	GradeScale.NOTES -> copy(mainSubjects = mainSubjects + (short to main))
	GradeScale.POINTS -> copy(pointWeights = pointWeights + (period.key to (pointWeights[period.key].orEmpty() + (short to main))))
}
