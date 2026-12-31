package com.sapuseven.untis.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sapuseven.compose.protostore.ui.preferences.materialColors

/** Womit [AppTheme] aufgebaut wurde, damit eine Vorschau dieselben Farben benutzt */
private class AppThemeParams(val dark: Boolean, val oled: Boolean, val color: Color?)

private val LocalAppThemeParams = staticCompositionLocalOf<AppThemeParams?> { null }

/** Dasselbe Design wie die App, nur mit anderen Grundflächen (für die Design-Vorschau) */
@Composable
fun AppThemeVariant(neutralSurfaces: Boolean, content: @Composable () -> Unit) {
	val params = LocalAppThemeParams.current
	AppTheme(
		darkTheme = params?.dark ?: isSystemInDarkTheme(),
		darkThemeOled = params?.oled ?: false,
		themeColor = params?.color,
		neutralSurfaces = neutralSurfaces,
		content = content
	)
}

@Composable
fun AppTheme(
	darkTheme: Boolean = isSystemInDarkTheme(),
	darkThemeOled: Boolean = false,
	themeColor: Color? = null,
	/** Liquid Glass in der ganzen App: Flächen neutral weiß/schwarz statt in der Designfarbe */
	neutralSurfaces: Boolean = false,
	content: @Composable () -> Unit
) {
	val colorScheme = generateColorScheme(
		context = LocalContext.current,
		dynamicColor = themeColor == null,
		themeColor = themeColor ?: materialColors[0],
		darkTheme = darkTheme,
		darkThemeOled = darkThemeOled
	).let { if (neutralSurfaces) it.withNeutralSurfaces(darkTheme) else it }

	MaterialTheme(colorScheme = colorScheme) {
		CompositionLocalProvider(
			LocalAppThemeParams provides remember(darkTheme, darkThemeOled, themeColor) { AppThemeParams(darkTheme, darkThemeOled, themeColor) },
			content = content
		)
	}
}
