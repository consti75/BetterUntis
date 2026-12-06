package com.sapuseven.untis.feature.timetable.navigation

import android.content.res.Resources
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset

/**
 * Übergang zwischen Stundenplan und Stundendetails – genau wie im veröffentlichten
 * BetterUntis (`fullscreenDialogAnimationEnter/Exit`): Die Details gleiten 40 dp von
 * unten herein und blenden dabei ein. Der Stundenplan bleibt unverändert dahinter stehen.
 */
internal object PeriodTransitions {
	/** 40 dp in Pixeln (wie im Original) */
	private val offsetPx: Int
		get() = (40 * Resources.getSystem().displayMetrics.density).toInt()

	/** So lange bleibt der Stundenplan hinter den Details sichtbar (länger als die Einblendung) */
	private const val HOLD_MILLIS = 600

	fun detailsEnter(): EnterTransition =
		slideInVertically(initialOffsetY = { offsetPx }) + fadeIn()

	fun detailsPopExit(): ExitTransition =
		slideOutVertically(targetOffsetY = { offsetPx }) + fadeOut()

	/**
	 * Stundenplan bleibt einfach stehen, solange die Details hereingleiten.
	 * (Verschiebung um 0 statt Ausblenden: kostet keine Rechenzeit für Transparenz.)
	 */
	fun timetableExit(): ExitTransition = slideOut(tween(HOLD_MILLIS)) { IntOffset.Zero }

	/** Beim Zurückgehen ist der Stundenplan sofort da, die Details gleiten darüber weg */
	fun timetablePopEnter(): EnterTransition = EnterTransition.None
}
