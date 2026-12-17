package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.region.GermanState

/**
 * Wie die Noten des 1. Halbjahres in die Jahresnote (Zeugnis am Schuljahresende) eingehen (MEGA Untis).
 *
 * In allen Bundesländern gilt: Die Jahresnote berücksichtigt die Leistungen des **ganzen** Schuljahres.
 * Eine feste Formel gibt es in der Sekundarstufe I nirgends – die Lehrkraft entscheidet pädagogisch.
 * Ausdrücklich geregelt ist nur, dass in Rheinland-Pfalz (ÜSchO) und Brandenburg (Sek I-V § 13) das
 * 2. Halbjahr **stärker** zählen soll; üblich und vom VG Mainz bestätigt ist dort 1 : 2.
 * In den anderen Ländern zählen beide Halbjahre in der Regel gleich.
 */
enum class HalfYearWeighting(val first: Int, val second: Int) {
	/** beide Halbjahre gleich (1 : 1) */
	EQUAL(1, 1),

	/** 2. Halbjahr zählt doppelt (1 : 2) */
	SECOND_DOUBLE(1, 2),

	/** nur das 2. Halbjahr (z. B. Oberstufe, dort zählt jedes Halbjahr für sich) */
	SECOND_ONLY(0, 1);

	/** Jahresschnitt aus den Schnitten beider Halbjahre */
	fun combine(firstHalf: Double?, secondHalf: Double): Double =
		if (firstHalf == null || first == 0) secondHalf
		else (firstHalf * first + secondHalf * second) / (first + second)

	companion object {
		/** Gespeicherter Wert für „je nach Bundesland“ */
		const val AUTO = ""

		/** Übliche Regel im Bundesland */
		fun forState(state: GermanState?): HalfYearWeighting = when (state) {
			GermanState.RP, GermanState.BB -> SECOND_DOUBLE
			else -> EQUAL
		}

		/** Einstellung auflösen: selbst gewählt oder je nach Bundesland */
		fun resolve(setting: String?, state: GermanState?): HalfYearWeighting =
			entries.firstOrNull { it.name == setting } ?: forState(state)
	}
}

/** Schnitt des 1. Halbjahres und Gewichtung – macht aus einem Halbjahresschnitt die Jahresnote */
data class YearMix(val firstHalf: Double, val weighting: HalfYearWeighting) {
	fun apply(secondHalf: Double): Double = weighting.combine(firstHalf, secondHalf)
}
