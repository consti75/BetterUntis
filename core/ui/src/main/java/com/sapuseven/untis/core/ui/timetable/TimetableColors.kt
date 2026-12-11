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
	/** Palette der automatischen Fächerfarben */
	val subjectPalette: List<Int> = TimetableColorDefaults.SUBJECT_PALETTE.toList(),
	/** Farbe des Hausaufgaben-Hauses */
	val homework: Int = TimetableColorDefaults.HOMEWORK,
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
		subject?.let { subjectColors[it] } ?: TimetableColorDefaults.autoSubjectColor(subject, subjectPalette)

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
				// Fehlt die Datei (z. B. nach einer Google-Sicherung ohne Bilder), bleibt die Fachfarbe
				subjectImages = s.subjectImagesMap.filterValues { java.io.File(it).isFile },
				subjectPalette = SubjectPalettes.byId(s.subjectPalette).colors,
				homework = if (s.hasHomeworkIconColor()) s.homeworkIconColor else TimetableColorDefaults.HOMEWORK,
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
	const val HOMEWORK = 0xFFFFC400.toInt()       // Gelb: Hausaufgaben-Haus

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

	/**
	 * Grundfarbtöne für den großen Farbwähler (MEGA Untis): von Rot über Gelb, Grün, Blau
	 * bis Violett, dazu Braun und Grau. Zu jedem Farbton gibt es [SHADES] Abstufungen ([shadesOf]).
	 */
	val HUES = intArrayOf(
		0xFFF44336.toInt(), // Rot
		0xFFE91E63.toInt(), // Pink
		0xFFFF4081.toInt(), // Rosa
		0xFF9C27B0.toInt(), // Lila
		0xFF673AB7.toInt(), // Violett
		0xFF3F51B5.toInt(), // Indigo
		0xFF2196F3.toInt(), // Blau
		0xFF03A9F4.toInt(), // Hellblau
		0xFF00BCD4.toInt(), // Cyan
		0xFF009688.toInt(), // Türkis
		0xFF4CAF50.toInt(), // Grün
		0xFF8BC34A.toInt(), // Hellgrün
		0xFFCDDC39.toInt(), // Limette
		0xFFFFEB3B.toInt(), // Gelb
		0xFFFFC107.toInt(), // Bernstein
		0xFFFF9800.toInt(), // Orange
		0xFFFF5722.toInt(), // Tieforange
		0xFF795548.toInt(), // Braun
		0xFF607D8B.toInt(), // Blaugrau
		0xFF9E9E9E.toInt(), // Grau
	)

	/** Anzahl der Abstufungen pro Farbton (hell → dunkel) */
	const val SHADES = 9

	/**
	 * Abstufungen eines Farbtons: vier hellere (mit Weiß gemischt), der Farbton selbst
	 * und vier dunklere (mit Schwarz gemischt). Immer deckend.
	 */
	fun shadesOf(base: Int): List<Int> {
		fun mix(target: Int, amount: Float): Int {
			fun ch(shift: Int) = Math.round(((base shr shift) and 0xFF) * (1 - amount) + ((target shr shift) and 0xFF) * amount)
			return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
		}
		val white = 0xFFFFFFFF.toInt()
		val black = 0xFF000000.toInt()
		return listOf(0.8f, 0.6f, 0.4f, 0.2f).map { mix(white, it) } +
				(base or (0xFF shl 24)) +
				listOf(0.2f, 0.4f, 0.6f, 0.75f).map { mix(black, it) }
	}

	/** Ist die Farbe (teilweise) durchsichtig? */
	fun isTransparent(color: Int): Boolean = (color ushr 24) != 0xFF

	/**
	 * Macht eine (teilweise) durchsichtige Farbe deckend, indem sie über [background] gemischt wird.
	 * Nötig für Kontrastberechnung, Widget und Uhr.
	 */
	fun opaque(color: Int, background: Int): Int {
		val a = ((color ushr 24) and 0xFF) / 255f
		if (a >= 1f) return color
		fun mix(shift: Int) = Math.round(((color shr shift) and 0xFF) * a + ((background shr shift) and 0xFF) * (1 - a))
		return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
	}

	/** Immer gleiche Farbe für dasselbe Fach-Kürzel */
	fun autoSubjectColor(subject: String?, palette: List<Int> = SUBJECT_PALETTE.toList()): Int {
		if (palette.isEmpty()) return SUBJECT_PALETTE[0]
		if (subject.isNullOrBlank()) return palette[0]
		// FNV-1a statt hashCode(), damit ähnliche Kürzel (D, E, M ...) besser streuen
		var hash = 0x811C9DC5.toInt()
		subject.uppercase().forEach { c ->
			hash = hash xor c.code
			hash *= 0x01000193
		}
		return palette[abs(hash % palette.size)]
	}
}

/**
 * Paletten für die automatischen Fächerfarben (MEGA Untis). Jedes Fach bekommt daraus immer
 * dieselbe Farbe. Die ID wird in den Einstellungen gespeichert – nicht ändern.
 */
class SubjectPalette(val id: Int, val colors: List<Int>)

object SubjectPalettes {
	/** Ruhige, helle Farben (bisheriger Standard) */
	val STANDARD = SubjectPalette(0, TimetableColorDefaults.SUBJECT_PALETTE.toList())

	/** Kräftige, satte Farben */
	val VIBRANT = SubjectPalette(1, listOf(
		0xFF1E88E5, 0xFF00ACC1, 0xFF00897B, 0xFF3949AB, 0xFFD81B60, 0xFF6D4C41, 0xFF546E7A, 0xFF039BE5,
		0xFFC0CA33, 0xFF5E35B1, 0xFFF4511E, 0xFF7CB342, 0xFFFDD835, 0xFF00695C, 0xFF283593, 0xFFAD1457,
	).map { it.toInt() })

	/** Zarte Pastellfarben */
	val PASTEL = SubjectPalette(2, listOf(
		0xFFF8BBD0, 0xFFE1BEE7, 0xFFD1C4E9, 0xFFC5CAE9, 0xFFBBDEFB, 0xFFB3E5FC, 0xFFB2EBF2, 0xFFB2DFDB,
		0xFFC8E6C9, 0xFFDCEDC8, 0xFFF0F4C3, 0xFFFFF9C4, 0xFFFFECB3, 0xFFFFE0B2, 0xFFD7CCC8, 0xFFCFD8DC,
	).map { it.toInt() })

	/** Bonbon: fröhliche, leuchtende Farben */
	val CANDY = SubjectPalette(3, listOf(
		0xFFFF80AB, 0xFF82B1FF, 0xFFB388FF, 0xFF84FFFF, 0xFFFFD180, 0xFFA7FFEB, 0xFFFF9E80, 0xFFCCFF90,
		0xFF80D8FF, 0xFFEA80FC, 0xFFFFE57F, 0xFF8C9EFF, 0xFFB9F6CA, 0xFFFF8A80, 0xFF64FFDA, 0xFFFFFF8D,
	).map { it.toInt() })

	/** Herbst: warme, erdige Töne */
	val AUTUMN = SubjectPalette(4, listOf(
		0xFFBC6C25, 0xFFDDA15E, 0xFF606C38, 0xFF8D6E63, 0xFFA3B18A, 0xFFCB997E, 0xFF6B705C, 0xFFB5838D,
		0xFF9C6644, 0xFFD4A373, 0xFF588157, 0xFFA5A58D, 0xFF7F5539, 0xFFE09F3E, 0xFF84A98C, 0xFF9E2A2B,
	).map { it.toInt() })

	/** Meer: Blau- und Türkistöne */
	val SEA = SubjectPalette(5, listOf(
		0xFF0077B6, 0xFF00B4D8, 0xFF48CAE4, 0xFF0096C7, 0xFF023E8A, 0xFF90E0EF, 0xFF2A9D8F, 0xFF264653,
		0xFF168AAD, 0xFF52B69A, 0xFF34A0A4, 0xFF1A759F, 0xFF76C893, 0xFF1E6091, 0xFF99D98C, 0xFF184E77,
	).map { it.toInt() })

	/** Pastell transparent: zarte Farben, durch die der Hintergrund scheint */
	val PASTEL_GLASS = SubjectPalette(6, listOf(
		0x99F8BBD0, 0x99E1BEE7, 0x99D1C4E9, 0x99C5CAE9, 0x99BBDEFB, 0x99B3E5FC, 0x99B2EBF2, 0x99B2DFDB,
		0x99C8E6C9, 0x99DCEDC8, 0x99F0F4C3, 0x99FFF9C4, 0x99FFECB3, 0x99FFE0B2, 0x99D7CCC8, 0x99CFD8DC,
	).map { it.toInt() })

	/** Neon transparent: leuchtende Farben, halb durchsichtig */
	val NEON_GLASS = SubjectPalette(7, listOf(
		0x8C00E5FF, 0x8CFF4081, 0x8C76FF03, 0x8CFFEA00, 0x8CD500F9, 0x8C2979FF, 0x8C1DE9B6, 0x8CFF9100,
		0x8C651FFF, 0x8CC6FF00, 0x8C00B0FF, 0x8CF50057, 0x8C64FFDA, 0x8CFFC400, 0x8CEA80FC, 0x8C18FFFF,
	).map { it.toInt() })

	/** Wald: Grün- und Holztöne */
	val FOREST = SubjectPalette(8, listOf(
		0xFF2D6A4F, 0xFF40916C, 0xFF52B788, 0xFF74C69D, 0xFF95D5B2, 0xFF1B4332, 0xFF6B9080, 0xFFA4C3B2,
		0xFF588157, 0xFF3A5A40, 0xFFA3B18A, 0xFF8D6E63, 0xFF6F4E37, 0xFFB7B7A4, 0xFF7F8C5A, 0xFF99A88C,
	).map { it.toInt() })

	/** Sonnenuntergang: Rot, Orange, Rosa und Abendblau */
	val SUNSET = SubjectPalette(9, listOf(
		0xFFFF6B6B, 0xFFFF8E72, 0xFFFFA45B, 0xFFFFC15E, 0xFFFFD97D, 0xFFF7A1C4, 0xFFE56B6F, 0xFFB56576,
		0xFF6D597A, 0xFF355070, 0xFFEAAC8B, 0xFFF4845F, 0xFFF27059, 0xFFF25C54, 0xFFFFB4A2, 0xFFE5989B,
	).map { it.toInt() })

	/** Beeren: Pink, Magenta und Violett */
	val BERRY = SubjectPalette(10, listOf(
		0xFF9D174D, 0xFFBE185D, 0xFFDB2777, 0xFFEC4899, 0xFFF472B6, 0xFF7E22CE, 0xFF9333EA, 0xFFA855F7,
		0xFFC084FC, 0xFF6B21A8, 0xFF86198F, 0xFFC026D3, 0xFFE879F9, 0xFF4C1D95, 0xFFF9A8D4, 0xFFD8B4FE,
	).map { it.toInt() })

	/** Eis: kühle, helle Blau-, Türkis- und Fliedertöne */
	val ICE = SubjectPalette(11, listOf(
		0xFFE0F7FA, 0xFFB2EBF2, 0xFF80DEEA, 0xFFB3E5FC, 0xFF81D4FA, 0xFFBBDEFB, 0xFF90CAF9, 0xFFC5CAE9,
		0xFF9FA8DA, 0xFFD1C4E9, 0xFFB39DDB, 0xFFCFD8DC, 0xFFB0BEC5, 0xFFE1F5FE, 0xFFA7FFEB, 0xFFCCE3F0,
	).map { it.toInt() })

	/** Regenbogen: alle Farben, gut zu unterscheiden */
	val RAINBOW = SubjectPalette(12, listOf(
		0xFFEF5350, 0xFFFF7043, 0xFFFFA726, 0xFFFFCA28, 0xFFFFEE58, 0xFFD4E157, 0xFF9CCC65, 0xFF66BB6A,
		0xFF26A69A, 0xFF26C6DA, 0xFF29B6F6, 0xFF42A5F5, 0xFF5C6BC0, 0xFF7E57C2, 0xFFAB47BC, 0xFFEC407A,
	).map { it.toInt() })

	/** Nacht: dunkle, gedeckte Farben (passt gut zu Dunkel/OLED) */
	val NIGHT = SubjectPalette(13, listOf(
		0xFF1E3A5F, 0xFF2C3E50, 0xFF34495E, 0xFF4A235A, 0xFF512E5F, 0xFF1B4F72, 0xFF154360, 0xFF0E6251,
		0xFF145A32, 0xFF7E5109, 0xFF78281F, 0xFF4D5656, 0xFF283747, 0xFF5B2C6F, 0xFF186A3B, 0xFF6E2C00,
	).map { it.toInt() })

	/** Retro: warme 70er-Jahre-Töne */
	val RETRO = SubjectPalette(14, listOf(
		0xFFE07A5F, 0xFF3D405B, 0xFF81B29A, 0xFFF2CC8F, 0xFFD4A373, 0xFF264653, 0xFF2A9D8F, 0xFFE9C46A,
		0xFFF4A261, 0xFFE76F51, 0xFF8AB17D, 0xFFB56576, 0xFF6D6875, 0xFFCB997E, 0xFF457B9D, 0xFFA8DADC,
	).map { it.toInt() })

	val ALL = listOf(STANDARD, VIBRANT, PASTEL, CANDY, AUTUMN, SEA, PASTEL_GLASS, NEON_GLASS, FOREST, SUNSET, BERRY, ICE, RAINBOW, NIGHT, RETRO)

	fun byId(id: Int): SubjectPalette = ALL.firstOrNull { it.id == id } ?: STANDARD
}
