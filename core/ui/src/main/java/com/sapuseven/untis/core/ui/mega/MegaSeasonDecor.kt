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
import androidx.compose.ui.graphics.Color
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
private fun rememberDecorTime(): State<Float> {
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

private fun sag(span: Float, dp: Float) = min(20f * dp, span * 0.22f)

private object GarlandCache {
	private val cache = object : LinkedHashMap<String, Garland>(8, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Garland>?) = size > 8
	}

	fun get(season: MegaSeason, width: Float, anchors: FloatArray, density: Density): Garland {
		val key = season.name + ":" + width.roundToInt() + ":" + anchors.joinToString(",") { it.roundToInt().toString() }
		synchronized(cache) { cache[key]?.let { return it } }
		val garland = paint(season, width, anchors, density)
		synchronized(cache) { cache[key] = garland }
		return garland
	}

	private fun paint(season: MegaSeason, width: Float, anchors: FloatArray, density: Density): Garland {
		val dp = density.density
		val ropeTop = 11f * dp
		val maxSag = (0 until anchors.size - 1).maxOfOrNull { sag(anchors[it + 1] - anchors[it], dp) } ?: 0f
		val height = ropeTop + maxSag + 38f * dp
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

		// Lichter entlang des Seils
		val step = 24f * dp
		val n = max(0, ((width - 8f * dp) / step).toInt())
		val lx = FloatArray(n) { 12f * dp + it * step }
		val ly = FloatArray(n) { ropeY(lx[it], anchors, ropeTop, dp) + (if (it % 2 == 0) 2.5f else -2f) * dp }
		return Garland(image, ropeTop, lx, ly)
	}
}

private val firDark = intArrayOf(0xFF1B5E20.toInt(), 0xFF1E4D2B.toInt(), 0xFF2E7D32.toInt())
private val firLight = intArrayOf(0xFF388E3C.toInt(), 0xFF43A047.toInt(), 0xFF4C8C4A.toInt(), 0xFF66BB6A.toInt())
private val baubleColors = intArrayOf(0xFFD32F2F.toInt(), 0xFFFFB300.toInt(), 0xFFC62828.toInt(), 0xFFE53935.toInt(), 0xFFFFCA28.toInt())

private fun DrawScope.paintFir(width: Float, anchors: FloatArray, top: Float, dp: Float, random: Random) {
	fun needles(step: Float, perPoint: Int, minLen: Float, maxLen: Float, colors: IntArray, stroke: Float) {
		var x = -4f * dp
		while (x < width + 4f * dp) {
			val y = ropeY(x, anchors, top, dp)
			repeat(perPoint) {
				val a = random.nextFloat() * 2f * PI.toFloat()
				val len = (minLen + random.nextFloat() * (maxLen - minLen)) * dp
				drawLine(
					Color(colors[random.nextInt(colors.size)]),
					Offset(x, y),
					Offset(x + cos(a) * len, y + sin(a) * len * 0.75f),
					stroke * dp, StrokeCap.Round
				)
			}
			x += step * dp
		}
	}
	// Hintere, dunkle Nadeln, dann hellere davor
	needles(1.6f, 6, 7f, 12f, firDark, 1.6f)
	needles(2.0f, 5, 5f, 9f, firLight, 1.3f)
	needles(3.4f, 3, 2.5f, 5f, intArrayOf(0xFF81C784.toInt(), 0xFF66BB6A.toInt()), 1f)

	// Etwas Schnee auf der Oberseite
	var sx = 4f * dp
	while (sx < width) {
		val y = ropeY(sx, anchors, top, dp) - (5f + random.nextFloat() * 4f) * dp
		drawLine(Color.White.copy(alpha = 0.75f), Offset(sx - 2.5f * dp, y), Offset(sx + 2.5f * dp, y - 0.6f * dp), 1.6f * dp, StrokeCap.Round)
		sx += (7f + random.nextFloat() * 6f) * dp
	}

	// Rote Schleife, um die Girlande gewickelt
	var rx = 6f * dp
	while (rx < width) {
		val y = ropeY(rx, anchors, top, dp)
		val from = Offset(rx - 5f * dp, y - 6f * dp)
		val to = Offset(rx + 5f * dp, y + 6f * dp)
		drawLine(Color(0xFFB71C1C), from, to, 3.2f * dp, StrokeCap.Round)
		drawLine(Color(0xFFE53935), from + Offset(0.6f * dp, -0.6f * dp), to + Offset(0.6f * dp, -0.6f * dp), 1.4f * dp, StrokeCap.Round)
		rx += 22f * dp
	}

	// Kugeln an den tiefsten Stellen, bei langen Bögen noch zwei kleine
	for (i in 0 until anchors.size - 1) {
		val a = anchors[i]
		val b = anchors[i + 1]
		val mid = (a + b) / 2f
		drawBauble(mid, ropeY(mid, anchors, top, dp), (6f + (i % 2) * 4f) * dp, 5.5f * dp, Color(baubleColors[i % baubleColors.size]), dp)
		if (b - a > 150f * dp) {
			for (t in floatArrayOf(0.27f, 0.73f)) {
				val x = a + (b - a) * t
				drawBauble(x, ropeY(x, anchors, top, dp), 3f * dp, 3.8f * dp, Color(baubleColors[(i + 1) % baubleColors.size]), dp)
			}
		}
	}

	// Schleifen an den Befestigungspunkten
	for (x in anchors) {
		if (x < 6f * dp || x > width - 6f * dp) continue
		drawBow(x, top - 9f * dp, dp, 1.25f)
	}
}

private fun DrawScope.drawBauble(x: Float, ropeY: Float, string: Float, r: Float, color: Color, dp: Float) {
	val cy = ropeY + string + r
	drawLine(Color(0xFFBFA14A), Offset(x, ropeY), Offset(x, cy - r), 0.9f * dp)
	drawRect(Color(0xFFD4AF37), Offset(x - r * 0.35f, cy - r - 2f * dp), Size(r * 0.7f, 2.4f * dp))
	drawCircle(color, r, Offset(x, cy))
	drawCircle(Color.Black.copy(alpha = 0.18f), r * 0.85f, Offset(x + r * 0.18f, cy + r * 0.18f))
	drawCircle(color, r * 0.78f, Offset(x - r * 0.08f, cy - r * 0.08f))
	drawCircle(Color.White.copy(alpha = 0.7f), r * 0.26f, Offset(x - r * 0.38f, cy - r * 0.38f))
}

/** Rote Schleife mit zwei Schlaufen und zwei Bändern; [y] ist die Oberkante */
private fun DrawScope.drawBow(x: Float, y: Float, dp: Float, scale: Float) {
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
	}
	rotate(18f, Offset(x + 4.5f * s, cy)) {
		drawOval(red, Offset(x + 0.5f * s, cy - 3.2f * s), Size(9f * s, 6.4f * s))
		drawOval(dark, Offset(x + 3f * s, cy - 1.4f * s), Size(4.5f * s, 2.8f * s))
	}
	drawCircle(Color(0xFFB71C1C), 2.4f * s, Offset(x, cy))
	drawCircle(Color.White.copy(alpha = 0.35f), 0.9f * s, Offset(x - 0.7f * s, cy - 0.7f * s))
}

private val tinselColors = intArrayOf(0xFFFFD54F.toInt(), 0xFFFFC107.toInt(), 0xFFFFE082.toInt(), 0xFFE0E0E0.toInt(), 0xFFBDBDBD.toInt(), 0xFFFFF8E1.toInt())
private val partyColors = intArrayOf(0xFFFFC107.toInt(), 0xFFE0E0E0.toInt(), 0xFFEC407A.toInt(), 0xFF42A5F5.toInt(), 0xFFAB47BC.toInt())

private fun DrawScope.paintTinsel(width: Float, anchors: FloatArray, top: Float, dp: Float, random: Random) {
	// Lametta: viele kurze glänzende Fäden in Gold und Silber
	var x = -3f * dp
	while (x < width + 3f * dp) {
		val y = ropeY(x, anchors, top, dp)
		repeat(5) {
			val a = random.nextFloat() * 2f * PI.toFloat()
			val len = (2.5f + random.nextFloat() * 4.5f) * dp
			drawLine(
				Color(tinselColors[random.nextInt(tinselColors.size)]).copy(alpha = 0.85f + random.nextFloat() * 0.15f),
				Offset(x, y), Offset(x + cos(a) * len, y + sin(a) * len),
				0.9f * dp, StrokeCap.Round
			)
		}
		x += 1.6f * dp
	}
	// Bunte Luftschlangen-Kringel und Sterne an den tiefsten Stellen
	for (i in 0 until anchors.size - 1) {
		val mid = (anchors[i] + anchors[i + 1]) / 2f
		val y = ropeY(mid, anchors, top, dp)
		val color = Color(partyColors[i % partyColors.size])
		// Luftschlange: kleine Spirale nach unten
		var py = y
		var px = mid
		for (k in 0 until 14) {
			val nx = mid + sin(k * 0.9f) * 3.5f * dp
			val ny = y + k * 1.6f * dp
			drawLine(color, Offset(px, py), Offset(nx, ny), 1.6f * dp, StrokeCap.Round)
			px = nx; py = ny
		}
		drawStar(mid, py + 1f * dp, 5f * dp, Color(0xFFFFC107), dp)
		if (anchors[i + 1] - anchors[i] > 150f * dp) {
			for (t in floatArrayOf(0.28f, 0.72f)) {
				val sx = anchors[i] + (anchors[i + 1] - anchors[i]) * t
				val sy = ropeY(sx, anchors, top, dp)
				drawLine(Color(0xFFE0E0E0), Offset(sx, sy), Offset(sx, sy + 5f * dp), 0.8f * dp)
				drawStar(sx, sy + 5f * dp, 3.4f * dp, Color(0xFFE0E0E0), dp)
			}
		}
	}
}

/** Fünfzackiger Stern, [y] ist die Oberkante */
private fun DrawScope.drawStar(x: Float, y: Float, r: Float, color: Color, dp: Float) {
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

private val lightColors = intArrayOf(0xFFFFE082.toInt(), 0xFFFF5252.toInt(), 0xFF69F0AE.toInt(), 0xFF40C4FF.toInt(), 0xFFFFD740.toInt())

private fun DrawScope.drawLights(season: MegaSeason, garland: Garland, top: Float, time: Float) {
	val dp = density
	for (i in garland.lightX.indices) {
		val tw = 0.5f + 0.5f * sin(time * 2.4f + i * 1.7f)
		val x = garland.lightX[i]
		val y = top + garland.lightY[i]
		when (season) {
			MegaSeason.CHRISTMAS -> {
				val c = Color(lightColors[i % lightColors.size])
				drawCircle(c.copy(alpha = 0.22f * tw), 4.5f * dp, Offset(x, y))
				drawCircle(c.copy(alpha = 0.55f + 0.45f * tw), 1.9f * dp, Offset(x, y))
			}
			MegaSeason.NEW_YEAR -> {
				// Glitzer: kurze Lichtkreuze, die nacheinander aufblitzen
				val flash = max(0f, tw * 1.6f - 0.6f)
				if (flash <= 0f) continue
				val len = 3.5f * dp * flash
				val c = Color.White.copy(alpha = 0.9f * flash)
				drawLine(c, Offset(x - len, y), Offset(x + len, y), 1f * dp, StrokeCap.Round)
				drawLine(c, Offset(x, y - len), Offset(x, y + len), 1f * dp, StrokeCap.Round)
			}
		}
	}
}

// ---------------------------------------------------------------- Zweige, Mütze

/** Stechpalme: zwei gezackte Blätter und drei rote Beeren */
private fun DrawScope.drawHolly(x: Float, y: Float, dp: Float, mirrored: Boolean) {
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
