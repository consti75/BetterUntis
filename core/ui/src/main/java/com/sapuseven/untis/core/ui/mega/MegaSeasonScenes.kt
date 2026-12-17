package com.sapuseven.untis.core.ui.mega

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/*
 * MEGA Untis: Festtags-Deko, die auf jeder Seite etwas anders aussieht.
 *  - GARLAND:   Tannengirlande / Lametta-Girlande (Stundenplan)
 *  - ORNAMENTS: hängende, leicht schaukelnde Anhänger (Kugeln, Sterne, Zuckerstangen … / Sterne, Discokugeln)
 *  - BRANCHES:  Tannenzweige mit Kugeln in den Ecken / Luftschlangen und Konfetti aus den Ecken
 *  - LIGHTS:    Lichterkette mit bunten Birnchen / Wimpelkette
 * Dazu Schneehauben (bzw. Konfetti) auf Kärtchen und Stunden und Deko in den Pausen zwischen den Stunden.
 */

enum class MegaDecorStyle { GARLAND, ORNAMENTS, BRANCHES, LIGHTS }

/** Festtags-Deko an der Unterkante einer Leiste – je nach [style] eine andere Art */
@Composable
fun Modifier.megaSeasonTopDecor(style: MegaDecorStyle, calmStart: Dp = 0.dp): Modifier = when (style) {
	MegaDecorStyle.GARLAND -> megaSeasonGarland()
	MegaDecorStyle.ORNAMENTS -> megaSeasonOrnaments(calmStart)
	MegaDecorStyle.BRANCHES -> megaSeasonBranches()
	MegaDecorStyle.LIGHTS -> megaSeasonLights()
}

// ---------------------------------------------------------------- Hängende Anhänger

private enum class OrnamentKind { BAUBLE, STAR, SNOWFLAKE, CANDY, BELL, DISCO, SILVER_STAR, CONFETTI }

private class Ornament(
	val x: Float,
	val len: Float,
	val kind: OrnamentKind,
	val color: Color,
	val size: Float,
	val phase: Float,
	val swing: Float,
)

/**
 * Anhänger an Fäden unterschiedlicher Länge, die sanft schaukeln.
 * Links bis [calmStart] bleiben die Fäden kurz (z. B. damit eine Überschrift frei bleibt).
 */
@Composable
fun Modifier.megaSeasonOrnaments(calmStart: Dp = 0.dp): Modifier {
	val season = LocalMegaSeason.current ?: return this
	val time = rememberDecorTime()
	return this.drawWithCache {
		val dp = density
		val random = Random(size.width.roundToInt() + season.ordinal * 101)
		val calm = calmStart.toPx()
		val n = max(3, (size.width / (40f * dp)).toInt())
		val kinds = when (season) {
			MegaSeason.CHRISTMAS -> listOf(OrnamentKind.BAUBLE, OrnamentKind.STAR, OrnamentKind.BAUBLE, OrnamentKind.CANDY, OrnamentKind.SNOWFLAKE, OrnamentKind.BAUBLE, OrnamentKind.BELL)
			MegaSeason.NEW_YEAR -> listOf(OrnamentKind.DISCO, OrnamentKind.STAR, OrnamentKind.CONFETTI, OrnamentKind.BAUBLE, OrnamentKind.SILVER_STAR, OrnamentKind.DISCO, OrnamentKind.BAUBLE)
		}
		val colors = when (season) {
			MegaSeason.CHRISTMAS -> baubleColors
			MegaSeason.NEW_YEAR -> intArrayOf(0xFFFFC107.toInt(), 0xFFE0E0E0.toInt(), 0xFF3949AB.toInt(), 0xFFFFD54F.toInt())
		}
		val lengths = floatArrayOf(14f, 34f, 22f, 44f, 10f, 28f, 38f, 18f)
		val items = List(n) { i ->
			val x = (i + 0.5f) * size.width / n + (random.nextFloat() - 0.5f) * 8f * dp
			val calmHere = x < calm
			Ornament(
				x = x,
				len = (if (calmHere) 3f + random.nextFloat() * 3f else lengths[i % lengths.size] + random.nextFloat() * 6f) * dp,
				kind = kinds[(i + random.nextInt(2)) % kinds.size],
				color = Color(colors[(i * 3 + 1) % colors.size]),
				size = (if (calmHere) 0.75f else 0.9f + random.nextFloat() * 0.25f),
				phase = random.nextFloat() * 6.28f,
				swing = 3f + random.nextFloat() * 4f,
			)
		}
		val candy = Path().apply {
			moveTo(-6.5f * dp, 5f * dp)
			arcTo(androidx.compose.ui.geometry.Rect(-6.5f * dp, 1.5f * dp, 0.5f * dp, 8.5f * dp), 180f, 180f, false)
			lineTo(0.5f * dp, 22f * dp)
		}
		val bell = Path().apply {
			moveTo(-2f * dp, 1f * dp)
			cubicTo(-6.5f * dp, 2f * dp, -5f * dp, 9f * dp, -8.5f * dp, 13f * dp)
			lineTo(8.5f * dp, 13f * dp)
			cubicTo(5f * dp, 9f * dp, 6.5f * dp, 2f * dp, 2f * dp, 1f * dp)
			close()
		}
		onDrawWithContent {
			drawContent()
			val y0 = size.height
			// Band, an dem alles hängt
			when (season) {
				MegaSeason.CHRISTMAS -> {
					drawLine(Color(0xFF7F0000), Offset(0f, y0 + 0.8f * dp), Offset(size.width, y0 + 0.8f * dp), 3.4f * dp)
					drawLine(Color(0xFFC62828), Offset(0f, y0), Offset(size.width, y0), 2.6f * dp)
					drawLine(Color(0xFFFFD54F).copy(alpha = 0.75f), Offset(0f, y0 - 0.5f * dp), Offset(size.width, y0 - 0.5f * dp), 0.6f * dp)
				}
				MegaSeason.NEW_YEAR -> {
					drawLine(Color(0xFFB8860B), Offset(0f, y0 + 0.6f * dp), Offset(size.width, y0 + 0.6f * dp), 2.2f * dp)
					drawLine(Color(0xFFFFD54F), Offset(0f, y0), Offset(size.width, y0), 1.4f * dp)
				}
			}
			val t = time.value
			items.forEachIndexed { i, o ->
				val angle = sin(t * SWING + o.phase) * o.swing
				withTransform({
					translate(o.x, y0)
					rotate(angle, Offset.Zero)
				}) {
					drawOrnament(o, dp, candy, bell, i)
				}
				if (season == MegaSeason.NEW_YEAR) {
					val tw = 0.5f + 0.5f * sin(t * TWINKLE + i * 2.3f)
					val flash = max(0f, tw * 1.8f - 0.8f)
					drawSparkle(o.x + 4f * dp, y0 + o.len + 4f * dp, 4f * dp * flash, dp, flash)
				}
			}
		}
	}
}

private const val SWING = (2.0 * PI * 11.0 / 60.0).toFloat()

private fun DrawScope.drawOrnament(o: Ornament, dp: Float, candy: Path, bell: Path, index: Int) {
	val len = o.len
	val s = o.size
	val stringColor = if (o.kind == OrnamentKind.DISCO || o.kind == OrnamentKind.SILVER_STAR) Color(0xFFBDBDBD) else Color(0xFFD4AF37)
	drawCircle(stringColor, 1.2f * dp, Offset(0f, 1f * dp), style = Stroke(0.7f * dp))
	when (o.kind) {
		OrnamentKind.BAUBLE -> drawShinyBauble(0f, 0f, len, 8.5f * dp * s, o.color, dp)
		OrnamentKind.DISCO -> drawDiscoBall(0f, 0f, len, 9f * dp * s, dp, index)
		OrnamentKind.STAR, OrnamentKind.SILVER_STAR -> {
			drawLine(stringColor, Offset.Zero, Offset(0f, len), 0.9f * dp)
			val c = if (o.kind == OrnamentKind.STAR) Color(0xFFFFC107) else Color(0xFFE0E0E0)
			drawStar(0f, len + 0.5f * dp, 9.5f * dp * s, lerp(c, Color.Black, 0.3f), dp)
			drawStar(0f, len, 9f * dp * s, c, dp)
		}
		OrnamentKind.SNOWFLAKE -> {
			drawLine(stringColor, Offset.Zero, Offset(0f, len), 0.9f * dp)
			val r = 9f * dp * s
			val c = Offset(0f, len + r)
			for (pass in 0..1) {
				val color = if (pass == 0) Color(0xFF64B5F6) else Color.White
				val w = (if (pass == 0) 2.6f else 1.3f) * dp
				for (k in 0 until 6) {
					val a = k * PI.toFloat() / 3f + PI.toFloat() / 2f
					val tip = c + Offset(cos(a) * r, sin(a) * r)
					drawLine(color, c, tip, w, StrokeCap.Round)
					val m = c + Offset(cos(a) * r * 0.55f, sin(a) * r * 0.55f)
					for (side in floatArrayOf(-0.7f, 0.7f)) {
						drawLine(color, m, m + Offset(cos(a + side) * r * 0.32f, sin(a + side) * r * 0.32f), w, StrokeCap.Round)
					}
				}
			}
		}
		OrnamentKind.CANDY -> {
			drawLine(stringColor, Offset.Zero, Offset(0f, len), 0.9f * dp)
			translate(3f * dp, len - 1.5f * dp) {
				drawPath(candy, Color(0xFF9E9E9E).copy(alpha = 0.5f), style = Stroke(4.2f * dp, cap = StrokeCap.Round))
				drawPath(candy, Color.White, style = Stroke(3.4f * dp, cap = StrokeCap.Round))
				drawPath(
					candy, Color(0xFFD32F2F),
					style = Stroke(3.4f * dp, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.4f * dp, 2.4f * dp)))
				)
			}
		}
		OrnamentKind.BELL -> {
			drawLine(stringColor, Offset.Zero, Offset(0f, len), 0.9f * dp)
			translate(0f, len) {
				drawCircle(Color(0xFF8D6E00), 2f * dp, Offset(0f, 13.5f * dp))
				drawPath(
					bell,
					Brush.linearGradient(
						listOf(Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFF8D6E00)),
						start = Offset(-8f * dp, 0f), end = Offset(8f * dp, 13f * dp)
					)
				)
				drawLine(Color(0xFFFFF3C4), Offset(-8f * dp, 12.6f * dp), Offset(8f * dp, 12.6f * dp), 1f * dp, StrokeCap.Round)
				drawBow(0f, -3.5f * dp, dp, 0.75f)
			}
		}
		OrnamentKind.CONFETTI -> {
			drawLine(stringColor, Offset.Zero, Offset(0f, len + 16f * dp), 0.8f * dp)
			for (k in 0 until 6) {
				val y = len + k * 3.2f * dp
				val c = Color(partyColors[(index + k) % partyColors.size])
				rotate(if (k % 2 == 0) 25f else -25f, Offset(0f, y)) {
					drawRect(c, Offset(-1.6f * dp, y - 1.1f * dp), Size(3.2f * dp, 2.2f * dp))
				}
			}
		}
	}
}

// ---------------------------------------------------------------- Zweige in den Ecken

private class Corner(val image: ImageBitmap, val glints: FloatArray)

private object CornerCache {
	private val cache = HashMap<String, Corner>()

	fun get(season: MegaSeason, density: Density): Corner {
		val key = season.name + ":" + density.density
		synchronized(cache) { cache[key]?.let { return it } }
		val dp = density.density
		val w = (170f * dp).roundToInt()
		val h = (116f * dp).roundToInt()
		val image = ImageBitmap(w, h)
		val random = Random(77 + season.ordinal)
		var glints = FloatArray(0)
		CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(w.toFloat(), h.toFloat())) {
			glints = when (season) {
				MegaSeason.CHRISTMAS -> paintCornerFir(dp, random)
				MegaSeason.NEW_YEAR -> paintCornerParty(dp, random)
			}
		}
		val corner = Corner(image, glints)
		synchronized(cache) { cache[key] = corner }
		return corner
	}
}

private fun bezier(p0: Offset, c: Offset, p1: Offset, t: Float): Offset {
	val u = 1f - t
	return p0 * (u * u) + c * (2f * u * t) + p1 * (t * t)
}

private fun DrawScope.paintCornerFir(dp: Float, random: Random): FloatArray {
	val firBackC = intArrayOf(0xFF0B3D20.toInt(), 0xFF124A28.toInt(), 0xFF1B5E20.toInt())
	val firMidC = intArrayOf(0xFF1E6B34.toInt(), 0xFF2E7D32.toInt(), 0xFF338A3E.toInt())
	val firFrontC = intArrayOf(0xFF43A047.toInt(), 0xFF5BAA5E.toInt(), 0xFF7CC47F.toInt())

	fun bough(p0: Offset, c: Offset, p1: Offset, maxTwig: Float, minTwig: Float) {
		val stem = Path().apply { moveTo(p0.x, p0.y); quadraticTo(c.x, c.y, p1.x, p1.y) }
		drawPath(stem, Color(0xFF4E342E), style = Stroke(2.6f * dp, cap = StrokeCap.Round))
		for ((layer, colors) in listOf(firBackC, firMidC, firFrontC).withIndex()) {
			val step = (3.2f + layer * 1.2f) * dp
			val length = (p1 - p0).getDistance() * 1.1f
			val n = (length / step).toInt()
			for (k in 0..n) {
				val t = k / n.toFloat()
				val p = bezier(p0, c, p1, t)
				val q = bezier(p0, c, p1, min(1f, t + 0.01f))
				val ang = atan2(q.y - p.y, q.x - p.x)
				val side = if (random.nextBoolean()) 1f else -1f
				val a = ang + side * (0.45f + random.nextFloat() * 0.9f)
				val len = (maxTwig + (minTwig - maxTwig) * t) * dp * (0.75f + random.nextFloat() * 0.25f) * (1f - layer * 0.22f)
				drawTwig(p.x, p.y, a, len, (6f - layer) * dp, colors, (1.5f - layer * 0.2f) * dp, random, dp, 0.9f)
			}
		}
		// Schnee obendrauf
		for (k in 0..14) {
			val p = bezier(p0, c, p1, k / 14f)
			val w = (5f + random.nextFloat() * 6f) * dp
			drawOval(Color.White.copy(alpha = 0.92f), Offset(p.x - w / 2f, p.y - (8f + random.nextFloat() * 3f) * dp), Size(w, w * 0.38f))
		}
	}

	val a0 = Offset(-10f * dp, 14f * dp)
	val ac = Offset(64f * dp, 6f * dp)
	val a1 = Offset(150f * dp, 32f * dp)
	val b0 = Offset(-6f * dp, 8f * dp)
	val bc = Offset(12f * dp, 44f * dp)
	val b1 = Offset(46f * dp, 80f * dp)
	bough(b0, bc, b1, 17f, 8f)
	bough(a0, ac, a1, 21f, 9f)

	drawPineCone(28f * dp, 24f * dp, dp, 12f)
	drawPineCone(38f * dp, 22f * dp, dp, -16f)
	val pa = bezier(a0, ac, a1, 0.66f)
	val pb = bezier(a0, ac, a1, 0.38f)
	val pc = bezier(b0, bc, b1, 0.62f)
	drawShinyBauble(pa.x, pa.y + 3f * dp, 18f * dp, 10.5f * dp, Color(0xFFD32F2F), dp)
	drawShinyBauble(pb.x, pb.y + 3f * dp, 8f * dp, 7.5f * dp, Color(0xFFFFB300), dp)
	drawShinyBauble(pc.x + 2f * dp, pc.y + 2f * dp, 5f * dp, 6.5f * dp, Color(0xFFE8EAF0), dp)
	drawBerries(118f * dp, bezier(a0, ac, a1, 0.85f).y - 2f * dp, dp)
	drawHolly(22f * dp, 8f * dp, dp * 1.2f, mirrored = false)
	drawBow(16f * dp, 4f * dp, dp, 1.8f)

	// Positionen der kleinen Lichter entlang der Zweige
	val pts = listOf(0.2f, 0.48f, 0.78f, 0.95f).map { bezier(a0, ac, a1, it) } + listOf(0.45f, 0.85f).map { bezier(b0, bc, b1, it) }
	return FloatArray(pts.size * 2) { if (it % 2 == 0) pts[it / 2].x else pts[it / 2].y + if (it % 4 == 1) 4f * dp else -3f * dp }
}

private fun DrawScope.paintCornerParty(dp: Float, random: Random): FloatArray {
	// Luftschlangen, die aus der Ecke fallen
	for (k in 0 until 6) {
		val base = (10f + k * 12f) * PI.toFloat() / 180f
		val length = (80f + random.nextFloat() * 60f) * dp
		val color = Color(partyColors[k % partyColors.size])
		val path = Path()
		var s = 0f
		while (s <= length) {
			val wig = sin(s / dp * 0.22f + k) * (2f + s / dp * 0.06f) * dp
			val px = -4f * dp + cos(base) * s - sin(base) * wig
			val py = 6f * dp + sin(base) * s + cos(base) * wig
			if (s == 0f) path.moveTo(px, py) else path.lineTo(px, py)
			s += 2f * dp
		}
		drawPath(path, lerp(color, Color.Black, 0.3f), style = Stroke(3.2f * dp, cap = StrokeCap.Round))
		drawPath(path, color, style = Stroke(2.4f * dp, cap = StrokeCap.Round))
		drawPath(path, Color.White.copy(alpha = 0.45f), style = Stroke(0.7f * dp, cap = StrokeCap.Round))
	}
	// Konfetti im Fächer
	repeat(55) {
		val r = (12f + random.nextFloat() * 120f) * dp
		val a = random.nextFloat() * 1.35f
		val x = cos(a) * r
		val y = 4f * dp + sin(a) * r * 0.75f
		val c = Color(partyColors[random.nextInt(partyColors.size)])
		if (random.nextFloat() < 0.35f) {
			drawCircle(c, (1.2f + random.nextFloat()) * dp, Offset(x, y))
		} else {
			rotate(random.nextFloat() * 180f, Offset(x, y)) {
				drawRect(c, Offset(x - 1.8f * dp, y - 1f * dp), Size(3.6f * dp, 2f * dp))
			}
		}
	}
	drawStar(70f * dp, 24f * dp, 8f * dp, Color(0xFFFFC107), dp)
	drawStar(40f * dp, 54f * dp, 5f * dp, Color(0xFFE0E0E0), dp)
	drawStar(112f * dp, 46f * dp, 4.5f * dp, Color(0xFFFFD54F), dp)
	drawRosette(14f * dp, -2f * dp, 11f * dp, dp)
	return floatArrayOf(70f * dp, 32f * dp, 40f * dp, 59f * dp, 112f * dp, 50f * dp, 96f * dp, 20f * dp, 24f * dp, 40f * dp)
}

/** Tannenzweige (bzw. Luftschlangen) hängen links und rechts über die Unterkante */
@Composable
fun Modifier.megaSeasonBranches(): Modifier {
	val season = LocalMegaSeason.current ?: return this
	val time = rememberDecorTime()
	return this.drawWithCache {
		val corner = CornerCache.get(season, this)
		val dp = density
		onDrawWithContent {
			drawContent()
			val y = size.height - 14f * dp
			for (mirror in 0..1) {
				withTransform({
					if (mirror == 1) scale(-1f, 1f, Offset(size.width / 2f, 0f))
					translate(0f, y)
				}) {
					drawImage(corner.image)
					val t = time.value
					val g = corner.glints
					for (k in 0 until g.size / 2) {
						val tw = 0.5f + 0.5f * sin(t * TWINKLE + k * 1.9f + mirror * 2f)
						when (season) {
							MegaSeason.CHRISTMAS -> {
								val c = Color(lightColors[(k * 3 + mirror) % lightColors.size])
								drawCircle(c.copy(alpha = 0.12f + 0.2f * tw), 6.5f * dp, Offset(g[k * 2], g[k * 2 + 1]))
								drawCircle(c.copy(alpha = 0.8f + 0.2f * tw), 2.1f * dp, Offset(g[k * 2], g[k * 2 + 1]))
							}
							MegaSeason.NEW_YEAR -> {
								val flash = max(0f, tw * 1.7f - 0.7f)
								drawSparkle(g[k * 2], g[k * 2 + 1], 4.5f * dp * flash, dp, flash)
							}
						}
					}
				}
			}
		}
	}
}

// ---------------------------------------------------------------- Lichterkette / Wimpelkette

/** Lichterkette mit bunten Birnchen (Weihnachten) bzw. Wimpelkette (Silvester) unter der Leiste */
@Composable
fun Modifier.megaSeasonLights(): Modifier {
	val season = LocalMegaSeason.current ?: return this
	val time = rememberDecorTime()
	return this.drawWithCache {
		val dp = density
		val width = size.width
		val swags = max(2, (width / (95f * dp)).roundToInt())
		val anchors = FloatArray(swags + 1) { width * it / swags }
		val sagH = 11f * dp
		fun wireY(x: Float): Float {
			val i = min(swags - 1, max(0, (x / (width / swags)).toInt()))
			val t = ((x - anchors[i]) / (anchors[i + 1] - anchors[i])).coerceIn(0f, 1f)
			return sagH * 4f * t * (1f - t)
		}
		val wire = Path().apply {
			var x = 0f
			moveTo(0f, 0f)
			while (x < width) {
				x = min(width, x + 3f * dp)
				lineTo(x, wireY(x))
			}
		}
		val step = (if (season == MegaSeason.CHRISTMAS) 17f else 21f) * dp
		val count = max(0, ((width - step / 2f) / step).toInt())
		val bx = FloatArray(count) { step / 2f + it * step }
		val by = FloatArray(count) { wireY(bx[it]) }
		val slope = FloatArray(count) {
			val x = bx[it]
			(atan2(wireY(x + 1f * dp) - wireY(x - 1f * dp), 2f * dp) * 180f / PI.toFloat())
		}
		val bulb = Path().apply {
			moveTo(-1.5f * dp, 3.2f * dp)
			cubicTo(-3.8f * dp, 5.5f * dp, -3.6f * dp, 9.8f * dp, 0f, 12.8f * dp)
			cubicTo(3.6f * dp, 9.8f * dp, 3.8f * dp, 5.5f * dp, 1.5f * dp, 3.2f * dp)
			close()
		}
		val pennant = Path().apply {
			moveTo(-7.5f * dp, 0f)
			lineTo(7.5f * dp, 0f)
			lineTo(0f, 18f * dp)
			close()
		}
		val pennantColors = intArrayOf(0xFFFFC107.toInt(), 0xFFE0E0E0.toInt(), 0xFF3949AB.toInt(), 0xFFEC407A.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt())
		onDrawWithContent {
			drawContent()
			val t = time.value
			translate(0f, size.height - 1f * dp) {
				when (season) {
					MegaSeason.CHRISTMAS -> {
						drawPath(wire, Color(0xFF0F2A12), style = Stroke(1.8f * dp))
						for (i in 0 until count) {
							val tw = 0.5f + 0.5f * sin(t * TWINKLE + i * 1.3f)
							val c = Color(LIGHT_STRING[i % LIGHT_STRING.size])
							withTransform({
								translate(bx[i], by[i])
								rotate(slope[i] + if (i % 2 == 0) 14f else -14f, Offset.Zero)
							}) {
								drawCircle(c.copy(alpha = 0.06f + 0.12f * tw), 8f * dp, Offset(0f, 8.5f * dp))
								drawCircle(c.copy(alpha = 0.10f + 0.22f * tw), 5f * dp, Offset(0f, 8.5f * dp))
								drawPath(bulb, lerp(c, Color.White, 0.1f + 0.3f * tw))
								drawOval(Color.White.copy(alpha = 0.55f), Offset(-1.9f * dp, 5f * dp), Size(1.2f * dp, 3.4f * dp))
								drawRoundRect(Color(0xFF1E3B1E), Offset(-1.8f * dp, 0f), Size(3.6f * dp, 4f * dp), CornerRadius(0.7f * dp))
							}
						}
					}
					MegaSeason.NEW_YEAR -> {
						drawPath(wire, Color(0xFFB8860B), style = Stroke(1.6f * dp))
						for (i in 0 until count) {
							val c = Color(pennantColors[i % pennantColors.size])
							val sway = sin(t * SWING + i * 0.8f) * 5f
							withTransform({
								translate(bx[i], by[i])
								rotate(slope[i] + sway, Offset.Zero)
							}) {
								drawPath(pennant, lerp(c, Color.Black, 0.3f), style = Stroke(1.4f * dp))
								drawPath(pennant, c)
								drawLine(Color.White.copy(alpha = 0.45f), Offset(-5.5f * dp, 2f * dp), Offset(-0.5f * dp, 13f * dp), 1f * dp, StrokeCap.Round)
								drawCircle(Color.White.copy(alpha = 0.6f), 0.9f * dp, Offset(1.5f * dp, 4f * dp))
								drawCircle(Color.White.copy(alpha = 0.5f), 0.7f * dp, Offset(-0.5f * dp, 8f * dp))
							}
							val tw = 0.5f + 0.5f * sin(t * TWINKLE + i * 2.1f)
							val flash = max(0f, tw * 1.8f - 0.8f)
							drawSparkle(bx[i] + 2f * dp, by[i] + 12f * dp, 4f * dp * flash, dp, flash)
						}
					}
				}
			}
		}
	}
}

private val LIGHT_STRING = intArrayOf(
	0xFFFF4040.toInt(), 0xFF3DDC6B.toInt(), 0xFF3D8BFF.toInt(), 0xFFFFD43B.toInt(), 0xFFFF8F1F.toInt(), 0xFFFF5FC8.toInt()
)

// ---------------------------------------------------------------- Schneehauben / Konfetti

/**
 * Schneehaube auf der Oberkante eines Kärtchens oder einer Stunde (Weihnachten),
 * an Silvester ein paar Konfetti-Schnipsel. [corner] = Eckenrundung des Kärtchens.
 */
@Composable
fun Modifier.megaSeasonCap(corner: Dp = 4.dp): Modifier {
	val season = LocalMegaSeason.current ?: return this
	return this.drawWithCache {
		val dp = density
		val w = size.width
		val random = Random(w.roundToInt() * 13 + size.height.roundToInt())
		when (season) {
			MegaSeason.CHRISTMAS -> {
				val inset = min(corner.toPx() * 0.35f, w * 0.1f)
				// auf großen Kärtchen liegt auch mehr Schnee
				val k = if (corner >= 16.dp) 1.7f else 1f
				val path = Path()
				val left = inset - 1f * dp
				val right = w - inset + 1f * dp
				path.moveTo(left, 2.2f * dp * k)
				// Oberkante: unregelmäßige Hügel
				var x = left
				path.lineTo(left + 1f * dp, -0.6f * dp * k)
				while (x < right - 6f * dp) {
					val nx = min(right - 1f * dp, x + (5f + random.nextFloat() * 6f) * dp)
					val peak = -(1.6f + random.nextFloat() * 2.2f) * dp * k
					path.quadraticTo((x + nx) / 2f, peak, nx, -0.6f * dp * k)
					x = nx
				}
				path.lineTo(right, 2.2f * dp * k)
				// Unterkante mit ein paar Tropfen
				val drips = listOf(0.12f + random.nextFloat() * 0.1f, 0.45f + random.nextFloat() * 0.12f, 0.78f + random.nextFloat() * 0.1f)
				var bx = right
				for (d in drips.reversed()) {
					val dx = left + (right - left) * d
					val dw = (3f + random.nextFloat() * 2.5f) * dp * k
					val dh = (2.2f + random.nextFloat() * 2.6f) * dp * k
					path.lineTo(min(bx, dx + dw), 2.2f * dp * k)
					path.cubicTo(dx + dw * 0.6f, 2.2f * dp * k + dh * 1.3f, dx - dw * 0.6f, 2.2f * dp * k + dh * 1.3f, dx - dw, 2.2f * dp * k)
					bx = dx - dw
				}
				path.lineTo(left, 2.2f * dp * k)
				path.close()
				val sparkles = List(3) { Offset(left + random.nextFloat() * (right - left), -0.5f * dp + random.nextFloat() * 1.5f * dp) }
				onDrawWithContent {
					drawContent()
					translate(0f, 0.9f * dp) { drawPath(path, Color.Black.copy(alpha = 0.14f)) }
					drawPath(path, Color(0xFFF7FBFF))
					drawPath(path, Color(0xFFB3CDE0).copy(alpha = 0.7f), style = Stroke(0.6f * dp))
					for (p in sparkles) drawCircle(Color(0xFFBBDEFB), 0.7f * dp, p)
				}
			}
			MegaSeason.NEW_YEAR -> {
				val bits = List(7) {
					Triple(
						Offset(w * (0.06f + random.nextFloat() * 0.88f), (-2.5f + random.nextFloat() * 5f) * dp),
						Color(partyColors[random.nextInt(partyColors.size)]),
						random.nextFloat() * 180f
					)
				}
				onDrawWithContent {
					drawContent()
					bits.forEachIndexed { i, (p, c, a) ->
						if (i % 3 == 0) {
							drawCircle(c, 1.5f * dp, p)
						} else {
							rotate(a, p) { drawRect(c, Offset(p.x - 2.2f * dp, p.y - 1.1f * dp), Size(4.4f * dp, 2.2f * dp)) }
						}
					}
				}
			}
		}
	}
}

// ---------------------------------------------------------------- Pausen im Stundenplan

/**
 * Deko in einer Pause zwischen zwei Stunden, für eine Tages-Spalte
 * (Weihnachten: Lichterkette, Silvester: Wimpelkette bzw. Konfetti-Band).
 * Wird im Stundenplan hinter die Stunden gezeichnet und braucht keine Animation.
 */
fun DrawScope.drawMegaBreakDecor(season: MegaSeason, left: Float, top: Float, right: Float, bottom: Float, index: Int) {
	val dp = density
	val gap = bottom - top
	if (gap < 3f * dp || right - left < 12f * dp) return
	val small = gap < 13f * dp
	when (season) {
		MegaSeason.CHRISTMAS -> {
			if (small) {
				val cy = (top + bottom) / 2f
				drawLine(Color(0xFF1E3B1E), Offset(left + 2f * dp, cy), Offset(right - 2f * dp, cy), 0.9f * dp)
				val r = min(1.9f * dp, gap * 0.24f)
				var x = left + 5f * dp
				var k = index
				while (x < right - 3f * dp) {
					val c = Color(LIGHT_STRING[k % LIGHT_STRING.size])
					drawCircle(c.copy(alpha = 0.28f), r * 2.3f, Offset(x, cy))
					drawCircle(c, r, Offset(x, cy))
					drawCircle(Color.White.copy(alpha = 0.6f), r * 0.4f, Offset(x - r * 0.3f, cy - r * 0.3f))
					x += 8.5f * dp
					k++
				}
			} else {
				val y0 = top + 2.5f * dp
				val sagH = (gap - 13f * dp).coerceIn(1f * dp, 10f * dp)
				val l = left + 3f * dp
				val r = right - 3f * dp
				fun wy(x: Float): Float {
					val t = (x - l) / (r - l)
					return y0 + sagH * 4f * t * (1f - t)
				}
				var px = l
				while (px < r) {
					val nx = min(r, px + 3f * dp)
					drawLine(Color(0xFF1E3B1E), Offset(px, wy(px)), Offset(nx, wy(nx)), 1.1f * dp)
					px = nx
				}
				var x = l + 6f * dp
				var k = index
				while (x < r - 3f * dp) {
					val c = Color(LIGHT_STRING[k % LIGHT_STRING.size])
					val y = wy(x)
					drawCircle(c.copy(alpha = 0.16f), 6.5f * dp, Offset(x, y + 5f * dp))
					drawCircle(c.copy(alpha = 0.3f), 4f * dp, Offset(x, y + 5f * dp))
					drawRect(Color(0xFF1E3B1E), Offset(x - 1.2f * dp, y), Size(2.4f * dp, 2.6f * dp))
					drawOval(c, Offset(x - 2.2f * dp, y + 2.2f * dp), Size(4.4f * dp, 6.2f * dp))
					drawOval(Color.White.copy(alpha = 0.55f), Offset(x - 1.4f * dp, y + 3.2f * dp), Size(0.9f * dp, 2.4f * dp))
					x += 11f * dp
					k++
				}
				if (gap >= 20f * dp) {
					drawHolly(l + 6f * dp, top - 1f * dp, dp * 0.55f, mirrored = false)
					drawHolly(r - 6f * dp, top - 1f * dp, dp * 0.55f, mirrored = true)
				}
			}
		}
		MegaSeason.NEW_YEAR -> {
			if (small) {
				val cy = (top + bottom) / 2f
				val r = min(1.5f * dp, gap * 0.22f)
				var x = left + 4f * dp
				var k = index
				while (x < right - 3f * dp) {
					val c = Color(partyColors[k % partyColors.size])
					if (k % 2 == 0) drawCircle(c, r, Offset(x, cy + (if (k % 4 == 0) -1f else 1f) * r * 0.6f))
					else rotate(if (k % 3 == 0) 30f else -30f, Offset(x, cy)) {
						drawRect(c, Offset(x - r * 1.4f, cy - r * 0.7f), Size(r * 2.8f, r * 1.4f))
					}
					x += 6f * dp
					k++
				}
			} else {
				val y0 = top + 2f * dp
				val sagH = (gap - 14f * dp).coerceIn(0.5f * dp, 8f * dp)
				val l = left + 2f * dp
				val r = right - 2f * dp
				fun wy(x: Float): Float {
					val t = (x - l) / (r - l)
					return y0 + sagH * 4f * t * (1f - t)
				}
				var px = l
				while (px < r) {
					val nx = min(r, px + 3f * dp)
					drawLine(Color(0xFFB8860B), Offset(px, wy(px)), Offset(nx, wy(nx)), 1f * dp)
					px = nx
				}
				val ph = min(gap - sagH - 4f * dp, 11f * dp)
				var x = l + 6f * dp
				var k = index
				while (x < r - 4f * dp) {
					val c = Color(partyColors[k % partyColors.size])
					val y = wy(x)
					val path = Path().apply {
						moveTo(x - 4.2f * dp, y)
						lineTo(x + 4.2f * dp, y)
						lineTo(x, y + ph)
						close()
					}
					drawPath(path, c)
					drawLine(Color.White.copy(alpha = 0.45f), Offset(x - 2.8f * dp, y + 1.2f * dp), Offset(x - 0.4f * dp, y + ph * 0.7f), 0.8f * dp)
					x += 10f * dp
					k++
				}
			}
		}
	}
}
