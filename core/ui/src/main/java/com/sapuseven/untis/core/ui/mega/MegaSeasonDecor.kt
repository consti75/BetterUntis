package com.sapuseven.untis.core.ui.mega

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/*
 * MEGA Untis: Festtags-Deko, die an Leisten hängt.
 * Weihnachten: Tannengirlande mit roter Schleife, roten und goldenen Kugeln, Schleifen und kleinen Lichtern.
 * Silvester: Girlande aus goldenem und silbernem Lametta mit Sternen und Glitzer.
 * Die Girlande wird einmal als Bild gemalt und nur noch kopiert; nur die Lichter funkeln live.
 */

/**
 * Hängt eine Festtags-Girlande an die Unterkante (nur, wenn gerade eine Festtags-Optik aktiv ist).
 * [anchors] legt fest, wo die Girlande befestigt ist (x-Positionen in Pixeln); sonst gleichmäßig verteilt.
 * [lift] hebt sie ein Stück über die Unterkante.
 */
@Composable
fun Modifier.megaSeasonGarland(
	lift: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp(0f),
	anchors: ((width: Float, dp: Float) -> FloatArray)? = null,
): Modifier {
	val season = LocalMegaSeason.current ?: return this
	val time = rememberDecorTime()
	return this.drawWithCache {
		val dp = density
		val points = anchors?.invoke(size.width, dp) ?: evenAnchors(size.width, dp)
		val garland = GarlandCache.get(season, size.width, points, this)
		val top = size.height - garland.ropeTop - 1f * dp - lift.toPx()
		onDrawWithContent {
			drawContent()
			if (garland.image == null) return@onDrawWithContent
			drawImage(garland.image, topLeft = Offset(0f, top))
			drawLights(season, garland, top, time.value)
		}
	}
}

/** Kleiner Zweig in einer Ecke (Weihnachten: Stechpalme mit Beeren, Silvester: Sterne) */
@Composable
fun Modifier.megaSeasonSprig(atEnd: Boolean = false): Modifier {
	val season = LocalMegaSeason.current ?: return this
	return this.drawWithCache {
		onDrawWithContent {
			drawContent()
			val dp = density
			val x = if (atEnd) size.width - 22f * dp else 22f * dp
			when (season) {
				MegaSeason.CHRISTMAS -> drawHolly(x, -2f * dp, dp, mirrored = atEnd)
				MegaSeason.NEW_YEAR -> drawGlitterStars(x, -2f * dp, dp)
			}
		}
	}
}

/** Weihnachtsmütze schräg auf einem runden Symbol (z. B. dem Profilbild); [iconSize] = Größe des Symbols in der Mitte */
@Composable
fun Modifier.megaSeasonHat(iconSize: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp(24f)): Modifier {
	val season = LocalMegaSeason.current ?: return this
	if (season != MegaSeason.CHRISTMAS) return this
	return this.drawWithCache {
		onDrawWithContent {
			drawContent()
			drawSantaHat(size, iconSize.toPx(), density)
		}
	}
}

/** Kleine rote Schleife oben rechts auf der Kante (z. B. auf Kärtchen wie ein Geschenk); an Silvester ein goldener Stern */
@Composable
fun Modifier.megaSeasonBow(): Modifier {
	val season = LocalMegaSeason.current ?: return this
	return this.drawWithCache {
		onDrawWithContent {
			drawContent()
			val dp = density
			when (season) {
				MegaSeason.CHRISTMAS -> drawBow(size.width - 22f * dp, -5f * dp, dp, 1.15f)
				MegaSeason.NEW_YEAR -> drawStar(size.width - 20f * dp, -6f * dp, 6f * dp, Color(0xFFFFC107), dp)
			}
		}
	}
}

// ---------------------------------------------------------------- Zeit für funkelnde Lichter

@Composable
internal fun rememberDecorTime(): State<Float> {
	if (LocalMegaDesign.current.reducedEffects) return remember { mutableStateOf(0f) }
	val transition = rememberInfiniteTransition(label = "seasonDecor")
	return transition.animateFloat(
		initialValue = 0f,
		targetValue = 60f,
		animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart),
		label = "seasonDecorTime"
	)
}

// ---------------------------------------------------------------- Girlande

private class Garland(
	val image: ImageBitmap?,
	val ropeTop: Float,
	val lightX: FloatArray,
	val lightY: FloatArray,
)

private fun evenAnchors(width: Float, dp: Float): FloatArray {
	val swags = max(1, (width / (120f * dp)).roundToInt())
	return FloatArray(swags + 1) { width * it / swags }
}

/** Höhe des Seils an der Stelle [x] (durchhängend zwischen den Befestigungspunkten) */
private fun ropeY(x: Float, anchors: FloatArray, top: Float, dp: Float): Float {
	for (i in 0 until anchors.size - 1) {
		val a = anchors[i]
		val b = anchors[i + 1]
		if (x <= b || i == anchors.size - 2) {
			val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
			return top + sag(b - a, dp) * 4f * t * (1f - t)
		}
	}
	return top
}

private fun sag(span: Float, dp: Float) = min(24f * dp, span * 0.2f)

private object GarlandCache {
	private val cache = object : LinkedHashMap<String, Garland>(8, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Garland>?) = size > 8
	}

	fun get(season: MegaSeason, width: Float, anchors: FloatArray, density: Density): Garland {
		val key = season.name + ":" + width.roundToInt() + ":" + density.density + ":" +
				anchors.joinToString(",") { it.roundToInt().toString() }
		synchronized(cache) { cache[key]?.let { return it } }
		val garland = paint(season, width, anchors, density)
		synchronized(cache) { cache[key] = garland }
		return garland
	}

	private fun paint(season: MegaSeason, width: Float, anchors: FloatArray, density: Density): Garland {
		val dp = density.density
		val ropeTop = 22f * dp
		val maxSag = (0 until anchors.size - 1).maxOfOrNull { sag(anchors[it + 1] - anchors[it], dp) } ?: 0f
		val height = ropeTop + maxSag + 60f * dp
		val w = width.roundToInt()
		val h = height.roundToInt()
		if (w <= 0 || h <= 0) return Garland(null, ropeTop, FloatArray(0), FloatArray(0))

		val image = ImageBitmap(w, h)
		val random = Random(w * 31 + anchors.size)
		CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(w.toFloat(), h.toFloat())) {
			when (season) {
				MegaSeason.CHRISTMAS -> paintFir(width, anchors, ropeTop, dp, random)
				MegaSeason.NEW_YEAR -> paintTinsel(width, anchors, ropeTop, dp, random)
			}
		}

		// Lichter entlang des Seils, mal etwas über, mal etwas unter dem Seil
		val step = 19f * dp
		val n = max(0, ((width - 8f * dp) / step).toInt())
		val lx = FloatArray(n) { 10f * dp + it * step }
		val ly = FloatArray(n) {
			ropeY(lx[it], anchors, ropeTop, dp) + (when (it % 3) { 0 -> 5f; 1 -> -4f; else -> 1f }) * dp
		}
		return Garland(image, ropeTop, lx, ly)
	}
}

private val firBack = intArrayOf(0xFF0B3D20.toInt(), 0xFF124A28.toInt(), 0xFF1B5E20.toInt(), 0xFF0F4423.toInt())
private val firMid = intArrayOf(0xFF1E6B34.toInt(), 0xFF2E7D32.toInt(), 0xFF276B3A.toInt(), 0xFF338A3E.toInt())
private val firFront = intArrayOf(0xFF388E3C.toInt(), 0xFF43A047.toInt(), 0xFF5BAA5E.toInt(), 0xFF7CC47F.toInt())
internal val baubleColors = intArrayOf(0xFFD32F2F.toInt(), 0xFFFFB300.toInt(), 0xFFE8EAF0.toInt(), 0xFFB71C1C.toInt(), 0xFFFFC94D.toInt())

/**
 * Ein Tannenzweig: ein dünner Stiel, an dem links und rechts Nadeln wachsen (zur Spitze hin kürzer).
 * [len] und [needle] in Pixeln, [squash] staucht den Zweig in der Höhe.
 */
internal fun DrawScope.drawTwig(
	x0: Float, y0: Float, angle: Float, len: Float, needle: Float,
	colors: IntArray, stroke: Float, random: Random, dp: Float, squash: Float = 0.7f,
) {
	val dx = cos(angle)
	val dy = sin(angle) * squash
	val ex = x0 + dx * len
	val ey = y0 + dy * len
	drawLine(Color(0xFF4E342E).copy(alpha = 0.55f), Offset(x0, y0), Offset(ex, ey), stroke * 0.8f, StrokeCap.Round)
	var s = 1.2f * dp
	while (s < len) {
		val px = x0 + dx * s
		val py = y0 + dy * s
		val nl = needle * (1f - 0.4f * s / len)
		for (side in SIDES) {
			val a = angle + side * (0.8f + random.nextFloat() * 0.35f)
			drawLine(
				Color(colors[random.nextInt(colors.size)]),
				Offset(px, py), Offset(px + cos(a) * nl, py + sin(a) * nl * squash),
				stroke, StrokeCap.Round
			)
		}
		s += 1.5f * dp
	}
	drawLine(
		Color(colors[random.nextInt(colors.size)]),
		Offset(ex, ey), Offset(ex + dx * needle * 0.6f, ey + dy * needle * 0.6f),
		stroke, StrokeCap.Round
	)
}

private val SIDES = floatArrayOf(-1f, 1f)

private fun ropePath(width: Float, anchors: FloatArray, top: Float, dp: Float, dy: Float): Path = Path().apply {
	var x = -8f * dp
	moveTo(x, ropeY(x, anchors, top, dp) + dy)
	while (x < width + 8f * dp) {
		x += 3f * dp
		lineTo(x, ropeY(x, anchors, top, dp) + dy)
	}
}

private fun DrawScope.paintFir(width: Float, anchors: FloatArray, top: Float, dp: Float, random: Random) {
	// weicher Schatten unter der Girlande
	val shadow = ropePath(width, anchors, top, dp, 4f * dp)
	drawPath(shadow, Color.Black.copy(alpha = 0.07f), style = Stroke(20f * dp, cap = StrokeCap.Round))

	// Drei Schichten Tannenzweige: hinten dunkel und lang, vorne hell und kurz
	fun layer(spacing: Float, minLen: Float, maxLen: Float, needle: Float, colors: IntArray, stroke: Float) {
		var x = -12f * dp
		while (x < width + 12f * dp) {
			val y = ropeY(x, anchors, top, dp) + (random.nextFloat() - 0.5f) * 4f * dp
			val a = random.nextFloat() * 2f * PI.toFloat()
			drawTwig(
				x, y, a, (minLen + random.nextFloat() * (maxLen - minLen)) * dp, needle * dp,
				colors, stroke * dp, random, dp, 0.62f
			)
			x += spacing * dp
		}
	}
	layer(3.4f, 12f, 19f, 6.2f, firBack, 1.5f)
	layer(4.2f, 9f, 15f, 5.2f, firMid, 1.3f)
	layer(5.6f, 5f, 10f, 4.2f, firFront, 1.1f)

	// Schnee auf der Oberseite und ein paar Flocken in den Zweigen
	var sx = -2f * dp
	while (sx < width) {
		val y = ropeY(sx, anchors, top, dp) - (9f + random.nextFloat() * 4f) * dp
		val w = (4f + random.nextFloat() * 7f) * dp
		drawOval(Color.White.copy(alpha = 0.93f), Offset(sx, y), Size(w, w * 0.36f))
		sx += (5f + random.nextFloat() * 8f) * dp
	}
	repeat((width / (5f * dp)).toInt()) {
		val x = random.nextFloat() * width
		val y = ropeY(x, anchors, top, dp) + (random.nextFloat() - 0.6f) * 22f * dp
		drawCircle(Color.White.copy(alpha = 0.75f), (0.6f + random.nextFloat() * 0.8f) * dp, Offset(x, y))
	}

	// Rotes Samtband, das sich um die Girlande wickelt (nur die vorderen Stücke sind zu sehen)
	val period = 54f * dp
	val amp = 8f * dp
	var prev: Offset? = null
	var x = -period
	while (x < width + period) {
		val phase = 2f * PI.toFloat() * x / period
		val front = cos(phase)
		val p = Offset(x, ropeY(x, anchors, top, dp) + sin(phase) * amp)
		if (front > 0f && prev != null) {
			val wRib = 6.5f * dp * (0.45f + 0.55f * front)
			drawLine(Color(0xFF7F0000), prev + Offset(0f, 0.9f * dp), p + Offset(0f, 0.9f * dp), wRib + 1.6f * dp, StrokeCap.Round)
			drawLine(Color(0xFFC62828), prev, p, wRib, StrokeCap.Round)
			drawLine(Color(0xFFEF5350).copy(alpha = 0.85f), prev - Offset(0f, wRib * 0.22f), p - Offset(0f, wRib * 0.22f), wRib * 0.28f, StrokeCap.Round)
			drawLine(Color(0xFFFFD54F).copy(alpha = 0.7f), prev + Offset(0f, wRib * 0.42f), p + Offset(0f, wRib * 0.42f), 0.7f * dp, StrokeCap.Round)
		}
		prev = if (front > 0f) p else null
		x += 1.4f * dp
	}

	// Beeren-Grüppchen und Tannenzapfen
	for (i in 0 until anchors.size - 1) {
		val a = anchors[i]
		val b = anchors[i + 1]
		if (b - a > 80f * dp) {
			for ((t, ang) in listOf(0.2f to -12f, 0.8f to 14f)) {
				val cx = a + (b - a) * t
				drawPineCone(cx, ropeY(cx, anchors, top, dp) + 1f * dp, dp, ang)
			}
			for (t in floatArrayOf(0.38f, 0.62f)) {
				val cx = a + (b - a) * t
				drawBerries(cx, ropeY(cx, anchors, top, dp) - 3f * dp, dp)
			}
		}
	}

	// Große glänzende Kugeln an den tiefsten Stellen, kleinere daneben
	for (i in 0 until anchors.size - 1) {
		val a = anchors[i]
		val b = anchors[i + 1]
		val mid = (a + b) / 2f
		val big = i % 2 == 0
		drawShinyBauble(
			mid, ropeY(mid, anchors, top, dp) + 4f * dp, (if (big) 12f else 7f) * dp, (if (big) 10f else 8.5f) * dp,
			Color(baubleColors[i % baubleColors.size]), dp
		)
		if (b - a > 110f * dp) {
			for ((k, t) in floatArrayOf(0.3f, 0.7f).withIndex()) {
				val bx = a + (b - a) * t
				drawShinyBauble(
					bx, ropeY(bx, anchors, top, dp) + 5f * dp, (3f + k * 3f) * dp, 5.5f * dp,
					Color(baubleColors[(i + 2 + k) % baubleColors.size]), dp
				)
			}
		}
	}

	// Stechpalme und große Schleife an den Befestigungspunkten
	for (ax in anchors) {
		if (ax < 6f * dp || ax > width - 6f * dp) continue
		drawHolly(ax, top - 4f * dp, dp * 1.15f, mirrored = false)
		drawBow(ax, top - 12f * dp, dp, 1.7f)
	}
}

/** Drei rote Beeren mit zwei kleinen Blättchen */
internal fun DrawScope.drawBerries(x: Float, y: Float, dp: Float) {
	drawOval(Color(0xFF1B5E20), Offset(x - 7f * dp, y - 1.5f * dp), Size(6f * dp, 3f * dp))
	drawOval(Color(0xFF1B5E20), Offset(x + 1f * dp, y - 1.5f * dp), Size(6f * dp, 3f * dp))
	for ((dx, dy) in BERRY_POS) {
		val c = Offset(x + dx * dp, y + dy * dp)
		drawCircle(Color(0xFF8E0000), 2.6f * dp, c + Offset(0.3f * dp, 0.4f * dp))
		drawCircle(Color(0xFFD32F2F), 2.3f * dp, c)
		drawCircle(Color.White.copy(alpha = 0.6f), 0.75f * dp, c + Offset(-0.8f * dp, -0.8f * dp))
	}
}

private val BERRY_POS = listOf(0f to 0f, -2.8f to 2.6f, 2.8f to 2.6f)

/** Tannenzapfen mit Schuppen und etwas Schnee an der Spitze; [y] ist die Oberkante */
internal fun DrawScope.drawPineCone(x: Float, y: Float, dp: Float, angle: Float) {
	rotate(angle, Offset(x, y)) {
		drawOval(Color(0xFF3E2723), Offset(x - 3.6f * dp, y), Size(7.2f * dp, 11f * dp))
		for (row in 0 until 5) {
			val ry = y + (0.9f + row * 1.95f) * dp
			val half = (3.1f - kotlin.math.abs(row - 1.5f) * 0.5f) * dp
			for (k in -1..1) {
				drawOval(
					Color(if ((row + k) % 2 == 0) 0xFF8D6E63 else 0xFF795548),
					Offset(x + k * half * 0.62f - 1.5f * dp, ry), Size(3f * dp, 2f * dp)
				)
			}
		}
		drawOval(Color.White.copy(alpha = 0.9f), Offset(x - 2.8f * dp, y - 0.8f * dp), Size(5.6f * dp, 2.2f * dp))
	}
}

/** Glänzende Kugel mit goldener Kappe, Zierband und Lichtpunkt; [top] ist der Aufhängepunkt */
internal fun DrawScope.drawShinyBauble(x: Float, top: Float, string: Float, r: Float, color: Color, dp: Float) {
	val cy = top + string + r
	val capTop = cy - r - 2.6f * dp
	if (string > 1f * dp) drawLine(Color(0xFFD4AF37), Offset(x, top), Offset(x, capTop - 1.6f * dp), 0.9f * dp)
	drawCircle(Color(0xFFD4AF37), 1.3f * dp, Offset(x, capTop - 1.2f * dp), style = Stroke(0.8f * dp))
	val light = lerp(color, Color.White, 0.6f)
	val dark = lerp(color, Color.Black, 0.5f)
	drawCircle(
		Brush.radialGradient(listOf(light, color, dark), center = Offset(x - r * 0.35f, cy - r * 0.4f), radius = r * 1.7f),
		r, Offset(x, cy)
	)
	drawOval(
		lerp(color, Color(0xFFFFE082), 0.65f).copy(alpha = 0.85f),
		Offset(x - r * 0.93f, cy - r * 0.16f), Size(r * 1.86f, r * 0.32f), style = Stroke(0.75f * dp)
	)
	drawRoundRect(Color(0xFFC9A227), Offset(x - r * 0.3f, capTop), Size(r * 0.6f, 3f * dp), CornerRadius(0.8f * dp))
	drawLine(Color(0xFFFFE082), Offset(x - r * 0.22f, capTop + 0.9f * dp), Offset(x + r * 0.22f, capTop + 0.9f * dp), 0.6f * dp)
	drawOval(Color.White.copy(alpha = 0.78f), Offset(x - r * 0.64f, cy - r * 0.7f), Size(r * 0.46f, r * 0.3f))
}

/** Rote Schleife mit zwei Schlaufen und zwei Bändern; [y] ist die Oberkante */
internal fun DrawScope.drawBow(x: Float, y: Float, dp: Float, scale: Float) {
	val s = dp * scale
	val red = Color(0xFFD32F2F)
	val dark = Color(0xFF9A1B1B)
	val cy = y + 5f * s
	// Bänder
	val tails = Path().apply {
		moveTo(x - 1f * s, cy)
		lineTo(x - 5.5f * s, cy + 9f * s)
		lineTo(x - 3f * s, cy + 8.5f * s)
		lineTo(x, cy + 1f * s)
		lineTo(x + 3f * s, cy + 8.5f * s)
		lineTo(x + 5.5f * s, cy + 9f * s)
		lineTo(x + 1f * s, cy)
		close()
	}
	drawPath(tails, dark)
	// Schlaufen
	rotate(-18f, Offset(x - 4.5f * s, cy)) {
		drawOval(red, Offset(x - 9.5f * s, cy - 3.2f * s), Size(9f * s, 6.4f * s))
		drawOval(dark, Offset(x - 7.5f * s, cy - 1.4f * s), Size(4.5f * s, 2.8f * s))
		drawOval(Color.White.copy(alpha = 0.25f), Offset(x - 8.8f * s, cy - 2.6f * s), Size(4f * s, 1.6f * s))
	}
	rotate(18f, Offset(x + 4.5f * s, cy)) {
		drawOval(red, Offset(x + 0.5f * s, cy - 3.2f * s), Size(9f * s, 6.4f * s))
		drawOval(dark, Offset(x + 3f * s, cy - 1.4f * s), Size(4.5f * s, 2.8f * s))
		drawOval(Color.White.copy(alpha = 0.25f), Offset(x + 4.8f * s, cy - 2.6f * s), Size(4f * s, 1.6f * s))
	}
	drawCircle(Color(0xFFB71C1C), 2.4f * s, Offset(x, cy))
	drawCircle(Color.White.copy(alpha = 0.35f), 0.9f * s, Offset(x - 0.7f * s, cy - 0.7f * s))
}

private val tinselBack = intArrayOf(0xFFB8860B.toInt(), 0xFFC9A227.toInt(), 0xFF9E9E9E.toInt(), 0xFFA1887F.toInt())
private val tinselColors = intArrayOf(0xFFFFD54F.toInt(), 0xFFFFC107.toInt(), 0xFFFFE082.toInt(), 0xFFE0E0E0.toInt(), 0xFFBDBDBD.toInt(), 0xFFFFF8E1.toInt())
internal val partyColors = intArrayOf(0xFFFFC107.toInt(), 0xFFE0E0E0.toInt(), 0xFFEC407A.toInt(), 0xFF42A5F5.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt())

private fun DrawScope.paintTinsel(width: Float, anchors: FloatArray, top: Float, dp: Float, random: Random) {
	val shadow = ropePath(width, anchors, top, dp, 4f * dp)
	drawPath(shadow, Color.Black.copy(alpha = 0.07f), style = Stroke(18f * dp, cap = StrokeCap.Round))

	// Lametta: viele glänzende Fäden in Gold und Silber, hinten dunkler, vorne heller
	fun strands(step: Float, count: Int, minLen: Float, maxLen: Float, colors: IntArray, stroke: Float) {
		var x = -6f * dp
		while (x < width + 6f * dp) {
			val y = ropeY(x, anchors, top, dp)
			repeat(count) {
				val a = random.nextFloat() * 2f * PI.toFloat()
				val len = (minLen + random.nextFloat() * (maxLen - minLen)) * dp
				drawLine(
					Color(colors[random.nextInt(colors.size)]).copy(alpha = 0.8f + random.nextFloat() * 0.2f),
					Offset(x, y), Offset(x + cos(a) * len, y + sin(a) * len * 0.8f),
					stroke * dp, StrokeCap.Round
				)
			}
			x += step * dp
		}
	}
	strands(1.3f, 6, 5f, 12f, tinselBack, 1.1f)
	strands(1.2f, 6, 3f, 9f, tinselColors, 0.95f)
	strands(2.4f, 3, 2f, 5f, intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFF8E1.toInt()), 0.8f)

	// Nachtblaues Folienband, um das Lametta gewickelt
	val period = 50f * dp
	val amp = 7f * dp
	var prev: Offset? = null
	var x = -period
	while (x < width + period) {
		val phase = 2f * PI.toFloat() * x / period
		val front = cos(phase)
		val p = Offset(x, ropeY(x, anchors, top, dp) + sin(phase) * amp)
		if (front > 0f && prev != null) {
			val wRib = 5f * dp * (0.45f + 0.55f * front)
			drawLine(Color(0xFF0D1440), prev + Offset(0f, 0.8f * dp), p + Offset(0f, 0.8f * dp), wRib + 1.4f * dp, StrokeCap.Round)
			drawLine(Color(0xFF283593), prev, p, wRib, StrokeCap.Round)
			drawLine(Color(0xFFC5CAE9).copy(alpha = 0.8f), prev - Offset(0f, wRib * 0.22f), p - Offset(0f, wRib * 0.22f), wRib * 0.25f, StrokeCap.Round)
		}
		prev = if (front > 0f) p else null
		x += 1.4f * dp
	}

	for (i in 0 until anchors.size - 1) {
		val a = anchors[i]
		val b = anchors[i + 1]
		val mid = (a + b) / 2f
		val y = ropeY(mid, anchors, top, dp)
		// Discokugel an der tiefsten Stelle
		drawDiscoBall(mid, y + 3f * dp, (if (i % 2 == 0) 12f else 7f) * dp, 9f * dp, dp, i)
		// Luftschlangen-Kringel und Sterne daneben
		if (b - a > 90f * dp) {
			for ((k, t) in floatArrayOf(0.22f, 0.78f).withIndex()) {
				val sx = a + (b - a) * t
				drawCurl(sx, ropeY(sx, anchors, top, dp), 22f * dp, Color(partyColors[(i + k + 2) % partyColors.size]), dp)
			}
			for ((k, t) in floatArrayOf(0.36f, 0.64f).withIndex()) {
				val sx = a + (b - a) * t
				val sy = ropeY(sx, anchors, top, dp)
				val len = (5f + k * 4f) * dp
				drawLine(Color(0xFFE0E0E0), Offset(sx, sy), Offset(sx, sy + len), 0.8f * dp)
				drawStar(sx, sy + len, (4f + k) * dp, Color(if (k == 0) 0xFFFFC107 else 0xFFE0E0E0), dp)
			}
		}
	}
	// Goldene Rosetten an den Befestigungspunkten
	for (ax in anchors) {
		if (ax < 6f * dp || ax > width - 6f * dp) continue
		drawRosette(ax, top - 2f * dp, 9f * dp, dp)
	}
}

/** Luftschlange: ein Kringel, der nach unten hängt */
internal fun DrawScope.drawCurl(x: Float, y: Float, len: Float, color: Color, dp: Float) {
	var px = x
	var py = y
	val steps = 22
	for (k in 1..steps) {
		val t = k / steps.toFloat()
		val nx = x + sin(t * 11f) * 3.8f * dp * (0.6f + t * 0.6f)
		val ny = y + t * len
		drawLine(lerp(color, Color.Black, 0.25f), Offset(px, py + 0.6f * dp), Offset(nx, ny + 0.6f * dp), 1.9f * dp, StrokeCap.Round)
		drawLine(color, Offset(px, py), Offset(nx, ny), 1.5f * dp, StrokeCap.Round)
		px = nx
		py = ny
	}
}

/** Goldene Folien-Rosette (Fächer-Stern) mit silberner Mitte */
internal fun DrawScope.drawRosette(x: Float, y: Float, r: Float, dp: Float) {
	val cy = y + r
	for (k in 0 until 12) {
		val a = k * PI.toFloat() / 6f
		val tip = Offset(x + cos(a) * r, cy + sin(a) * r)
		val l = Offset(x + cos(a - 0.26f) * r * 0.45f, cy + sin(a - 0.26f) * r * 0.45f)
		val rr = Offset(x + cos(a + 0.26f) * r * 0.45f, cy + sin(a + 0.26f) * r * 0.45f)
		val path = Path().apply { moveTo(l.x, l.y); lineTo(tip.x, tip.y); lineTo(rr.x, rr.y); close() }
		drawPath(path, Color(if (k % 2 == 0) 0xFFFFC107 else 0xFFFFE082))
	}
	drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFBDBDBD)), center = Offset(x - r * 0.1f, cy - r * 0.1f), radius = r * 0.5f), r * 0.38f, Offset(x, cy))
}

/** Discokugel mit Spiegel-Plättchen; [top] ist der Aufhängepunkt */
internal fun DrawScope.drawDiscoBall(x: Float, top: Float, string: Float, r: Float, dp: Float, seed: Int) {
	val cy = top + string + r
	if (string > 1f * dp) drawLine(Color(0xFFBDBDBD), Offset(x, top), Offset(x, cy - r - 1.5f * dp), 0.9f * dp)
	drawCircle(
		Brush.radialGradient(
			listOf(Color(0xFFFAFAFA), Color(0xFFB0BEC5), Color(0xFF37474F)),
			center = Offset(x - r * 0.3f, cy - r * 0.35f), radius = r * 1.6f
		),
		r, Offset(x, cy)
	)
	val t = r / 3.6f
	val rnd = Random(seed * 7 + 3)
	var j = -r
	while (j < r) {
		var i = -r
		while (i < r) {
			val cx = i + t / 2f
			val cyy = j + t / 2f
			if (cx * cx + cyy * cyy < (r - t * 0.45f) * (r - t * 0.45f)) {
				val b = rnd.nextFloat()
				val c = when {
					b > 0.93f -> Color(0xFFB3E5FC)
					b > 0.87f -> Color(0xFFF8BBD0)
					else -> Color.White.copy(alpha = 0.06f + b * 0.4f)
				}
				drawRect(c, Offset(x + i + t * 0.1f, cy + j + t * 0.1f), Size(t * 0.8f, t * 0.8f))
			}
			i += t
		}
		j += t
	}
	drawRoundRect(Color(0xFF9E9E9E), Offset(x - r * 0.25f, cy - r - 2f * dp), Size(r * 0.5f, 2.6f * dp), CornerRadius(0.6f * dp))
	drawSparkle(x - r * 0.38f, cy - r * 0.42f, r * 0.75f, dp, 1f)
}

/** Funkeln: ein Lichtkreuz mit zwei kürzeren schrägen Strahlen */
internal fun DrawScope.drawSparkle(x: Float, y: Float, len: Float, dp: Float, alpha: Float) {
	if (alpha <= 0f) return
	val c = Color.White.copy(alpha = alpha)
	drawLine(c, Offset(x - len, y), Offset(x + len, y), 1f * dp, StrokeCap.Round)
	drawLine(c, Offset(x, y - len), Offset(x, y + len), 1f * dp, StrokeCap.Round)
	val d = len * 0.4f
	drawLine(c.copy(alpha = alpha * 0.7f), Offset(x - d, y - d), Offset(x + d, y + d), 0.8f * dp, StrokeCap.Round)
	drawLine(c.copy(alpha = alpha * 0.7f), Offset(x - d, y + d), Offset(x + d, y - d), 0.8f * dp, StrokeCap.Round)
	drawCircle(c, 1.1f * dp, Offset(x, y))
}

/** Fünfzackiger Stern, [y] ist die Oberkante */
internal fun DrawScope.drawStar(x: Float, y: Float, r: Float, color: Color, dp: Float) {
	val cy = y + r
	val path = Path()
	for (k in 0 until 10) {
		val rr = if (k % 2 == 0) r else r * 0.45f
		val a = -PI.toFloat() / 2f + k * PI.toFloat() / 5f
		val px = x + cos(a) * rr
		val py = cy + sin(a) * rr
		if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
	}
	path.close()
	drawPath(path, color)
	drawCircle(Color.White.copy(alpha = 0.55f), r * 0.18f, Offset(x - r * 0.15f, cy - r * 0.2f))
}

internal val lightColors = intArrayOf(
	0xFFFFE9A8.toInt(), 0xFFFF4D4D.toInt(), 0xFFFFE9A8.toInt(), 0xFF4CE07A.toInt(),
	0xFFFFE9A8.toInt(), 0xFF4DA3FF.toInt(), 0xFFFFE9A8.toInt(), 0xFFFFB13B.toInt()
)

private fun DrawScope.drawLights(season: MegaSeason, garland: Garland, top: Float, time: Float) {
	val dp = density
	for (i in garland.lightX.indices) {
		val tw = 0.5f + 0.5f * sin(time * TWINKLE + i * 1.7f)
		val x = garland.lightX[i]
		val y = top + garland.lightY[i]
		when (season) {
			MegaSeason.CHRISTMAS -> {
				val c = Color(lightColors[i % lightColors.size])
				drawCircle(c.copy(alpha = 0.10f + 0.16f * tw), 8f * dp, Offset(x, y))
				drawCircle(c.copy(alpha = 0.22f + 0.28f * tw), 4.2f * dp, Offset(x, y))
				drawCircle(c.copy(alpha = 0.75f + 0.25f * tw), 2.3f * dp, Offset(x, y))
				drawCircle(Color.White.copy(alpha = 0.5f + 0.4f * tw), 0.9f * dp, Offset(x - 0.5f * dp, y - 0.5f * dp))
			}
			MegaSeason.NEW_YEAR -> {
				// Glitzer: Lichtkreuze, die nacheinander aufblitzen
				val flash = max(0f, tw * 1.6f - 0.6f)
				drawSparkle(x, y, 4.5f * dp * flash, dp, 0.95f * flash)
			}
		}
	}
}

/** Funkel-Geschwindigkeit: genau 13 Schwingungen pro Minute, damit es beim Neustart der Zeit nicht springt */
internal const val TWINKLE = (2.0 * PI * 13.0 / 60.0).toFloat()

// ---------------------------------------------------------------- Zweige, Mütze

/** Stechpalme: zwei gezackte Blätter und drei rote Beeren */
internal fun DrawScope.drawHolly(x: Float, y: Float, dp: Float, mirrored: Boolean) {
	val dir = if (mirrored) -1f else 1f
	fun leaf(cx: Float, cy: Float, angle: Float) {
		rotate(angle, Offset(cx, cy)) {
			val path = Path().apply {
				val l = 11f * dp
				val w = 4.2f * dp
				moveTo(cx - l, cy)
				// gezackter Rand oben und unten
				for (k in 1..4) {
					val px = cx - l + k * (2f * l / 5f)
					lineTo(px - l / 5f, cy - w * (if (k % 2 == 0) 0.75f else 1f))
					lineTo(px, cy - w * 0.55f)
				}
				lineTo(cx + l, cy)
				for (k in 4 downTo 1) {
					val px = cx - l + k * (2f * l / 5f)
					lineTo(px, cy + w * 0.55f)
					lineTo(px - l / 5f, cy + w * (if (k % 2 == 0) 0.75f else 1f))
				}
				close()
			}
			drawPath(path, Color(0xFF1B5E20))
			drawLine(Color(0xFF4CAF50), Offset(cx - 9f * dp, cy), Offset(cx + 9f * dp, cy), 0.8f * dp)
		}
	}
	leaf(x - dir * 8f * dp, y + 4f * dp, if (mirrored) 25f else -25f)
	leaf(x + dir * 8f * dp, y + 4f * dp, if (mirrored) -20f else 20f)
	for ((dx, dy) in listOf(0f to 0f, -3.2f to 3f, 3.2f to 3f)) {
		val c = Offset(x + dx * dp, y + 4f * dp + dy * dp)
		drawCircle(Color(0xFFC62828), 2.9f * dp, c)
		drawCircle(Color.White.copy(alpha = 0.55f), 0.9f * dp, c + Offset(-0.9f * dp, -0.9f * dp))
	}
}

private fun DrawScope.drawGlitterStars(x: Float, y: Float, dp: Float) {
	drawStar(x, y - 3f * dp, 5.5f * dp, Color(0xFFFFC107), dp)
	drawStar(x + 9f * dp, y + 2f * dp, 3.5f * dp, Color(0xFFE0E0E0), dp)
}

/** Weihnachtsmütze oben rechts auf einem runden Symbol */
private fun DrawScope.drawSantaHat(size: Size, icon: Float, dp: Float) {
	val d = min(icon, min(size.width, size.height))
	val cx = size.width / 2f + d * 0.12f
	val top = size.height / 2f - d * 0.5f
	rotate(16f, Offset(cx, top + d * 0.2f)) {
		val w = d * 0.95f
		val hatH = d * 0.62f
		val baseY = top + d * 0.2f
		val body = Path().apply {
			moveTo(cx - w / 2f, baseY)
			quadraticTo(cx - w * 0.1f, baseY - hatH * 1.05f, cx + w * 0.42f, baseY - hatH * 0.55f)
			quadraticTo(cx + w * 0.2f, baseY - hatH * 0.35f, cx + w / 2f, baseY)
			close()
		}
		drawPath(body, Color(0xFFD32F2F))
		drawPath(Path().apply {
			moveTo(cx - w * 0.15f, baseY - hatH * 0.62f)
			quadraticTo(cx + w * 0.1f, baseY - hatH * 0.8f, cx + w * 0.38f, baseY - hatH * 0.56f)
		}, Color(0xFFFF6659).copy(alpha = 0.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * dp))
		// Pelzrand und Bommel
		drawRoundRect(
			Color.White, Offset(cx - w / 2f - 1.5f * dp, baseY - 2.6f * dp), Size(w + 3f * dp, 5.2f * dp),
			androidx.compose.ui.geometry.CornerRadius(2.6f * dp)
		)
		drawCircle(Color.White, 2.9f * dp, Offset(cx + w * 0.44f, baseY - hatH * 0.55f))
		drawCircle(Color(0xFFE0E0E0), 1.2f * dp, Offset(cx + w * 0.47f, baseY - hatH * 0.5f))
	}
}
