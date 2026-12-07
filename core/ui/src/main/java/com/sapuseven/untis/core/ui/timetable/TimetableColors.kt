package com.sapuseven.untis.core.ui.timetable

import com.sapuseven.untis.core.datastore.model.RegularColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import kotlin.math.abs

/**
 * Farben des Stundenplans (MEGA Untis).
 *
 * Wird sowohl vom Stundenplan selbst als auch von der Vorschau in den
 * Design-Einstellungen benutzt, damit beide immer gleich aussehen.
 * Alle Farben sind ARGB-Ints.
 */
data class TimetableColors(
	/** Farbmodus normaler Stunden */
	val regularMode: RegularColorMode,
	/** Eigene Farbe normaler Stunden (nur bei [RegularColorMode.COLOR_MODE_CUSTOM]) */
	val regular: Int,
	val irregular: Int,
	val teacherAbsent: Int,
	val exam: Int,
	val cancelled: Int,
	val strikeCancelled: Boolean,
	/** Eigene Fächerfarben: Fach-Kürzel -> Farbe */
	val subjectColors: Map<String, Int>,
	/** Farbe für Vorschau-Stunden; `null` = aufgehellte Farbe der normalen Stunde */
	val projected: Int? = null,
	/** Eigene Bilder der Fächer: Fach-Kürzel -> Dateipfad */
	val subjectImages: Map<String, String> = emptyMap(),
) {
	/** Bild des Fachs [subject] (Kürzel) oder `null`, wenn keins gewählt wurde */
	fun subjectImageFor(subject: String?): String? = subject?.let { subjectImages[it] }

	/**
	 * Farbe einer normalen Stunde des Fachs [subject] (Kürzel).
	 * `null` bedeutet: Designfarbe der App verwenden.
	 */
	fun regularColorFor(subject: String?): Int? = when (regularMode) {
		RegularColorMode.COLOR_MODE_THEME -> null
		RegularColorMode.COLOR_MODE_CUSTOM -> regular
		else -> subjectColorFor(subject)
	}

	fun subjectColorFor(subject: String?): Int =
		subject?.let { subjectColors[it] } ?: TimetableColorDefaults.autoSubjectColor(subject)

	companion object {
		fun from(settings: UserSettings?): TimetableColors {
			val s = settings ?: UserSettings.getDefaultInstance()
			return TimetableColors(
				regularMode = s.timetableRegularColorMode,
				regular = if (s.hasBackgroundRegular()) s.backgroundRegular else TimetableColorDefaults.REGULAR,
				irregular = if (s.hasBackgroundIrregular()) s.backgroundIrregular else TimetableColorDefaults.IRREGULAR,
				teacherAbsent = if (s.hasBackgroundTeacherAbsent()) s.backgroundTeacherAbsent else TimetableColorDefaults.TEACHER_ABSENT,
				exam = if (s.hasBackgroundExam()) s.backgroundExam else TimetableColorDefaults.EXAM,
				cancelled = if (s.hasBackgroundCancelled()) s.backgroundCancelled else TimetableColorDefaults.CANCELLED,
				strikeCancelled = s.timetableStrikeCancelled,
				subjectColors = s.subjectColorsMap,
				projected = if (s.hasBackgroundProjected()) s.backgroundProjected else null,
				subjectImages = s.subjectImagesMap,
			)
		}
	}
}

object TimetableColorDefaults {
	const val IRREGULAR = 0xFF8E24AA.toInt()      // Violett: Vertretung / Raumänderung / Zusatzstunde
	const val TEACHER_ABSENT = 0xFF43A047.toInt() // Grün: Lehrkraft fehlt
	const val EXAM = 0xFFF59E0B.toInt()           // Orange: Prüfung
	const val CANCELLED = 0xFFE53935.toInt()      // Rot: Ausfall
	const val REGULAR = 0xFF5C6BC0.toInt()        // Indigo: Vorschlag für "eine eigene Farbe"
	const val PROJECTED = 0xFFB0BEC5.toInt()      // Hellgrau: Vorschlag für Vorschau-Stunden

	/** Anteil der Hintergrundfarbe beim Aufhellen von Vorschau-Stunden */
	const val PROJECTED_DIM_FRACTION = 0.55f

	/**
	 * Helle, ruhige Farben für die automatischen Fächerfarben.
	 * Bewusst ohne kräftiges Rot/Orange/Grün/Violett, damit Statusfarben
	 * (Ausfall, Prüfung, Lehrkraft fehlt, Änderung) immer auffallen.
	 */
	val SUBJECT_PALETTE = intArrayOf(
		0xFF64B5F6.toInt(), // Blau
		0xFF4DD0E1.toInt(), // Cyan
		0xFF80CBC4.toInt(), // Türkis
		0xFF7986CB.toInt(), // Indigo
		0xFF90A4AE.toInt(), // Blaugrau
		0xFFA1887F.toInt(), // Braun
		0xFFDCE775.toInt(), // Limette
		0xFFFFF176.toInt(), // Gelb
		0xFFF48FB1.toInt(), // Rosa
		0xFFB39DDB.toInt(), // Flieder
		0xFF81D4FA.toInt(), // Hellblau
		0xFFBCAAA4.toInt(), // Sand
		0xFFC5E1A5.toInt(), // Hellgrün (sehr blass)
		0xFFFFCC80.toInt(), // Pfirsich (blass)
		0xFF9FA8DA.toInt(), // Lavendel
		0xFFB0BEC5.toInt(), // Hellgrau
	)

	/** Farben zur Auswahl im Farbwähler für Fächer */
	val PICKER_COLORS = SUBJECT_PALETTE + intArrayOf(
		0xFF1E88E5.toInt(), 0xFF00897B.toInt(), 0xFF3949AB.toInt(), 0xFF6D4C41.toInt(),
		0xFF546E7A.toInt(), 0xFFFDD835.toInt(), 0xFFD81B60.toInt(), 0xFF5E35B1.toInt(),
		0xFF43A047.toInt(), 0xFFF59E0B.toInt(), 0xFFE53935.toInt(), 0xFF8E24AA.toInt(),
		0xFF212121.toInt(), 0xFF757575.toInt(), 0xFFFAFAFA.toInt(), 0xFF000000.toInt(),
	)

	/** Immer gleiche Farbe für dasselbe Fach-Kürzel */
	fun autoSubjectColor(subject: String?): Int {
		if (subject.isNullOrBlank()) return SUBJECT_PALETTE[0]
		// FNV-1a statt hashCode(), damit ähnliche Kürzel (D, E, M ...) besser streuen
		var hash = 0x811C9DC5.toInt()
		subject.uppercase().forEach { c ->
			hash = hash xor c.code
			hash *= 0x01000193
		}
		return SUBJECT_PALETTE[abs(hash % SUBJECT_PALETTE.size)]
	}
}
