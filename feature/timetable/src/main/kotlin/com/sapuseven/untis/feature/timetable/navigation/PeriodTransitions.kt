package com.sapuseven.untis.feature.timetable.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import com.sapuseven.untis.core.datastore.model.PeriodTransition

/**
 * Übergänge zwischen Stundenplan und Stundendetails (in den Design-Einstellungen wählbar).
 */
internal object PeriodTransitions {
	/** Material-3 "emphasized decelerate": schnell rein, weich auslaufen */
	private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
	private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

	// --- Details-Bildschirm ---

	fun detailsEnter(t: PeriodTransition): EnterTransition = when (t) {
		PeriodTransition.TRANSITION_SHEET ->
			slideInVertically(tween(400, easing = EmphasizedDecelerate)) { it } + fadeIn(tween(120))

		PeriodTransition.TRANSITION_FADE ->
			fadeIn(tween(220, delayMillis = 30, easing = LinearOutSlowInEasing)) +
				scaleIn(tween(300, easing = EmphasizedDecelerate), initialScale = 0.94f)

		PeriodTransition.TRANSITION_SLIDE ->
			slideInHorizontally(tween(350, easing = EmphasizedDecelerate)) { it }

		else -> EnterTransition.None
	}

	fun detailsPopExit(t: PeriodTransition): ExitTransition = when (t) {
		PeriodTransition.TRANSITION_SHEET ->
			slideOutVertically(tween(250, easing = EmphasizedAccelerate)) { it } + fadeOut(tween(250, delayMillis = 100))

		PeriodTransition.TRANSITION_FADE ->
			fadeOut(tween(150, easing = FastOutLinearInEasing)) +
				scaleOut(tween(200, easing = FastOutLinearInEasing), targetScale = 0.94f)

		PeriodTransition.TRANSITION_SLIDE ->
			slideOutHorizontally(tween(250, easing = EmphasizedAccelerate)) { it }

		else -> ExitTransition.None
	}

	// --- Stundenplan dahinter ---

	fun timetableExit(t: PeriodTransition): ExitTransition = when (t) {
		// Stundenplan bleibt stehen (nur leicht abgedunkelt), die Details schieben sich darüber
		PeriodTransition.TRANSITION_SHEET -> fadeOut(tween(400), targetAlpha = 0.6f)
		PeriodTransition.TRANSITION_FADE -> fadeOut(tween(150))
		PeriodTransition.TRANSITION_SLIDE ->
			slideOutHorizontally(tween(350, easing = EmphasizedDecelerate)) { -it / 4 } + fadeOut(tween(350))
		PeriodTransition.TRANSITION_ZOOM -> fadeOut(tween(500))
		else -> ExitTransition.None
	}

	fun timetablePopEnter(t: PeriodTransition): EnterTransition = when (t) {
		PeriodTransition.TRANSITION_SHEET -> fadeIn(tween(250), initialAlpha = 0.6f)
		PeriodTransition.TRANSITION_FADE -> fadeIn(tween(220, delayMillis = 60))
		PeriodTransition.TRANSITION_SLIDE ->
			slideInHorizontally(tween(250, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(250))
		PeriodTransition.TRANSITION_ZOOM -> fadeIn(tween(500))
		else -> EnterTransition.None
	}
}
