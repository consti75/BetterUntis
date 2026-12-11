package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/*
 * MEGA Untis (experimentell): „Glas-Optik überall“.
 *
 * Die Optik der schwebenden Leiste gilt dann für Karten, Kopfzeilen und Seiten in der ganzen App.
 *
 * Version 2: Hinter den Seiten liegen kräftige, weiche Farbflecken im Farbton des Designs
 * (gesättigt statt grau – vorher wirkte alles ausgewaschen). Karten sind helles Milchglas
 * (im Dunkeln dunkles Rauchglas) mit einer Lichtkante oben links, wie echtes Glas.
 *
 * Alles hier wirkt nur, wenn die Einstellung an ist; sonst bleibt die App unverändert.
 * Hintergrund und Grundfläche des Farbschemas bleiben immer deckend (darauf beruhen
 * Kontrast-Berechnungen, Ebenen über dem Stundenplan und Dialoge).
 */

/** Ist „Glas-Optik überall“ eingeschaltet? */
@Composable
@ReadOnlyComposable
fun megaGlassEverywhere(): Boolean = LocalMegaDesign.current.glassEverywhere

/**
 * Seitenhintergrund mit sanftem Farbverlauf (deckend). Ohne „Glas-Optik überall“ passiert nichts.
 * Dazu gehört [megaScreenColor] für den Scaffold, damit der Verlauf sichtbar wird.
 */
@Composable
fun Modifier.megaBackdrop(): Modifier {
	if (!megaGlassEverywhere()) return this
	val scheme = MaterialTheme.colorScheme
	val dark = scheme.background.luminance() < 0.5f
	val base = scheme.background.copy(alpha = 1f)
	val blobs = remember(scheme.primary, scheme.tertiary, dark) { MegaFrost.blobs(scheme.primary, scheme.tertiary, dark) }
	return this.drawWithCache {
		val radius = size.maxDimension
		fun blob(color: Color, x: Float, y: Float, r: Float) = Brush.radialGradient(
			0f to color,
			0.45f to color.copy(alpha = color.alpha * 0.55f),
			1f to Color.Transparent,
			center = Offset(size.width * x, size.height * y),
			radius = radius * r
		)
		// Im Dunkeln kleinere, leuchtende Flecken mit viel Schwarz dazwischen (sonst wird es matschig)
		val glows = if (dark) listOf(
			blob(blobs[0], 0.0f, 0.0f, 0.62f),
			blob(blobs[1], 1.06f, 0.5f, 0.5f),
			blob(blobs[2], 0.0f, 1.02f, 0.56f),
		) else listOf(
			blob(blobs[0], 0.02f, 0.0f, 0.78f),
			blob(blobs[1], 1.04f, 0.45f, 0.62f),
			blob(blobs[2], 0.0f, 1.0f, 0.72f),
		)
		onDrawBehind {
			drawRect(base)
			glows.forEach { drawRect(it) }
		}
	}
}

/** Farben von Milchglas und Hintergrund („Glas-Optik überall“) */
internal object MegaFrost {
	/** Fläche: hell und milchig (hell) bzw. leicht aufgehellt (dunkel); ausgewählt in der Akzentfarbe */
	@Composable
	@ReadOnlyComposable
	fun fill(selected: Boolean, dark: Boolean): Color =
		if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (dark) 0.58f else 0.82f)
		else Color.White.copy(alpha = if (dark) 0.09f else 0.56f)

	/** Fläche als Verlauf: oben etwas heller – wirkt wie Licht, das von oben kommt */
	@Composable
	@ReadOnlyComposable
	fun fillBrush(selected: Boolean, dark: Boolean): Brush {
		val base = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.White
		val (top, bottom) = when {
			selected && dark -> 0.66f to 0.48f
			selected -> 0.9f to 0.74f
			dark -> 0.13f to 0.05f
			else -> 0.68f to 0.42f
		}
		return Brush.verticalGradient(listOf(base.copy(alpha = top), base.copy(alpha = bottom)))
	}

	/** Einfarbiger Rand (z. B. Unterkante von Leisten) */
	@Composable
	@ReadOnlyComposable
	fun edge(selected: Boolean, dark: Boolean): Color =
		if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.5f else 0.4f)
		else Color.White.copy(alpha = if (dark) 0.2f else 0.85f)

	/** Lichtkante: oben links hell, unten rechts fast unsichtbar */
	@Composable
	@ReadOnlyComposable
	fun edgeBrush(selected: Boolean, dark: Boolean): Brush {
		val end = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.3f else 0.35f)
		else Color.White.copy(alpha = if (dark) 0.05f else 0.4f)
		return Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.32f else 0.95f), end))
	}

	/**
	 * Drei kräftige Farben für den Hintergrund: Farbton des Designs (Hauptfarbe, Drittfarbe und ein
	 * Nachbarton), aber satt und hell genug – nicht grau. Graue Designs bleiben grau.
	 */
	fun blobs(primary: Color, tertiary: Color, dark: Boolean): List<Color> {
		val (h1, s1) = hueSat(primary)
		val (h2, s2) = hueSat(tertiary)
		val lightness = if (dark) 0.52f else 0.7f
		fun vivid(hue: Float, sat: Float, alpha: Float) = Color.hsl(
			(hue % 360f + 360f) % 360f,
			if (sat < 0.12f) sat else if (dark) 0.85f else 0.8f,
			lightness,
			alpha
		)
		// Dunkel: dritter Fleck neben der Drittfarbe (Haupt- und Gegenfarbe gemischt ergäben Braun)
		return if (dark) listOf(vivid(h1, s1, 0.42f), vivid(h2, s2, 0.34f), vivid(h2 + 35f, s2, 0.3f))
		else listOf(vivid(h1, s1, 0.6f), vivid(h2, s2, 0.5f), vivid(h1 - 38f, s1, 0.46f))
	}

	/** Farbton (0–360) und Sättigung (0–1) einer Farbe */
	private fun hueSat(color: Color): Pair<Float, Float> {
		val r = color.red
		val g = color.green
		val b = color.blue
		val max = maxOf(r, g, b)
		val min = minOf(r, g, b)
		val delta = max - min
		if (delta < 1e-4f) return 0f to 0f
		val light = (max + min) / 2f
		val sat = delta / (1f - kotlin.math.abs(2f * light - 1f)).coerceAtLeast(1e-4f)
		val hue = when (max) {
			r -> 60f * (((g - b) / delta) % 6f)
			g -> 60f * ((b - r) / delta + 2f)
			else -> 60f * ((r - g) / delta + 4f)
		}
		return ((hue + 360f) % 360f) to sat.coerceIn(0f, 1f)
	}
}

/**
 * Hintergrund für Leisten oben (z. B. Kopf des Stundenplans): mit „Glas-Optik überall“ Milchglas
 * mit heller Unterkante, sonst [default].
 */
@Composable
fun Modifier.megaGlassBar(default: Color): Modifier {
	if (!megaGlassEverywhere()) return this.background(default)
	val dark = MegaGlassDefaults.isDark()
	val fill = MegaFrost.fillBrush(false, dark)
	val line = MegaFrost.edge(false, dark)
	return this.drawBehind {
		drawRect(fill)
		val y = size.height - 0.5.dp.toPx()
		drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
	}
}

/** Farbe für Scaffold/Seiten: durchsichtig bei „Glas-Optik überall“ (der Verlauf aus [megaBackdrop] scheint durch) */
@Composable
@ReadOnlyComposable
fun megaScreenColor(default: Color = MaterialTheme.colorScheme.background): Color =
	if (megaGlassEverywhere()) Color.Transparent else default

/** Kopfzeilen: durchsichtig, beim Scrollen eine getönte Glasfläche */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun megaTopBarColors(default: TopAppBarColors): TopAppBarColors =
	if (!megaGlassEverywhere()) default
	else default.copy(
		containerColor = Color.Transparent,
		// beim Scrollen fast deckend, damit darunter durchlaufender Text nicht stört
		scrolledContainerColor = MegaFrost.fill(false, MegaGlassDefaults.isDark())
			.compositeOver(MaterialTheme.colorScheme.background).copy(alpha = 0.94f)
	)

/** Karten: getönte Glasfläche statt der deckenden Farbe [default] */
@Composable
fun megaCardColors(default: CardColors = CardDefaults.cardColors(), selected: Boolean = false): CardColors =
	if (!megaGlassEverywhere()) default
	else default.copy(containerColor = MegaFrost.fill(selected, MegaGlassDefaults.isDark()))

/** Lichtkante für Karten (null = kein Rand, wie bisher) */
@Composable
fun megaCardBorder(selected: Boolean = false): BorderStroke? =
	if (!megaGlassEverywhere()) null
	else BorderStroke(MegaGlassDefaults.EdgeWidth, MegaFrost.edgeBrush(selected, MegaGlassDefaults.isDark()))

/**
 * Für Listen-Seiten (Einstellungen): Listeneinträge und Kopfzeile werden durchsichtig,
 * damit sie auf dem Farbverlauf liegen statt als deckende Streifen.
 * Nur die Grundfläche ändert sich; Dialoge nutzen eigene Farben und bleiben deckend.
 */
@Composable
fun MegaGlassSurfaces(content: @Composable () -> Unit) {
	if (!megaGlassEverywhere()) return content()
	val scheme = MaterialTheme.colorScheme
	// Farbe bleibt erhalten (nur durchsichtig), damit Hell/Dunkel-Erkennung weiter stimmt
	val glassScheme = remember(scheme) { scheme.copy(surface = scheme.surface.copy(alpha = 0f)) }
	MaterialTheme(colorScheme = glassScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/** Ganze Seite mit Farbverlauf und durchsichtigen Listeneinträgen (siehe [MegaGlassSurfaces]) */
@Composable
fun MegaGlassPage(content: @Composable () -> Unit) {
	if (!megaGlassEverywhere()) return content()
	Box(Modifier.fillMaxSize().megaBackdrop()) {
		MegaGlassSurfaces(content)
	}
}
