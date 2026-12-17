package com.sapuseven.untis.core.ui.mega

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Eigene Symbole von MEGA Untis (selbst gezeichnet) */
object MegaIcons {
	/** KI: großer Funkelstern mit kleinem Begleiter */
	val AiSparkle: ImageVector by lazy {
		ImageVector.Builder("AiSparkle", 24.dp, 24.dp, 24f, 24f).apply {
			path(fill = SolidColor(Color.Black)) {
				moveTo(10.5f, 5f)
				quadTo(11.4f, 12.6f, 19f, 13.5f)
				quadTo(11.4f, 14.4f, 10.5f, 22f)
				quadTo(9.6f, 14.4f, 2f, 13.5f)
				quadTo(9.6f, 12.6f, 10.5f, 5f)
				close()
				moveTo(19f, 1.5f)
				quadTo(19.45f, 4.55f, 22.5f, 5f)
				quadTo(19.45f, 5.45f, 19f, 8.5f)
				quadTo(18.55f, 5.45f, 15.5f, 5f)
				quadTo(18.55f, 4.55f, 19f, 1.5f)
				close()
			}
		}.build()
	}

	/** Teams-Kanal / Klassengruppe (zwei Personen) */
	val Group: ImageVector by lazy {
		ImageVector.Builder("Group", 24.dp, 24.dp, 24f, 24f).apply {
			addPath(
				pathData = addPathNodes(
					"M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zM8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zM8,13c-2.33,0 -7,1.17 -7,3.5L1,19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5zM16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45L17,19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z"
				),
				fill = SolidColor(Color.Black)
			)
		}.build()
	}

	/** Mikrofon (Spracheingabe im KI-Chat) */
	val Mic: ImageVector by lazy {
		ImageVector.Builder("Mic", 24.dp, 24.dp, 24f, 24f).apply {
			addPath(
				pathData = addPathNodes(
					"M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
				),
				fill = SolidColor(Color.Black)
			)
		}.build()
	}

	/** Farbverlauf für das KI-Symbol (blau → violett → rosa) */
	val AiBrush: Brush = Brush.linearGradient(
		listOf(Color(0xFF4F8DF7), Color(0xFF9B72F2), Color(0xFFE86C9A))
	)
}
