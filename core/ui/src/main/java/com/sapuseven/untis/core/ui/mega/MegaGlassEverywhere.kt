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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/*
 * MEGA Untis (experimentell): „Glas-Optik überall“.
 *
 * Die Optik der schwebenden Leiste gilt dann für Karten, Kopfzeilen und Seiten in der ganzen App.
 *
 * Farben, Deckkraft, Unschärfe und Lichtkante sind einstellbar (Ideen aus den Glas-Leisten und
 * Glas-Menüs von Morphe, https://github.com/MorpheApp/morphe-patches, GPLv3).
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

/** Zarte Fläche hinter Symbolen und Hervorhebungen: in der Akzentfarbe, bei neutralem Liquid Glass grau */
@Composable
@ReadOnlyComposable
fun megaSoftFill(alpha: Float): Color =
	(if (LocalMegaDesign.current.neutral) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary).copy(alpha = alpha)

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
	val design = LocalMegaDesign.current
	val blobs = remember(scheme.primary, scheme.tertiary, dark, design.glassColorMode, design.glassColors, design.glassColorStrength) {
		MegaFrost.blobs(scheme.primary, scheme.tertiary, dark, design.glassColorMode, design.glassColors, design.glassColorStrength)
	}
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
		if (blobs.isEmpty()) return@drawWithCache onDrawBehind { drawRect(base) }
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
	/** Grundfarbe des Glases: weiß (im Dunkeln nur ganz schwach) oder in der Designfarbe getönt */
	@Composable
	@ReadOnlyComposable
	private fun glassBase(dark: Boolean): Color {
		if (!LocalMegaDesign.current.glassTint) return Color.White
		// hell: helle Akzentfarbe (die Hauptfarbe ist bei manchen Designs dunkel/oliv und wirkte grau)
		return if (dark) lerp(Color.White, MaterialTheme.colorScheme.primary, 0.55f)
		else lerp(Color.White, MaterialTheme.colorScheme.primaryContainer, 0.75f)
	}

	/** Deckkraft (Einstellung 0..1, Standard 0,55) → Alpha der Fläche; im Dunkeln deutlich schwächer */
	@Composable
	@ReadOnlyComposable
	private fun alpha(dark: Boolean, factor: Float = 1f): Float {
		val opacity = LocalMegaDesign.current.glassOpacity.coerceIn(0f, 1f)
		// hell: 55 % → 0,56 wie bisher; dunkel: 55 % → 0,09, ab 90 % schnell bis deckend
		val a = if (dark) opacity * opacity * 0.3f + ((opacity - 0.9f).coerceAtLeast(0f) * 6.7f)
		else opacity * 1.02f
		return (a * factor).coerceIn(0f, 1f)
	}

	/** Fläche: hell und milchig (hell) bzw. leicht aufgehellt (dunkel); ausgewählt in der Akzentfarbe */
	@Composable
	@ReadOnlyComposable
	fun fill(selected: Boolean, dark: Boolean): Color =
		if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (dark) 0.58f else 0.82f)
		else glassBase(dark).copy(alpha = alpha(dark))

	/** Fläche als Verlauf: oben etwas heller – wirkt wie Licht, das von oben kommt */
	@Composable
	@ReadOnlyComposable
	fun fillBrush(selected: Boolean, dark: Boolean): Brush {
		if (selected) {
			val base = MaterialTheme.colorScheme.primaryContainer
			val (top, bottom) = if (dark) 0.66f to 0.48f else 0.9f to 0.74f
			return Brush.verticalGradient(listOf(base.copy(alpha = top), base.copy(alpha = bottom)))
		}
		val base = glassBase(dark)
		return Brush.verticalGradient(listOf(base.copy(alpha = alpha(dark, 1.3f)), base.copy(alpha = alpha(dark, 0.68f))))
	}

	/** Helligkeit der Lichtkante (Einstellung, Standard 0,6 → Faktor 1) */
	@Composable
	@ReadOnlyComposable
	private fun rim(): Float = (LocalMegaDesign.current.glassRim / 0.6f).coerceIn(0f, 1.7f)

	private fun Color.times(factor: Float) = copy(alpha = (alpha * factor).coerceIn(0f, 1f))

	/** Einfarbiger Rand (z. B. Unterkante von Leisten) */
	@Composable
	@ReadOnlyComposable
	fun edge(selected: Boolean, dark: Boolean): Color =
		(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.5f else 0.4f)
		else Color.White.copy(alpha = if (dark) 0.2f else 0.85f)).times(rim())

	/** Lichtkante: oben links hell, unten rechts fast unsichtbar */
	@Composable
	@ReadOnlyComposable
	fun edgeBrush(selected: Boolean, dark: Boolean): Brush {
		val r = rim()
		val end = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.3f else 0.35f)
		else Color.White.copy(alpha = if (dark) 0.05f else 0.4f)
		return Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.32f else 0.95f).times(r), end.times(r)))
	}

	/**
	 * Drei kräftige Farben für den Hintergrund: Farbton des Designs (Hauptfarbe, Drittfarbe und ein
	 * Nachbarton), aber satt und hell genug – nicht grau. Graue Designs bleiben grau.
	 */
	fun blobs(
		primary: Color,
		tertiary: Color,
		dark: Boolean,
		mode: Int = MegaGlassColors.THEME,
		custom: List<Color> = emptyList(),
		strength: Float = 1f,
	): List<Color> {
		if (mode == MegaGlassColors.PLAIN || strength <= 0f) return emptyList()
		val (h1, s1) = hueSat(primary)
		val (h2, s2) = hueSat(tertiary)
		val lightness = if (dark) 0.52f else 0.7f
		val alphas = if (dark) listOf(0.42f, 0.34f, 0.3f) else listOf(0.6f, 0.5f, 0.46f)
		fun a(i: Int) = (alphas[i] * strength).coerceIn(0f, 1f)
		fun vivid(hue: Float, sat: Float, alpha: Float) = Color.hsl(
			(hue % 360f + 360f) % 360f,
			if (sat < 0.12f) sat else if (dark) 0.85f else 0.8f,
			lightness,
			alpha
		)
		// Eigene/Stundenplan-Farben: Farbton und Sättigung bleiben, nur die Helligkeit wird angepasst,
		// damit Text darauf lesbar bleibt
		fun own(color: Color, alpha: Float): Color {
			val (h, s) = hueSat(color)
			return Color.hsl(h, s.coerceAtMost(0.9f), lightness, alpha)
		}
		return when {
			(mode == MegaGlassColors.CUSTOM || mode == MegaGlassColors.TIMETABLE) && custom.isNotEmpty() ->
				List(3) { i -> own(custom[i % custom.size], a(i)) }
			// Bunt: Haupt-, Dritt- und Nachbarfarbe; im Dunkeln neben der Drittfarbe (sonst Braun)
			mode == MegaGlassColors.COLORFUL ->
				if (dark) listOf(vivid(h1, s1, a(0)), vivid(h2, s2, a(1)), vivid(h2 + 35f, s2, a(2)))
				else listOf(vivid(h1, s1, a(0)), vivid(h2, s2, a(1)), vivid(h1 - 38f, s1, a(2)))
			// Passend zum Design: nur der Farbton der Designfarbe mit kleinen Nachbartönen
			// (im Dunkeln engere Nachbartöne – sonst wird z. B. aus Gelb-Orange ein Braun)
			dark -> listOf(vivid(h1, s1, a(0)), vivid(h1 + 12f, s1, a(1)), vivid(h1 - 6f, s1, a(2)))
			else -> listOf(vivid(h1, s1, a(0)), vivid(h1 + 20f, s1, a(1)), vivid(h1 - 20f, s1, a(2)))
		}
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

/**
 * Kopfzeilen: immer dieselbe Farbe – beim Scrollen färbt sich die Leiste nicht mehr um
 * (der Inhalt läuft nicht unter die Leiste, eine eigene Scroll-Farbe ist unnötig).
 * Mit Glas-Optik durchsichtig, damit der Farbverlauf durchscheint.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun megaTopBarColors(default: TopAppBarColors): TopAppBarColors =
	if (!megaGlassEverywhere()) default.copy(scrolledContainerColor = default.containerColor)
	else default.copy(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent)

/** Karten: getönte Glasfläche statt der deckenden Farbe [default] */
@Composable
fun megaCardColors(default: CardColors = CardDefaults.cardColors(), selected: Boolean = false): CardColors =
	if (!megaGlassEverywhere()) default
	else default.copy(containerColor = MegaFrost.fill(selected, MegaGlassDefaults.isDark()))

/** Lichtkante für Karten (null = kein Rand, wie bisher) */
@Composable
fun megaCardBorder(selected: Boolean = false): BorderStroke? =
	if (!megaGlassEverywhere()) null
	else BorderStroke(
		MegaGlassDefaults.EdgeWidth,
		if (LocalMegaDesign.current.liquidAll && !selected) liquidEdge(MegaGlassDefaults.isDark())
		else MegaFrost.edgeBrush(selected, MegaGlassDefaults.isDark())
	)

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
	// Dialoge der Einstellungs-Bibliothek: leicht in der Designfarbe getönt statt grau
	val dialogColor = megaDialogContainerColor()
	val glassScheme = remember(scheme, dialogColor) {
		scheme.copy(surface = scheme.surface.copy(alpha = 0f), surfaceContainerHigh = dialogColor)
	}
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
