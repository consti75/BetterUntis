package com.sapuseven.untis.core.ui.animation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically

// MEGA Untis: Vollbild-Seiten (Stundenplan wählen, Statistik …) blenden nur kurz über – vorher
// lagen beide Seiten lange halb durchsichtig übereinander, das wirkte unruhig. Dazu ein kurzer,
// gleichmäßiger Weg statt einer nachfedernden Bewegung.
fun fullscreenDialogAnimationEnter(): EnterTransition =
	slideInVertically(tween(300, easing = LinearOutSlowInEasing)) { it / 10 } +
		fadeIn(tween(140))

fun fullscreenDialogAnimationExit(): ExitTransition =
	slideOutVertically(tween(220, easing = FastOutLinearInEasing)) { it / 10 } +
		fadeOut(tween(180, delayMillis = 40))
