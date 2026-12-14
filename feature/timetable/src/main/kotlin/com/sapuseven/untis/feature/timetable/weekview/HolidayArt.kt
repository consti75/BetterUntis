package com.sapuseven.untis.feature.timetable.weekview

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Bilder für Ferien und Feiertage im Stundenplan (MEGA Untis).
 * Das Thema wird aus dem Namen erkannt ("Weihnachtsferien", "Sommerferien" …).
 */
enum class HolidayTheme(
	/** Farbe des zarten Hintergrund-Verlaufs */
	val tint: Color,
	internal val motifs: List<Motif>,
	/** Kleine Streudeko im Hintergrund (Schneeflocken, Konfetti …) */
	internal val sprinkle: Motif?,
) {
	CHRISTMAS(Color(0xFFC62828), listOf(Motif.GIFT, Motif.CANDY_CANE, Motif.TREE, Motif.STAR, Motif.GIFT_GREEN, Motif.SNOWFLAKE), Motif.SNOWFLAKE),
	NEW_YEAR(Color(0xFF5E35B1), listOf(Motif.FIREWORK, Motif.STAR, Motif.FIREWORK, Motif.BALLOON), Motif.CONFETTI),
	WINTER(Color(0xFF1E88E5), listOf(Motif.SNOWMAN, Motif.SNOWFLAKE, Motif.STAR), Motif.SNOWFLAKE),
	CARNIVAL(Color(0xFFD81B60), listOf(Motif.BALLOON, Motif.CONFETTI_BIG, Motif.STAR), Motif.CONFETTI),
	EASTER(Color(0xFF7CB342), listOf(Motif.EGG, Motif.TULIP, Motif.EGG, Motif.FLOWER), Motif.DOT_FLOWER),
	SPRING(Color(0xFF43A047), listOf(Motif.FLOWER, Motif.TULIP, Motif.SUN), Motif.DOT_FLOWER),
	SUMMER(Color(0xFFFFB300), listOf(Motif.SUN, Motif.ICE_CREAM, Motif.WAVES, Motif.BEACH_BALL), Motif.SPARKLE),
	AUTUMN(Color(0xFFEF6C00), listOf(Motif.LEAF, Motif.PUMPKIN, Motif.LEAF_RED), Motif.SMALL_LEAF),
	HOLIDAY(Color(0xFF00897B), listOf(Motif.STAR, Motif.BALLOON, Motif.CONFETTI_BIG), Motif.SPARKLE);

	companion object {
		fun forName(name: String): HolidayTheme {
			val n = name.lowercase()
			return when {
				"weihnacht" in n || "heiligabend" in n || "heilig abend" in n || "christfest" in n || "advent" in n -> CHRISTMAS
				"neujahr" in n || "silvester" in n -> NEW_YEAR
				"fasching" in n || "fastnacht" in n || "karneval" in n || "rosenmontag" in n -> CARNIVAL
				"winter" in n -> WINTER
				"oster" in n || "karfreitag" in n -> EASTER
				"pfingst" in n || "fronleich" in n || "himmelf" in n || "christi h" in n || "frühling" in n || "fruehling" in n -> SPRING
				"sommer" in n -> SUMMER
				"herbst" in n -> AUTUMN
				else -> HOLIDAY
			}
		}
	}
}

internal enum class Motif {
	GIFT, GIFT_GREEN, CANDY_CANE, TREE, STAR, SNOWFLAKE, SNOWMAN,
	FIREWORK, BALLOON, CONFETTI, CONFETTI_BIG,
	EGG, TULIP, FLOWER, DOT_FLOWER,
	SUN, ICE_CREAM, WAVES, BEACH_BALL, SPARKLE,
	LEAF, LEAF_RED, SMALL_LEAF, PUMPKIN
}

/**
 * Zeichnet Hintergrund und Motive eines Ferientags.
 * @param textTop/textBottom Bereich (senkrecht), in dem der Name steht – dort wird nichts gemalt.
 * @param seed z. B. das Datum, damit jeder Tag etwas anders aussieht, aber immer gleich bleibt.
 */
internal fun DrawScope.drawHolidayArt(theme: HolidayTheme, seed: Long, textTop: Float, textBottom: Float, dark: Boolean) {
	val w = size.width
	val h = size.height
	if (w <= 0f || h <= 0f) return

	// Zarter Verlauf in der Themenfarbe
	drawRect(
		Brush.verticalGradient(
			listOf(theme.tint.copy(alpha = if (dark) 0.28f else 0.16f), theme.tint.copy(alpha = if (dark) 0.10f else 0.05f))
		)
	)

	// Streudeko (klein, blass) – nicht hinter dem Text
	theme.sprinkle?.let { sprinkle ->
		val small = min(w * 0.22f, 12.dp.toPx())
		var y = small
		var i = 0
		while (y < h - small / 2) {
			val r = rand(seed, i)
			val x = small / 2 + r * (w - small)
			if (y + small / 2 < textTop || y - small / 2 > textBottom || abs(x - w / 2) > w * 0.32f)
				drawMotifCached(sprinkle, Offset(x, y), small, rand(seed, i + 101), alpha = 0.45f)
			y += small * (2.2f + rand(seed, i + 57) * 1.6f)
			i++
		}
	}

	// Große Motive unterhalb des Namens
	val s = min(w * 0.62f, 46.dp.toPx())
	val step = s * 1.55f
	var y = maxOf(textBottom, 0f) + s * 0.85f
	var i = 0
	val shift = abs(seed).toInt()
	while (y + s / 2 < h) {
		val motif = theme.motifs[(i + shift) % theme.motifs.size]
		val wobble = (rand(seed, i + 7) - 0.5f) * w * 0.16f
		drawMotifCached(motif, Offset(w / 2 + wobble, y), s, rand(seed, i + 31))
		y += step
		i++
	}
}

/**
 * Schneller Weg für die Motive: Jedes Motiv wird nur einmal als kleines Bild gemalt und danach
 * nur noch kopiert. So muss das Handy beim Wischen durch Ferienwochen nicht jedes Mal
 * Hunderte Formen (Pfade, gestrichelte Linien …) neu berechnen.
 */
private fun DrawScope.drawMotifCached(motif: Motif, c: Offset, s: Float, r: Float, alpha: Float = 1f) {
	val sizePx = s.roundToInt()
	if (sizePx <= 0) return
	// Zufallswert auf wenige Stufen runden, damit sich die Bilder wiederverwenden lassen
	val step = (r * MOTIF_VARIANTS).toInt().coerceIn(0, MOTIF_VARIANTS - 1)
	val sprite = MotifSprites.get(motif, sizePx, step, alpha, density) ?: run {
		drawMotif(motif, c, s, r, alpha)
		return
	}
	val half = sprite.width / 2
	drawImage(sprite, topLeft = Offset((c.x - half).roundToInt().toFloat(), (c.y - half).roundToInt().toFloat()))
}

private const val MOTIF_VARIANTS = 12

/** Zwischenspeicher der fertig gemalten Motive (klein, wird bei Bedarf geleert) */
private object MotifSprites {
	private data class Key(val motif: Motif, val sizePx: Int, val step: Int, val alpha: Float)

	private const val MAX_ENTRIES = 96
	private val cache = object : LinkedHashMap<Key, ImageBitmap>(32, 0.75f, true) {
		override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?) = size > MAX_ENTRIES
	}

	fun get(motif: Motif, sizePx: Int, step: Int, alpha: Float, density: Float): ImageBitmap? {
		val key = Key(motif, sizePx, step, alpha)
		cache[key]?.let { return it }
		return try {
			// etwas Rand um das Motiv, falls ein Teil (Schleife, Strahlen) über das Quadrat hinausragt
			val side = (sizePx * SPRITE_SCALE).roundToInt().coerceAtLeast(1)
			val bitmap = ImageBitmap(side, side)
			val center = side / 2f
			CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(bitmap), Size(side.toFloat(), side.toFloat())) {
				drawMotif(motif, Offset(center, center), sizePx.toFloat(), (step + 0.5f) / MOTIF_VARIANTS, alpha)
			}
			cache[key] = bitmap
			bitmap
		} catch (_: Throwable) {
			null // z. B. zu wenig Speicher: dann wie früher direkt zeichnen
		}
	}

	private const val SPRITE_SCALE = 1.5f
}

/** Pseudo-Zufall 0..1, immer gleich für gleiche Eingaben */
private fun rand(seed: Long, i: Int): Float {
	var x = seed * 6364136223846793005L + i * 1442695040888963407L
	x = x xor (x ushr 33)
	x *= -0xae502812aa7333L
	x = x xor (x ushr 29)
	return ((x ushr 40) and 0xFFFFFF).toFloat() / 0xFFFFFF
}

private val RED = Color(0xFFE53935)
private val DARK_RED = Color(0xFFB71C1C)
private val GREEN = Color(0xFF2E7D32)
private val LIGHT_GREEN = Color(0xFF66BB6A)
private val GOLD = Color(0xFFFFC107)
private val WHITE = Color(0xFFFAFAFA)
private val ICE = Color(0xFF81D4FA)
private val BROWN = Color(0xFF6D4C41)
private val ORANGE = Color(0xFFFB8C00)
private val PINK = Color(0xFFF06292)
private val BLUE = Color(0xFF1E88E5)
private val PURPLE = Color(0xFF8E24AA)
private val CONFETTI_COLORS = listOf(RED, GOLD, BLUE, LIGHT_GREEN, PINK, PURPLE)

/** Zeichnet ein Motiv mit Mittelpunkt [c] in ein Quadrat der Kantenlänge [s] */
private fun DrawScope.drawMotif(motif: Motif, c: Offset, s: Float, r: Float, alpha: Float = 1f) {
	val left = c.x - s / 2
	val top = c.y - s / 2
	fun col(color: Color) = color.copy(alpha = color.alpha * alpha)

	when (motif) {
		Motif.GIFT, Motif.GIFT_GREEN -> {
			val box = if (motif == Motif.GIFT) RED else GREEN
			val ribbon = if (motif == Motif.GIFT) GOLD else RED
			val boxTop = top + s * 0.38f
			// Paket
			drawRoundRect(col(box), Offset(left + s * 0.12f, boxTop), Size(s * 0.76f, s * 0.58f), CornerRadius(s * 0.05f))
			// Deckel
			drawRoundRect(col(box.darken()), Offset(left + s * 0.06f, boxTop - s * 0.06f), Size(s * 0.88f, s * 0.16f), CornerRadius(s * 0.04f))
			// Band
			drawRect(col(ribbon), Offset(c.x - s * 0.06f, boxTop - s * 0.06f), Size(s * 0.12f, s * 0.64f))
			drawRect(col(ribbon), Offset(left + s * 0.12f, boxTop + s * 0.22f), Size(s * 0.76f, s * 0.1f))
			// Schleife
			val bow = Stroke(width = s * 0.07f)
			drawOval(col(ribbon), Offset(c.x - s * 0.3f, boxTop - s * 0.28f), Size(s * 0.3f, s * 0.22f), style = bow)
			drawOval(col(ribbon), Offset(c.x, boxTop - s * 0.28f), Size(s * 0.3f, s * 0.22f), style = bow)
			drawCircle(col(ribbon), s * 0.06f, Offset(c.x, boxTop - s * 0.08f))
		}

		Motif.CANDY_CANE -> {
			// Gerader Stab, oben ein Halbkreis (Haken)
			val stroke = s * 0.15f
			val hookR = s * 0.2f
			val x = c.x - hookR
			val path = Path().apply {
				moveTo(x, top + s * 0.95f)
				lineTo(x, top + s * 0.1f + hookR)
				arcTo(Rect(x, top + s * 0.1f, x + hookR * 2, top + s * 0.1f + hookR * 2), 180f, 180f, false)
				lineTo(x + hookR * 2, top + s * 0.1f + hookR * 1.6f)
			}
			// feiner Rand, damit der Stab auch auf hellem Grund sichtbar ist
			drawPath(path, col(DARK_RED.copy(alpha = 0.35f)), style = Stroke(stroke * 1.18f, cap = StrokeCap.Round))
			drawPath(path, col(WHITE), style = Stroke(stroke * 0.92f, cap = StrokeCap.Round))
			drawPath(path, col(RED), style = Stroke(stroke * 0.92f, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 0.7f, stroke * 0.7f))))
		}

		Motif.TREE -> {
			drawRect(col(BROWN), Offset(c.x - s * 0.07f, top + s * 0.8f), Size(s * 0.14f, s * 0.18f))
			listOf(0.32f to 0.42f, 0.52f to 0.36f, 0.72f to 0.3f).forEachIndexed { i, (base, halfW) ->
				val tipY = top + s * (0.08f + i * 0.17f)
				val baseY = top + s * (base + 0.1f)
				drawPath(Path().apply {
					moveTo(c.x, tipY); lineTo(c.x + s * halfW, baseY); lineTo(c.x - s * halfW, baseY); close()
				}, col(if (i % 2 == 0) GREEN else GREEN.darken()))
			}
			drawStar(Offset(c.x, top + s * 0.08f), s * 0.11f, col(GOLD))
			listOf(Offset(-0.12f, 0.38f) to RED, Offset(0.14f, 0.56f) to GOLD, Offset(-0.18f, 0.74f) to BLUE, Offset(0.2f, 0.76f) to RED)
				.forEach { (o, color) -> drawCircle(col(color), s * 0.04f, Offset(c.x + o.x * s, top + o.y * s)) }
		}

		Motif.STAR -> drawStar(c, s * 0.38f, col(GOLD))

		Motif.SPARKLE -> {
			val st = Stroke(s * 0.12f, cap = StrokeCap.Round)
			drawLine(col(GOLD), Offset(c.x, top + s * 0.1f), Offset(c.x, top + s * 0.9f), st.width, StrokeCap.Round)
			drawLine(col(GOLD), Offset(left + s * 0.1f, c.y), Offset(left + s * 0.9f, c.y), st.width, StrokeCap.Round)
		}

		Motif.SNOWFLAKE -> {
			val color = col(ICE)
			val len = s * 0.42f
			val width = s * 0.07f
			repeat(6) { k ->
				val a = (k * 60f + r * 30f) * PI.toFloat() / 180f
				val end = Offset(c.x + cos(a) * len, c.y + sin(a) * len)
				drawLine(color, c, end, width, StrokeCap.Round)
				val mid = Offset(c.x + cos(a) * len * 0.6f, c.y + sin(a) * len * 0.6f)
				for (side in listOf(-1, 1)) {
					val b = a + side * 0.7f
					drawLine(color, mid, Offset(mid.x + cos(b) * len * 0.3f, mid.y + sin(b) * len * 0.3f), width, StrokeCap.Round)
				}
			}
		}

		Motif.SNOWMAN -> {
			val outline = Stroke(s * 0.03f)
			val body = Offset(c.x, top + s * 0.7f)
			val head = Offset(c.x, top + s * 0.3f)
			drawCircle(col(WHITE), s * 0.27f, body); drawCircle(col(Color.Gray.copy(alpha = 0.5f)), s * 0.27f, body, style = outline)
			drawCircle(col(WHITE), s * 0.19f, head); drawCircle(col(Color.Gray.copy(alpha = 0.5f)), s * 0.19f, head, style = outline)
			drawCircle(col(Color.DarkGray), s * 0.025f, Offset(c.x - s * 0.07f, head.y - s * 0.04f))
			drawCircle(col(Color.DarkGray), s * 0.025f, Offset(c.x + s * 0.07f, head.y - s * 0.04f))
			drawPath(Path().apply { moveTo(c.x, head.y); lineTo(c.x + s * 0.16f, head.y + s * 0.03f); lineTo(c.x, head.y + s * 0.06f); close() }, col(ORANGE))
			drawRect(col(Color.DarkGray), Offset(c.x - s * 0.15f, top + s * 0.06f), Size(s * 0.3f, s * 0.05f))
			drawRect(col(Color.DarkGray), Offset(c.x - s * 0.1f, top - s * 0.06f), Size(s * 0.2f, s * 0.13f))
			listOf(0.62f, 0.72f, 0.82f).forEach { drawCircle(col(Color.DarkGray), s * 0.022f, Offset(c.x, top + s * it)) }
		}

		Motif.FIREWORK -> {
			val colors = listOf(GOLD, PINK, BLUE, LIGHT_GREEN)
			repeat(12) { k ->
				val a = (k * 30f + r * 30f) * PI.toFloat() / 180f
				val color = col(colors[k % colors.size])
				val start = Offset(c.x + cos(a) * s * 0.12f, c.y + sin(a) * s * 0.12f)
				val end = Offset(c.x + cos(a) * s * 0.4f, c.y + sin(a) * s * 0.4f)
				drawLine(color, start, end, s * 0.05f, StrokeCap.Round)
				drawCircle(color, s * 0.035f, Offset(c.x + cos(a) * s * 0.48f, c.y + sin(a) * s * 0.48f))
			}
		}

		Motif.BALLOON -> {
			val color = CONFETTI_COLORS[(r * CONFETTI_COLORS.size).toInt().coerceIn(0, CONFETTI_COLORS.size - 1)]
			drawLine(col(Color.Gray), Offset(c.x, top + s * 0.68f), Offset(c.x + s * 0.05f, top + s), s * 0.025f)
			drawOval(col(color), Offset(c.x - s * 0.27f, top), Size(s * 0.54f, s * 0.66f))
			drawPath(Path().apply { moveTo(c.x, top + s * 0.64f); lineTo(c.x + s * 0.06f, top + s * 0.72f); lineTo(c.x - s * 0.06f, top + s * 0.72f); close() }, col(color))
			drawOval(col(WHITE.copy(alpha = 0.5f)), Offset(c.x - s * 0.16f, top + s * 0.1f), Size(s * 0.1f, s * 0.18f))
		}

		Motif.CONFETTI, Motif.CONFETTI_BIG -> {
			val count = if (motif == Motif.CONFETTI) 1 else 7
			repeat(count) { k ->
				val rr = if (count == 1) r else (r + k * 0.137f) % 1f
				val color = col(CONFETTI_COLORS[(k + (r * 6).toInt()) % CONFETTI_COLORS.size])
				val p = if (count == 1) c else Offset(left + s * (0.1f + ((rr * 7.3f) % 1f) * 0.8f), top + s * (0.1f + ((rr * 3.7f + k * 0.13f) % 1f) * 0.8f))
				rotate(rr * 180f, p) {
					drawRect(color, Offset(p.x - s * 0.09f, p.y - s * 0.04f), Size(s * 0.18f, s * 0.08f))
				}
			}
		}

		Motif.EGG -> {
			val colors = listOf(PINK, ICE, GOLD, LIGHT_GREEN, PURPLE)
			val base = colors[(r * colors.size).toInt().coerceIn(0, colors.size - 1)]
			val eggRect = Rect(c.x - s * 0.3f, top + s * 0.08f, c.x + s * 0.3f, top + s * 0.92f)
			drawOval(col(base), eggRect.topLeft, eggRect.size)
			// Zickzack-Band
			val zig = Path().apply {
				val y0 = c.y
				moveTo(eggRect.left + s * 0.02f, y0)
				var x = eggRect.left + s * 0.02f
				var up = true
				while (x < eggRect.right - s * 0.02f) {
					x += s * 0.09f
					lineTo(minOf(x, eggRect.right - s * 0.02f), if (up) y0 - s * 0.07f else y0)
					up = !up
				}
			}
			drawPath(zig, col(WHITE), style = Stroke(s * 0.05f))
			drawCircle(col(WHITE), s * 0.04f, Offset(c.x - s * 0.1f, top + s * 0.32f))
			drawCircle(col(WHITE), s * 0.04f, Offset(c.x + s * 0.1f, top + s * 0.32f))
			drawCircle(col(WHITE), s * 0.04f, Offset(c.x, top + s * 0.7f))
		}

		Motif.TULIP -> {
			drawLine(col(GREEN), Offset(c.x, top + s * 0.42f), Offset(c.x, top + s), s * 0.06f)
			drawOval(col(LIGHT_GREEN), Offset(c.x - s * 0.02f, top + s * 0.62f), Size(s * 0.26f, s * 0.12f))
			val color = if (r < 0.5f) RED else PINK
			drawPath(Path().apply {
				moveTo(c.x - s * 0.22f, top + s * 0.12f)
				lineTo(c.x - s * 0.08f, top + s * 0.26f)
				lineTo(c.x, top + s * 0.08f)
				lineTo(c.x + s * 0.08f, top + s * 0.26f)
				lineTo(c.x + s * 0.22f, top + s * 0.12f)
				quadraticTo(c.x + s * 0.24f, top + s * 0.48f, c.x, top + s * 0.48f)
				quadraticTo(c.x - s * 0.24f, top + s * 0.48f, c.x - s * 0.22f, top + s * 0.12f)
				close()
			}, col(color))
		}

		Motif.FLOWER, Motif.DOT_FLOWER -> {
			val petal = listOf(PINK, GOLD, PURPLE, WHITE)[(r * 4).toInt().coerceIn(0, 3)]
			val radius = if (motif == Motif.FLOWER) s * 0.15f else s * 0.2f
			val dist = radius * 1.15f
			repeat(5) { k ->
				val a = (k * 72f + r * 72f) * PI.toFloat() / 180f
				drawCircle(col(petal), radius, Offset(c.x + cos(a) * dist, c.y + sin(a) * dist))
			}
			drawCircle(col(if (petal == GOLD) ORANGE else GOLD), radius * 0.85f, c)
		}

		Motif.SUN -> {
			val color = col(GOLD)
			repeat(10) { k ->
				val a = (k * 36f) * PI.toFloat() / 180f
				drawLine(color, Offset(c.x + cos(a) * s * 0.3f, c.y + sin(a) * s * 0.3f), Offset(c.x + cos(a) * s * 0.46f, c.y + sin(a) * s * 0.46f), s * 0.06f, StrokeCap.Round)
			}
			drawCircle(color, s * 0.24f, c)
			drawCircle(col(ORANGE.copy(alpha = 0.35f)), s * 0.24f, c, style = Stroke(s * 0.04f))
		}

		Motif.ICE_CREAM -> {
			val cone = Path().apply { moveTo(c.x - s * 0.2f, top + s * 0.45f); lineTo(c.x + s * 0.2f, top + s * 0.45f); lineTo(c.x, top + s); close() }
			drawPath(cone, col(Color(0xFFE0A866)))
			drawLine(col(Color(0xFFB07A3B)), Offset(c.x - s * 0.12f, top + s * 0.5f), Offset(c.x + s * 0.06f, top + s * 0.82f), s * 0.025f)
			drawLine(col(Color(0xFFB07A3B)), Offset(c.x + s * 0.12f, top + s * 0.5f), Offset(c.x - s * 0.06f, top + s * 0.82f), s * 0.025f)
			drawCircle(col(PINK), s * 0.17f, Offset(c.x - s * 0.08f, top + s * 0.38f))
			drawCircle(col(Color(0xFF8D6E63)), s * 0.17f, Offset(c.x + s * 0.09f, top + s * 0.36f))
			drawCircle(col(Color(0xFFFFF59D)), s * 0.15f, Offset(c.x, top + s * 0.18f))
			drawCircle(col(RED), s * 0.05f, Offset(c.x + s * 0.02f, top + s * 0.03f))
		}

		Motif.WAVES -> {
			repeat(3) { row ->
				val y = top + s * (0.3f + row * 0.22f)
				val path = Path().apply {
					moveTo(left, y)
					var x = left
					while (x < left + s) {
						quadraticTo(x + s * 0.125f, y - s * 0.12f, x + s * 0.25f, y)
						x += s * 0.25f
					}
				}
				drawPath(path, col(listOf(BLUE, ICE, Color(0xFF26C6DA))[row]), style = Stroke(s * 0.07f, cap = StrokeCap.Round))
			}
		}

		Motif.BEACH_BALL -> {
			val ballRect = Rect(c, s * 0.4f)
			listOf(RED, GOLD, BLUE, WHITE, LIGHT_GREEN, WHITE).forEachIndexed { k, color ->
				drawArc(col(color), r * 60f + k * 60f, 60f, true, ballRect.topLeft, ballRect.size)
			}
			drawCircle(col(WHITE), s * 0.07f, c)
			drawCircle(col(Color.Gray.copy(alpha = 0.4f)), s * 0.4f, c, style = Stroke(s * 0.03f))
		}

		Motif.LEAF, Motif.LEAF_RED, Motif.SMALL_LEAF -> {
			val colors = when (motif) {
				Motif.LEAF_RED -> listOf(RED, DARK_RED)
				else -> listOf(ORANGE, GOLD, Color(0xFFA1887F), RED)
			}
			val color = col(colors[(r * colors.size).toInt().coerceIn(0, colors.size - 1)])
			rotate(-35f + r * 70f, c) {
				val leaf = Path().apply {
					moveTo(c.x, top + s * 0.05f)
					quadraticTo(c.x + s * 0.42f, c.y, c.x, top + s * 0.85f)
					quadraticTo(c.x - s * 0.42f, c.y, c.x, top + s * 0.05f)
					close()
				}
				drawPath(leaf, color)
				drawLine(col(BROWN.copy(alpha = 0.6f)), Offset(c.x, top + s * 0.1f), Offset(c.x, top + s * 0.98f), s * 0.04f, StrokeCap.Round)
			}
		}

		Motif.PUMPKIN -> {
			drawRect(col(GREEN), Offset(c.x - s * 0.04f, top + s * 0.12f), Size(s * 0.08f, s * 0.18f))
			listOf(-0.22f, 0.22f, 0f).forEach { dx ->
				drawOval(col(if (dx == 0f) ORANGE else ORANGE.darken()), Offset(c.x + dx * s - s * 0.2f, top + s * 0.26f), Size(s * 0.4f, s * 0.6f))
			}
		}
	}
}

private fun DrawScope.drawStar(c: Offset, r: Float, color: Color) {
	val path = Path()
	repeat(10) { k ->
		val radius = if (k % 2 == 0) r else r * 0.45f
		val a = (-90f + k * 36f) * PI.toFloat() / 180f
		val p = Offset(c.x + cos(a) * radius, c.y + sin(a) * radius)
		if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
	}
	path.close()
	drawPath(path, color)
}

private fun Color.darken(f: Float = 0.78f) = Color(red * f, green * f, blue * f, alpha)

