package com.sapuseven.untis.core.ui.mega

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.exp

/** Bewegung der Linse: links und rechts je eine Feder, die vordere eilt voraus (Tropfen). */
@Stable
internal class LensMotion {
	var left by mutableFloatStateOf(0f)
		private set
	var right by mutableFloatStateOf(0f)
		private set

	/** 0 = liegt still, 1 = unterwegs oder unter dem Finger */
	var lift by mutableFloatStateOf(0f)
		private set
	var placed by mutableStateOf(false)
		private set
	private var speedLeft = 0f
	private var speedRight = 0f
	private var lastFrame = 0L

	fun snap(l: Float, r: Float) {
		left = l; right = r; speedLeft = 0f; speedRight = 0f; placed = true
	}

	/**
	 * Eigene Zeitrechnung statt der üblichen Animation: Baut die App gerade eine Seite auf, bleibt ein Bild
	 * länger stehen. Die Linse holt diese Zeit nicht mit einem Sprung auf, sondern gleitet einfach weiter.
	 */
	suspend fun run(l: Float, r: Float, held: Boolean) {
		val toRight = l + r >= left + right
		val threshold = 2f + (r - l) * 0.04f
		while (true) {
			var done = false
			withFrameNanos { now ->
				val dt = ((now - lastFrame) / 1e9f).coerceIn(0.001f, MAX_STEP)
				lastFrame = now
				repeat(SUB_STEPS) {
					val h = dt / SUB_STEPS
					val (stiffLeft, stiffRight) = when {
						held -> 1000f to 1000f
						toRight -> 240f to 480f
						else -> 480f to 240f
					}
					speedLeft += (stiffLeft * (l - left) - damping(stiffLeft) * speedLeft) * h
					speedRight += (stiffRight * (r - right) - damping(stiffRight) * speedRight) * h
					left += speedLeft * h
					right += speedRight * h
				}
				val far = held || abs(left - l) > threshold || abs(right - r) > threshold
				lift += ((if (far) 1f else 0f) - lift) * (1f - exp(-dt * if (far) 22f else 11f))
				val still = abs(left - l) < 0.3f && abs(right - r) < 0.3f && abs(speedLeft) < 4f && abs(speedRight) < 4f
				if (still && !held && lift < 0.01f) {
					snap(l, r)
					lift = 0f
					done = true
				}
				// Finger hält still: nichts zu tun, bis er sich wieder bewegt
				if (still && held && lift > 0.99f) done = true
			}
			if (done) return
		}
	}

	private fun damping(stiffness: Float) = 2f * DAMPING * kotlin.math.sqrt(stiffness)

	private companion object {
		const val DAMPING = 0.82f
		const val MAX_STEP = 0.02f
		const val SUB_STEPS = 4
	}
}

/** Lässt eine Linse zu [span] gleiten (oder dem Finger bei [dragX] folgen); beim ersten Mal liegt sie sofort dort. */
@Composable
internal fun rememberLensMotion(span: IntRange?, dragX: Float? = null): LensMotion {
	val motion = remember { LensMotion() }
	val width = if (span == null) 0f else (span.last + 1 - span.first).toFloat()
	val left = if (span == null) 0f else if (dragX != null) dragX - width / 2 else span.first.toFloat()
	LaunchedEffect(motion, span == null, left, width, dragX != null) {
		if (span == null) return@LaunchedEffect
		if (!motion.placed) motion.snap(left, left + width) else motion.run(left, left + width, held = dragX != null)
	}
	return motion
}
