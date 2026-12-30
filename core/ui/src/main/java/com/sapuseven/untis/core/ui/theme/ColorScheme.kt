package com.sapuseven.untis.core.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sapuseven.untis.ui.material.scheme.Scheme

fun generateColorScheme(
	context: Context,
	dynamicColor: Boolean,
	themeColor: Color,
	darkTheme: Boolean,
	darkThemeOled: Boolean
): ColorScheme = when {
	dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
		if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
	}

	darkTheme -> Scheme.dark(themeColor.toArgb()).toColorScheme()
	else -> Scheme.light(themeColor.toArgb()).toColorScheme()
}.run {
	if (darkTheme && darkThemeOled)
		copy(background = Color.Black, surface = Color.Black)
	else
		this
}

/**
 * Für „Liquid Glass in der ganzen App“: Hintergrund, Karten, Text und Auswahlflächen ohne Farbstich
 * (hell: Weiß/Hellgrau, dunkel: Schwarz/Dunkelgrau). Nur die Akzentfarbe (Schalter, Links, Symbole der
 * Auswahl) und Fehlerfarben bleiben, damit Bedienelemente erkennbar sind.
 */
fun ColorScheme.withNeutralSurfaces(dark: Boolean): ColorScheme {
	fun pick(light: Long, darkColor: Long) = Color(if (dark) darkColor else light)
	val background = pick(0xFFF2F2F7, 0xFF000000)
	val text = pick(0xFF000000, 0xFFFFFFFF)
	val textSoft = pick(0xFF55555B, 0xFFAEAEB2)
	val container = pick(0xFFDCDCE1, 0xFF48484A)
	return copy(
		background = background,
		onBackground = text,
		surface = background,
		onSurface = text,
		surfaceVariant = pick(0xFFE5E5EA, 0xFF2C2C2E),
		onSurfaceVariant = textSoft,
		surfaceTint = text,
		inverseSurface = pick(0xFF2C2C2E, 0xFFE5E5EA),
		inverseOnSurface = pick(0xFFFFFFFF, 0xFF000000),
		primaryContainer = container,
		onPrimaryContainer = text,
		secondaryContainer = container,
		onSecondaryContainer = text,
		tertiaryContainer = container,
		onTertiaryContainer = text,
		outline = pick(0xFF7C7C80, 0xFF8E8E93),
		outlineVariant = pick(0xFFC6C6C8, 0xFF3A3A3C),
		surfaceBright = pick(0xFFFFFFFF, 0xFF3A3A3C),
		surfaceDim = pick(0xFFDCDCE1, 0xFF000000),
		surfaceContainerLowest = pick(0xFFFFFFFF, 0xFF000000),
		surfaceContainerLow = pick(0xFFFFFFFF, 0xFF141416),
		surfaceContainer = pick(0xFFFFFFFF, 0xFF1C1C1E),
		surfaceContainerHigh = pick(0xFFFFFFFF, 0xFF2C2C2E),
		surfaceContainerHighest = pick(0xFFE9E9EE, 0xFF3A3A3C),
	)
}

fun Scheme.toColorScheme(): ColorScheme =
	ColorScheme(
		primary = Color(primary),
		onPrimary = Color(onPrimary),
		primaryContainer = Color(primaryContainer),
		onPrimaryContainer = Color(onPrimaryContainer),
		inversePrimary = Color(inversePrimary),
		secondary = Color(secondary),
		onSecondary = Color(onSecondary),
		secondaryContainer = Color(secondaryContainer),
		onSecondaryContainer = Color(onSecondaryContainer),
		tertiary = Color(tertiary),
		onTertiary = Color(onTertiary),
		tertiaryContainer = Color(tertiaryContainer),
		onTertiaryContainer = Color(onTertiaryContainer),
		background = Color(background),
		onBackground = Color(onBackground),
		surface = Color(surface),
		onSurface = Color(onSurface),
		surfaceVariant = Color(surfaceVariant),
		onSurfaceVariant = Color(onSurfaceVariant),
		surfaceTint = Color(primary),
		inverseSurface = Color(inverseSurface),
		inverseOnSurface = Color(inverseOnSurface),
		error = Color(error),
		onError = Color(onError),
		errorContainer = Color(errorContainer),
		onErrorContainer = Color(onErrorContainer),
		outline = Color(outline),
		outlineVariant = Color(outlineVariant),
		scrim = Color(scrim),
		surfaceBright = Color(surfaceBright),
		surfaceDim = Color(surfaceDim),
		surfaceContainer = Color(surfaceContainer),
		surfaceContainerHigh = Color(surfaceContainerHigh),
		surfaceContainerHighest = Color(surfaceContainerHighest),
		surfaceContainerLow = Color(surfaceContainerLow),
		surfaceContainerLowest = Color(surfaceContainerLowest),
	)

@Composable
private fun animateColor(targetValue: Color) = animateColorAsState(
	targetValue = targetValue,
	animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
	label = "themeColor"
).value

@Composable
fun ColorScheme.animated(): ColorScheme = copy(
	primary = animateColor(primary),
	onPrimary = animateColor(onPrimary),
	primaryContainer = animateColor(primaryContainer),
	onPrimaryContainer = animateColor(onPrimaryContainer),
	inversePrimary = animateColor(inversePrimary),
	secondary = animateColor(secondary),
	onSecondary = animateColor(onSecondary),
	secondaryContainer = animateColor(secondaryContainer),
	onSecondaryContainer = animateColor(onSecondaryContainer),
	tertiary = animateColor(tertiary),
	onTertiary = animateColor(onTertiary),
	tertiaryContainer = animateColor(tertiaryContainer),
	onTertiaryContainer = animateColor(onTertiaryContainer),
	background = animateColor(background),
	onBackground = animateColor(onBackground),
	surface = animateColor(surface),
	onSurface = animateColor(onSurface),
	surfaceVariant = animateColor(surfaceVariant),
	onSurfaceVariant = animateColor(onSurfaceVariant),
	surfaceTint = animateColor(surfaceTint),
	inverseSurface = animateColor(inverseSurface),
	inverseOnSurface = animateColor(inverseOnSurface),
	error = animateColor(error),
	onError = animateColor(onError),
	errorContainer = animateColor(errorContainer),
	onErrorContainer = animateColor(onErrorContainer),
	outline = animateColor(outline),
	outlineVariant = animateColor(outlineVariant),
	scrim = animateColor(scrim),
	surfaceBright = animateColor(surfaceBright),
	surfaceDim = animateColor(surfaceDim),
	surfaceContainer = animateColor(surfaceContainer),
	surfaceContainerHigh = animateColor(surfaceContainerHigh),
	surfaceContainerHighest = animateColor(surfaceContainerHighest),
	surfaceContainerLow = animateColor(surfaceContainerLow),
	surfaceContainerLowest = animateColor(surfaceContainerLowest),
)
