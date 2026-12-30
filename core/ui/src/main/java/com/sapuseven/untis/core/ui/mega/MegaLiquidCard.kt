package com.sapuseven.untis.core.ui.mega

import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.shape.RoundedCornerShape

/*
 * MEGA Untis: Karten für „Liquid Glass in der ganzen App“.
 *
 * Auf den schlichten Seiten liegt hinter einer Karte nichts, was Glas brechen könnte. Als Glas erkennt man sie
 * darum an dem, was ihr Rand mit dem Licht macht: helle Kante zum Licht hin, dunkle gegenüber, ein feiner
 * Farbsaum und ein weicher Schatten. Farbsaum und Glanz folgen den Reglern für Liquid Glass.
 */

/** Gewölbter Glasrand über der eigenen Fläche, unter dem Inhalt. [onColor] = auf einer kräftigen Farbe (Stunden) */
@Composable
fun Modifier.liquidRim(shape: Shape, onColor: Boolean = false): Modifier {
	val liquid = LocalMegaDesign.current.liquid
	val dark = MegaGlassDefaults.isDark()
	val edge = liquidEdge(dark || onColor)
	return this.drawWithCache {
		val outline = shape.createOutline(size, layoutDirection, this)
		val end = Offset(size.width, size.height)
		val gloss = 0.35f + liquid.gloss
		val light = Color.White.copy(alpha = ((if (onColor) 0.34f else if (dark) 0.14f else 0.9f) * gloss).coerceIn(0f, 1f))
		val shade = Color.Black.copy(alpha = if (onColor) 0.16f else if (dark) 0.22f else 0.055f)
		val bevel = Brush.linearGradient(0f to light, 0.4f to light.copy(alpha = 0f), 0.6f to shade.copy(alpha = 0f), 1f to shade, start = Offset.Zero, end = end)
		// Farbsaum wie an einem Prisma: Blau zum Licht hin, Rosa gegenüber
		val fringe = (liquid.dispersion * if (dark) 0.5f else 0.75f).coerceIn(0f, 0.6f)
		val prism = Brush.linearGradient(
			0f to Color(0xFF6FC3FF).copy(alpha = fringe),
			0.22f to Color(0xFFB79CFF).copy(alpha = fringe * 0.35f),
			0.4f to Color.Transparent,
			0.6f to Color.Transparent,
			0.8f to Color(0xFFFFC27A).copy(alpha = fringe * 0.35f),
			1f to Color(0xFFFF8FB8).copy(alpha = fringe),
			start = Offset.Zero, end = end
		)
		// Glanz von oben, wie Licht auf einer gewölbten Scheibe
		val shine = Brush.verticalGradient(
			0f to Color.White.copy(alpha = (0.2f * gloss).coerceIn(0f, 0.3f)), 0.5f to Color.Transparent, endY = size.height
		)
		onDrawBehind {
			if (onColor) drawOutline(outline, shine)
			// Striche liegen mittig auf der Kante; die äußere Hälfte ist abgeschnitten
			drawOutline(outline, bevel, style = Stroke(9.dp.toPx()), alpha = 0.45f)
			drawOutline(outline, bevel, style = Stroke(5.dp.toPx()), alpha = 0.6f)
			drawOutline(outline, prism, style = Stroke(3.5.dp.toPx()))
			drawOutline(outline, edge, style = Stroke(2.dp.toPx()))
		}
	}
}

/** Karte bzw. Knopf aus Glas auf einer Seite; [selected] bekommt eine Kante in der Akzentfarbe */
@Composable
internal fun Modifier.liquidCard(shape: Shape, selected: Boolean): Modifier {
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val background = scheme.background.copy(alpha = 1f)
	// Einstellung „Deckkraft“: Standard 55 % ist fast reines Weiß (dunkel: Anthrazit)
	val strength = (0.38f + LocalMegaDesign.current.glassOpacity).coerceIn(0.3f, 1f)
	val glass = if (dark) lerp(background, Color.White, if (selected) 0.27f else 0.2f) else Color.White
	val fill = Brush.verticalGradient(listOf(lerp(background, glass, strength), lerp(background, glass, strength * 0.7f)))
	val accent = scheme.primary.copy(alpha = if (selected) 0.6f else 0f)
	return this
		.then(
			if (dark) Modifier
			else Modifier.shadow(if (selected) 6.dp else 4.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.4f))
		)
		.clip(shape)
		.drawWithCache {
			val outline = shape.createOutline(size, layoutDirection, this)
			onDrawBehind {
				drawOutline(outline, fill)
				if (selected) drawOutline(outline, accent, style = Stroke(3.dp.toPx()))
			}
		}
		.liquidRim(shape)
}

/** Schwebende Fläche aus brechendem Glas über [backdrop]; ohne Liquid Glass eine normale Glas-Karte */
@Composable
fun Modifier.liquidPanel(backdrop: HazeState?, corner: Dp, minTint: Float = 0.45f, minFrost: Dp = 1.5.dp, selected: Boolean = false): Modifier {
	val shape = RoundedCornerShape(corner)
	val dark = MegaGlassDefaults.isDark()
	val tint = if (dark) lerp(MaterialTheme.colorScheme.background.copy(alpha = 1f), Color.White, 0.18f) else Color.White
	return Modifier.liquidSurfaceOrNull(backdrop, shape, corner, tint, minTint, minFrost)
		?.let { this.shadow(5.dp, shape, clip = false).then(it) }
		?: glassCard(shape, selected = selected, panel = true)
}
