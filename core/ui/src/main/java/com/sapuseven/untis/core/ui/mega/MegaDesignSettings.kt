package com.sapuseven.untis.core.ui.mega

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.datastore.model.RegularColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults

/**
 * „Liquid Glass in der ganzen App“ ist eingeschaltet und auf diesem Handy möglich: Das Glas ist dann neutral
 * weiß/schwarz. Gilt auch, während es beim Energiesparen pausiert – sonst würden die Farben springen.
 */
fun liquidEverywhereOn(settings: UserSettings?): Boolean =
	settings != null && settings.megaLiquidGlass && settings.megaLiquidEverywhere && settings.megaGlassBlur && megaLiquidSupported

/**
 * Design-Einstellungen eines Profils → [MegaDesign] (MEGA Untis).
 * Ohne Einstellungen (z. B. beim Start) gelten die Standardwerte.
 */
fun megaDesignOf(settings: UserSettings?): MegaDesign {
	if (settings == null) return MegaDesign()
	val neutral = liquidEverywhereOn(settings)
	val mode = if (neutral) MegaGlassColors.PLAIN else settings.megaGlassColorModeValue.takeIf { it in MegaGlassColors.THEME..MegaGlassColors.PLAIN } ?: MegaGlassColors.THEME
	return MegaDesign(
		glassBlur = settings.megaGlassBlur,
		barLabels = settings.megaBarLabels,
		glassEverywhere = settings.megaGlassEverywhere || (settings.megaLiquidGlass && settings.megaLiquidEverywhere),
		glassColorMode = mode,
		glassColors = when (mode) {
			MegaGlassColors.CUSTOM -> customGlassColors(settings)
			MegaGlassColors.TIMETABLE -> timetableGlassColors(settings)
			else -> emptyList()
		},
		glassOpacity = settings.megaGlassOpacity.coerceIn(0, 100) / 100f,
		glassBlurRadius = settings.megaGlassBlurRadius.coerceIn(0, 60).dp,
		glassRim = settings.megaGlassRim.coerceIn(0, 100) / 100f,
		glassColorStrength = settings.megaGlassColorStrength.coerceIn(0, 200) / 100f,
		glassTint = settings.megaGlassTint && !neutral,
		neutral = neutral,
		liquid = MegaLiquid(
			enabled = settings.megaLiquidGlass,
			refraction = settings.megaLiquidRefraction.coerceIn(0, 100) / 100f,
			dispersion = settings.megaLiquidDispersion.coerceIn(0, 100) / 100f,
			blur = settings.megaLiquidFrost.coerceIn(0, 20).dp,
			tint = settings.megaLiquidTint.coerceIn(0, 80) / 100f,
			lensColor = if (neutral) 0f else settings.megaLiquidLens.coerceIn(0, 100) / 100f,
			gloss = settings.megaLiquidGloss.coerceIn(0, 100) / 100f,
			everywhere = settings.megaLiquidEverywhere,
			inPowerSave = settings.megaLiquidPowerSave,
			shrink = settings.megaLiquidShrink,
			drag = settings.megaLiquidDrag,
		),
	)
}

/** Vorschläge für die eigenen Glas-Farben (wenn noch keine gewählt sind) */
object MegaGlassColorDefaults {
	const val COLOR1 = 0xFF7C4DFF.toInt() // Violett
	const val COLOR2 = 0xFF00BFA5.toInt() // Türkis
	const val COLOR3 = 0xFFFF6E40.toInt() // Koralle
}

private fun opaque(argb: Int) = Color(argb).copy(alpha = 1f)

private fun customGlassColors(settings: UserSettings) = listOf(
	opaque(if (settings.hasMegaGlassColor1()) settings.megaGlassColor1 else MegaGlassColorDefaults.COLOR1),
	opaque(if (settings.hasMegaGlassColor2()) settings.megaGlassColor2 else MegaGlassColorDefaults.COLOR2),
	opaque(if (settings.hasMegaGlassColor3()) settings.megaGlassColor3 else MegaGlassColorDefaults.COLOR3),
)

/**
 * Farben des Stundenplans: eine eigene Farbe für alle Stunden + Vertretung/Prüfung, sonst die eigenen
 * Fächerfarben bzw. die gewählte Fächer-Palette. Bei „Designfarbe“ für Stunden: leer (= wie das Design).
 */
private fun timetableGlassColors(settings: UserSettings): List<Color> {
	fun or(has: Boolean, value: Int, default: Int) = if (has) value else default
	return when (settings.timetableRegularColorMode) {
		RegularColorMode.COLOR_MODE_CUSTOM -> listOf(
			or(settings.hasBackgroundRegular(), settings.backgroundRegular, TimetableColorDefaults.REGULAR),
			or(settings.hasBackgroundIrregular(), settings.backgroundIrregular, TimetableColorDefaults.IRREGULAR),
			or(settings.hasBackgroundExam(), settings.backgroundExam, TimetableColorDefaults.EXAM),
		).map(::opaque)
		RegularColorMode.COLOR_MODE_THEME -> emptyList()
		else -> {
			val own = settings.subjectColorsMap.toSortedMap().values.map { it.toInt() }.distinct()
			val palette = SubjectPalettes.byId(settings.subjectPalette).colors
			(own + listOf(0, 3, 6).mapNotNull { palette.getOrNull(it) }).distinct().take(3).map(::opaque)
		}
	}
}
