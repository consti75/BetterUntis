package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** MEGA Untis: Festtags-Optik – nur an bestimmten Tagen aktiv */
enum class MegaSeason { CHRISTMAS, NEW_YEAR }

object MegaSeasons {
	/**
	 * Welche Festtags-Optik gilt zu dieser Zeit?
	 * Weihnachten: 24.–26. Dezember. Silvester: 31. Dezember und die Neujahrsnacht bis 6 Uhr morgens.
	 */
	fun at(month: Int, day: Int, hour: Int): MegaSeason? = when {
		month == 12 && day in 24..26 -> MegaSeason.CHRISTMAS
		month == 12 && day == 31 -> MegaSeason.NEW_YEAR
		month == 1 && day == 1 && hour < 6 -> MegaSeason.NEW_YEAR
		else -> null
	}

	fun now(): MegaSeason? = Calendar.getInstance().let {
		at(it.get(Calendar.MONTH) + 1, it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.HOUR_OF_DAY))
	}

	/** Vorschau aus den Einstellungen (nur im Speicher – nach dem Schließen der App wieder aus) */
	var preview by mutableStateOf<MegaSeason?>(null)
}

/** Die gerade aktive Festtags-Optik (oder null) – für Gruß und Deko in einzelnen Seiten */
val LocalMegaSeason = compositionLocalOf<MegaSeason?> { null }

/**
 * Aktive Festtags-Optik. Prüft einmal pro Minute die Uhrzeit, löst aber nur dann eine
 * Neuzeichnung aus, wenn sich die Festtags-Optik wirklich ändert.
 */
@Composable
fun rememberMegaSeason(enabled: Boolean): MegaSeason? {
	val enabledState = rememberUpdatedState(enabled)
	var current by remember { mutableStateOf(MegaSeasons.now()) }
	LaunchedEffect(Unit) {
		while (true) {
			val now = Calendar.getInstance()
			delay((60 - now.get(Calendar.SECOND)) * 1000L + 50)
			current = MegaSeasons.now()
		}
	}
	val season by remember {
		derivedStateOf { MegaSeasons.preview ?: current.takeIf { enabledState.value } }
	}
	return season
}

/**
 * Über der ganzen App: Schnee an Weihnachten, Feuerwerk an Silvester. Nimmt keine Berührungen an.
 * Im Energiesparmodus ([reduced]) wird nichts animiert.
 */
@Composable
fun MegaSeasonOverlay(season: MegaSeason?, reduced: Boolean, modifier: Modifier = Modifier) {
	if (season == null || reduced) return
	val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
	when (season) {
		MegaSeason.CHRISTMAS -> SnowLayer(dark, modifier)
		MegaSeason.NEW_YEAR -> FireworksLayer(dark, modifier)
	}
}

/**
 * Bewegung im Bildtakt: [Particles.step] läuft einmal pro Bild (unabhängig vom Zeichnen),
 * danach wird nur neu gezeichnet. Läuft die App im Hintergrund, steht der Takt still.
 */
private abstract class Particles {
	var width = 0f
	var height = 0f
	var dp = 1f
	var frame by mutableLongStateOf(0L)
	private var last = 0L

	fun tick(now: Long) {
		val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.05f)
		last = now
		if (width > 0f) step(dt)
		frame = now
	}

	/** Größe übernehmen (beim ersten Zeichnen und nach dem Drehen) */
	fun resize(w: Float, h: Float, density: Float) {
		if (w == width && h == height) return
		width = w; height = h; dp = density
		onResize()
	}

	abstract fun onResize()
	abstract fun step(dt: Float)
	abstract fun DrawScope.render()
}

@Composable
private fun ParticleCanvas(particles: Particles, modifier: Modifier) {
	LaunchedEffect(particles) {
		while (true) withFrameNanos { particles.tick(it) }
	}
	val density = androidx.compose.ui.platform.LocalDensity.current.density
	Canvas(
		modifier
			.fillMaxSize()
			.onSizeChanged { particles.resize(it.width.toFloat(), it.height.toFloat(), density) }
	) {
		particles.frame // lesen: jedes neue Bild zeichnet neu
		with(particles) { render() }
	}
}

// ---------------------------------------------------------------- Schnee

private class Snow(val count: Int, val flake: Color, val dark: Boolean) : Particles() {
	val x = FloatArray(count)
	val y = FloatArray(count)
	val depth = FloatArray(count)   // 0 = weit weg (klein, langsam), 1 = nah
	val phase = FloatArray(count)
	val melt = FloatArray(count)    // ab diesem Anteil der Höhe schmilzt die Flocke
	var time = 0f

	fun spawn(i: Int, anywhere: Boolean) {
		x[i] = Random.nextFloat() * width
		y[i] = if (anywhere) Random.nextFloat() * height * 0.8f else -Random.nextFloat() * height * 0.1f - 10f
		depth[i] = Random.nextFloat().let { it * (0.5f + 0.5f * it) }  // mehr kleine, ferne Flocken
		phase[i] = Random.nextFloat() * 2f * PI.toFloat()
		melt[i] = 0.5f + Random.nextFloat() * 0.35f
	}

	override fun onResize() {
		for (i in 0 until count) spawn(i, anywhere = true)
	}

	override fun step(dt: Float) {
		time += dt
		// Wind: langsame Böen, nahe Flocken treibt es stärker
		val wind = (sin(time * 0.23f) * 0.6f + sin(time * 0.071f + 1.3f) * 0.4f) * 14f * dp
		for (i in 0 until count) {
			val d = depth[i]
			y[i] += (14f + 30f * d) * dp * dt
			x[i] += (wind * (0.35f + d) + cos(time * (0.6f + d * 0.5f) + phase[i]) * 9f * dp) * dt
			if (x[i] < -20f) x[i] += width + 40f
			if (x[i] > width + 20f) x[i] -= width + 40f
			if (y[i] / height > melt[i] + 0.12f) spawn(i, anywhere = false)
		}
	}

	override fun DrawScope.render() {
		for (i in 0 until count) {
			val d = depth[i]
			val p = y[i] / height
			// Schmilzt ab einer zufälligen Höhe weg, am oberen Rand sanft einblenden
			val fade = if (p < melt[i]) 1f else 1f - ((p - melt[i]) / 0.12f)
			val fadeIn = (y[i] / (24f * dp)).coerceIn(0f, 1f)
			val alpha = (0.5f + 0.45f * d) * fade.coerceIn(0f, 1f) * fadeIn * (if (dark) 0.9f else 0.85f)
			if (alpha <= 0.01f) continue
			val r = (1.5f + 3.3f * d) * dp
			drawFlake(x[i], y[i], r, d, time + phase[i], flake.copy(alpha = alpha))
		}
	}
}

@Composable
private fun SnowLayer(dark: Boolean, modifier: Modifier) {
	val snow = remember(dark) { Snow(110, if (dark) Color.White else Color(0xFF6E9FD4), dark) }
	ParticleCanvas(snow, modifier)
}

/** Kleine Flocken als Punkt, nahe Flocken als Kristall mit sechs Armen */
private fun DrawScope.drawFlake(x: Float, y: Float, r: Float, depth: Float, spin: Float, color: Color) {
	if (depth < 0.55f) {
		drawCircle(color, r, Offset(x, y))
		return
	}
	val arm = r * 2.1f
	val stroke = r * 0.42f
	val a0 = spin * 0.35f
	for (k in 0 until 3) {
		val a = a0 + k * (PI.toFloat() / 3f)
		val dx = cos(a) * arm
		val dy = sin(a) * arm
		drawLine(color, Offset(x - dx, y - dy), Offset(x + dx, y + dy), stroke, StrokeCap.Round)
	}
	drawCircle(color, r * 0.55f, Offset(x, y))
}

// ---------------------------------------------------------------- Feuerwerk

private val fireworkColors = intArrayOf(
	0xFFFFD54F.toInt(), 0xFFFF7043.toInt(), 0xFFEF5350.toInt(), 0xFFEC407A.toInt(), 0xFFAB47BC.toInt(),
	0xFF42A5F5.toInt(), 0xFF26C6DA.toInt(), 0xFF66BB6A.toInt(), 0xFFFFFFFF.toInt()
)

private class Fireworks(val dark: Boolean) : Particles() {
	val rockets = 16
	val rx = FloatArray(rockets)
	val ry = FloatArray(rockets)
	val rvx = FloatArray(rockets)
	val rvy = FloatArray(rockets)
	val rAcc = FloatArray(rockets)
	val rAlive = BooleanArray(rockets)
	val rColor = IntArray(rockets)

	// Funken (auch die Funkenspur der Raketen)
	val sparks = 2400
	val sx = FloatArray(sparks)
	val sy = FloatArray(sparks)
	val svx = FloatArray(sparks)
	val svy = FloatArray(sparks)
	val sLife = FloatArray(sparks)
	val sMax = FloatArray(sparks)
	val sColor = IntArray(sparks)
	val sGravity = FloatArray(sparks)  // Anteil der Schwerkraft (Trauerweide fällt stärker)
	val sDrag = FloatArray(sparks)
	val sSize = FloatArray(sparks)
	val sGlitter = BooleanArray(sparks) // knistert am Ende weiß
	val sOn = BooleanArray(sparks)      // in diesem Bild sichtbar (Funkeln)
	var nextSpark = 0

	val flashes = 16
	val fx = FloatArray(flashes)
	val fy = FloatArray(flashes)
	val fLife = FloatArray(flashes)
	val fColor = IntArray(flashes)
	var nextFlash = 0

	var untilLaunch = 0.2f

	override fun onResize() {}

	fun launch() {
		val slot = (0 until rockets).firstOrNull { !rAlive[it] } ?: return
		rx[slot] = width * (0.08f + Random.nextFloat() * 0.84f)
		ry[slot] = height + 8f * dp
		// Höhe des Knalls: oberes Viertel bis knapp über die Mitte
		val burstY = height * (0.1f + Random.nextFloat() * 0.38f)
		// Steigzeit 1,0–1,6 s: Bremsung so wählen, dass die Rakete genau dort oben stehen bleibt
		val rise = 1.0f + Random.nextFloat() * 0.6f
		rAcc[slot] = 2f * (ry[slot] - burstY) / (rise * rise)
		rvy[slot] = -rAcc[slot] * rise
		rvx[slot] = (Random.nextFloat() - 0.5f) * 50f * dp
		rColor[slot] = fireworkColors[Random.nextInt(fireworkColors.size)]
		rAlive[slot] = true
	}

	private fun spark(x: Float, y: Float, vx: Float, vy: Float, life: Float, color: Int, gravity: Float, drag: Float, size: Float, glitter: Boolean) {
		val i = nextSpark
		nextSpark = (nextSpark + 1) % sparks
		sx[i] = x; sy[i] = y
		svx[i] = vx; svy[i] = vy
		sMax[i] = life; sLife[i] = life
		sColor[i] = color
		sGravity[i] = gravity
		sDrag[i] = drag
		sSize[i] = size
		sGlitter[i] = glitter
		sOn[i] = true
	}

	/** Fünf Arten: Kugel, Ring, Doppelring, Trauerweide (golden, hängt lange) und Knister-Glitzer */
	fun burst(x: Float, y: Float, color: Int) {
		val second = fireworkColors[Random.nextInt(fireworkColors.size)]
		val tau = 2f * PI.toFloat()
		val base = (170f + Random.nextFloat() * 110f) * dp
		when (Random.nextInt(10)) {
			in 0..2 -> { // Kugel, zweifarbig
				val n = 90 + Random.nextInt(40)
				for (k in 0 until n) {
					val a = Random.nextFloat() * tau
					val v = base * sqrt(Random.nextFloat())
					spark(x, y, cos(a) * v, sin(a) * v, 1.3f + Random.nextFloat() * 0.8f, if (k % 3 == 0) second else color, 0.6f, 1.25f, 1f, false)
				}
			}
			in 3..4 -> { // Ring
				val n = 64 + Random.nextInt(20)
				for (k in 0 until n) {
					val a = k.toFloat() / n * tau
					val v = base * (0.95f + Random.nextFloat() * 0.05f)
					spark(x, y, cos(a) * v, sin(a) * v, 1.5f + Random.nextFloat() * 0.5f, color, 0.45f, 1.2f, 1.1f, false)
				}
			}
			5 -> { // Doppelring in zwei Farben
				for (ring in 0..1) {
					val n = 56
					val v = base * (if (ring == 0) 1f else 0.55f)
					for (k in 0 until n) {
						val a = (k + ring * 0.5f) / n * tau
						spark(x, y, cos(a) * v, sin(a) * v, 1.6f, if (ring == 0) color else second, 0.45f, 1.2f, 1f, false)
					}
				}
			}
			in 6..7 -> { // Trauerweide: golden, lange Spuren, fällt langsam herab
				val n = 80 + Random.nextInt(30)
				for (k in 0 until n) {
					val a = Random.nextFloat() * tau
					val v = base * 0.8f * (0.5f + Random.nextFloat() * 0.5f)
					spark(x, y, cos(a) * v, sin(a) * v, 2.6f + Random.nextFloat() * 1f, 0xFFFFC46B.toInt(), 1.1f, 1.7f, 0.9f, true)
				}
			}
			else -> { // Knister-Glitzer: weiß-silbern, funkelt stark
				val n = 110 + Random.nextInt(40)
				for (k in 0 until n) {
					val a = Random.nextFloat() * tau
					val v = base * 0.9f * sqrt(Random.nextFloat())
					spark(x, y, cos(a) * v, sin(a) * v, 1.2f + Random.nextFloat() * 1f, if (k % 4 == 0) color else 0xFFF5F5F5.toInt(), 0.7f, 1.4f, 0.85f, true)
				}
			}
		}
		val f = nextFlash
		nextFlash = (nextFlash + 1) % flashes
		fx[f] = x; fy[f] = y; fLife[f] = 0.35f; fColor[f] = color
	}

	override fun step(dt: Float) {
		// Mehrere Raketen gleichzeitig; um Mitternacht (23:58–0:05) ein dichtes Finale
		untilLaunch -= dt
		if (untilLaunch <= 0f) {
			val c = Calendar.getInstance()
			val minuteOfDay = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
			val finale = minuteOfDay >= 23 * 60 + 58 || minuteOfDay <= 5
			val salvo = when {
				finale -> 2 + Random.nextInt(3)
				Random.nextFloat() < 0.25f -> 2 + Random.nextInt(2)
				else -> 1
			}
			repeat(salvo) { launch() }
			untilLaunch = if (finale) 0.15f + Random.nextFloat() * 0.25f else 0.35f + Random.nextFloat() * 0.5f
		}
		for (i in 0 until rockets) {
			if (!rAlive[i]) continue
			rvy[i] += rAcc[i] * dt
			rx[i] += rvx[i] * dt
			ry[i] += rvy[i] * dt
			// Funkenspur hinter der Rakete
			if (Random.nextFloat() < 0.8f) {
				spark(
					rx[i], ry[i], (Random.nextFloat() - 0.5f) * 20f * dp, (Random.nextFloat()) * 25f * dp,
					0.3f + Random.nextFloat() * 0.25f, 0xFFFFD180.toInt(), 0.3f, 2f, 0.6f, false
				)
			}
			if (rvy[i] >= -rAcc[i] * 0.06f) {
				rAlive[i] = false
				burst(rx[i], ry[i], rColor[i])
			}
		}
		for (f in 0 until flashes) if (fLife[f] > 0f) fLife[f] -= dt
		val gravity = 40f * dp
		for (i in 0 until sparks) {
			if (sLife[i] <= 0f) continue
			sLife[i] -= dt
			val drag = exp(-sDrag[i] * dt)
			svx[i] *= drag
			svy[i] = svy[i] * drag + gravity * sGravity[i] * dt
			sx[i] += svx[i] * dt
			sy[i] += svy[i] * dt
			val life = sLife[i] / sMax[i]
			sOn[i] = !(life < (if (sGlitter[i]) 0.45f else 0.25f) && Random.nextFloat() < (if (sGlitter[i]) 0.55f else 0.3f))
		}
	}

	override fun DrawScope.render() {
		val sparkAlpha = if (dark) 1f else 0.92f
		// Kurzes Aufleuchten beim Knall (hinter den Funken)
		for (f in 0 until flashes) {
			if (fLife[f] <= 0f) continue
			val t = (fLife[f] / 0.35f).coerceIn(0f, 1f)
			drawCircle(Color(fColor[f]).copy(alpha = 0.25f * t), (22f + 34f * (1f - t)) * dp, Offset(fx[f], fy[f]))
		}
		for (i in 0 until rockets) {
			if (!rAlive[i]) continue
			drawCircle(Color(0xFFFFF3E0).copy(alpha = sparkAlpha), 2.4f * dp, Offset(rx[i], ry[i]))
		}
		for (i in 0 until sparks) {
			if (sLife[i] <= 0f || !sOn[i]) continue
			val life = sLife[i] / sMax[i]
			val alpha = min(1f, life * 1.5f) * sparkAlpha
			// Am Ende knistern Glitzer-Funken weiß
			val color = if (sGlitter[i] && life < 0.35f) Color.White else Color(sColor[i])
			val size = sSize[i] * dp
			drawLine(
				color.copy(alpha = alpha * 0.5f),
				Offset(sx[i], sy[i]),
				Offset(sx[i] - svx[i] * 0.1f, sy[i] - svy[i] * 0.1f),
				(1.1f + life * 1.3f) * size, StrokeCap.Round
			)
			drawCircle(color.copy(alpha = alpha), (1f + life * 1.3f) * size, Offset(sx[i], sy[i]))
		}
	}
}

@Composable
private fun FireworksLayer(dark: Boolean, modifier: Modifier) {
	val fireworks = remember(dark) { Fireworks(dark) }
	ParticleCanvas(fireworks, modifier)
}
