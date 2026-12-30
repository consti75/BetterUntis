package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs

/*
 * MEGA Untis: Seitenaufbau für „Liquid Glass in der ganzen App“ nach dem Vorbild von iOS 26.
 *
 * Der Inhalt läuft unter der Kopfzeile durch und löst sich dort weich auf („scroll edge effect“); die Knöpfe
 * der Kopfzeile sind Glasperlen, die ihn brechen. Quelle der Regeln: Apples Vorträge „Meet Liquid Glass“ und
 * „Get to know the new design system“ (WWDC25). Ohne die Einstellung ist alles ein normales `Scaffold`.
 */

/** Seiteninhalt hinter der Kopfzeile – nur innerhalb der Kopfzeile gesetzt, damit Glas ihn brechen kann */
val LocalHeaderBackdrop = staticCompositionLocalOf<HazeState?> { null }

/** So weit reicht die Kopfzeile über den Inhalt; 0 = der Inhalt beginnt wie üblich darunter */
val LocalUnderHeader = compositionLocalOf { 0.dp }

/** Wie `Scaffold`; mit Liquid Glass in der ganzen App schwebt die Kopfzeile über dem Inhalt */
@Composable
fun MegaScaffold(
	modifier: Modifier = Modifier,
	topBar: @Composable () -> Unit = {},
	bottomBar: @Composable () -> Unit = {},
	floatingActionButton: @Composable () -> Unit = {},
	containerColor: Color = MaterialTheme.colorScheme.background,
	contentColor: Color = contentColorFor(containerColor),
	contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
	backdrop: HazeState? = rememberPageBackdrop(),
	content: @Composable (PaddingValues) -> Unit,
) {
	val floating = LocalMegaDesign.current.liquidAll && backdrop != null
	Scaffold(
		modifier = modifier,
		topBar = {
			if (floating) CompositionLocalProvider(LocalHeaderBackdrop provides backdrop) {
				// Tippen auf die Kopfzeile darf nicht den Inhalt darunter treffen
				Box(Modifier.scrollEdge(backdrop).pointerInput(Unit) { detectTapGestures { } }) { topBar() }
			} else topBar()
		},
		bottomBar = bottomBar,
		floatingActionButton = floatingActionButton,
		containerColor = containerColor,
		contentColor = contentColor,
		contentWindowInsets = contentWindowInsets,
	) { padding ->
		if (floating) CompositionLocalProvider(LocalUnderHeader provides padding.calculateTopPadding()) {
			Box(Modifier.fillMaxSize().pageBackdrop(backdrop)) { content(padding) }
		} else content(padding)
	}
}

/**
 * Für scrollende Listen: zieht die Liste bis hinter die Kopfzeile nach oben. Der Platz muss innen wieder frei
 * bleiben, also `contentPadding` oben um [LocalUnderHeader] vergrößern.
 */
@Composable
fun Modifier.underHeader(): Modifier {
	val space = LocalUnderHeader.current
	if (space <= 0.dp) return this
	return this.layout { measurable, constraints ->
		if (constraints.maxHeight == Constraints.Infinity) {
			val placeable = measurable.measure(constraints)
			return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
		}
		val extra = space.roundToPx()
		val placeable = measurable.measure(
			constraints.copy(
				minHeight = if (constraints.minHeight > 0) constraints.minHeight + extra else 0,
				maxHeight = constraints.maxHeight + extra
			)
		)
		layout(placeable.width, (placeable.height - extra).coerceAtLeast(0)) { placeable.place(0, -extra) }
	}
}

/**
 * Weiche Kante unter schwebendem Glas: Der Inhalt aus [backdrop] verschwimmt zum Rand hin und geht in die
 * Hintergrundfarbe über. [top] = Kante oben (Kopfzeile), sonst unten (Leiste).
 */
@Composable
fun Modifier.scrollEdge(backdrop: HazeState?, top: Boolean = true): Modifier {
	if (backdrop == null) return this
	val background = MaterialTheme.colorScheme.background.copy(alpha = 1f)
	val blur = !LocalMegaDesign.current.reducedEffects
	val layer = rememberGraphicsLayer()
	var position by remember { mutableStateOf(Offset.Unspecified) }
	return this
		.onGloballyPositioned { position = it.positionOnScreen() }
		.drawBehind {
			if (!position.isSpecified || size.minDimension < 1f) return@drawBehind
			val start = if (top) 0f else size.height
			val end = size.height - start
			if (blur) {
				layer.record {
					drawRect(background)
					drawBackdrop(backdrop, position)
				}
				layer.clip = true
				val radius = 7.dp.toPx()
				layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
				drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint()) }
				drawLayer(layer)
				drawRect(
					Brush.verticalGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color.Transparent, startY = start, endY = end),
					blendMode = BlendMode.DstIn
				)
				drawIntoCanvas { it.restore() }
			}
			val strong = if (top) 0.86f else 0.6f
			drawRect(
				Brush.verticalGradient(
					0f to background.copy(alpha = strong),
					0.55f to background.copy(alpha = strong * 0.72f),
					1f to background.copy(alpha = 0f),
					startY = start, endY = end
				),
				size = Size(size.width, size.height)
			)
		}
}

/** Verkleinert die schwebende Leiste beim Runterscrollen und holt sie beim Hochscrollen zurück */
class BarShrinkConnection(private val state: MegaBarState, private val threshold: Float) : NestedScrollConnection {
	var enabled = false
	private var travelled = 0f

	override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
		val y = consumed.y
		if (!enabled || y == 0f || abs(consumed.x) > abs(y)) return Offset.Zero
		// Richtungswechsel: neu zählen, damit kleine Zitterer die Leiste nicht flackern lassen
		if (travelled * y < 0f) travelled = 0f
		travelled += y
		if (travelled < -threshold) state.shrunk = true
		else if (travelled > threshold) state.shrunk = false
		return Offset.Zero
	}
}
