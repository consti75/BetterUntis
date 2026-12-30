package com.sapuseven.untis.core.ui.mega

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/*
 * MEGA Untis: Liquid Glass, das auf den Finger reagiert, und Knöpfe als Glaskapseln.
 *
 * Wie unter iOS 26 leuchtet das Glas unter dem Finger auf, wächst ein wenig, lässt sich ziehen und federt zurück.
 * Ohne „Liquid Glass in der ganzen App“ sind alle Knöpfe die normalen Material-Knöpfe.
 */

/**
 * Lebendiges Glas: Lichtschein am Finger, Wachsen und elastisches Nachgeben. Beobachtet nur, der Klick bleibt
 * beim Knopf selbst.
 * @param followDrag auch weiterleuchten, wenn das Element das Ziehen selbst benutzt (Leiste)
 */
@Composable
fun Modifier.liquidTouch(shape: Shape, scale: Float = 1.08f, enabled: Boolean = true, followDrag: Boolean = false): Modifier {
	val design = LocalMegaDesign.current
	if (!design.liquidAll || design.reducedEffects || !enabled) return this
	val scope = rememberCoroutineScope()
	val press = remember { Animatable(0f) }
	val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
	var finger by remember { mutableStateOf(Offset.Zero) }
	return this
		.pointerInput(followDrag) {
			val limit = 9.dp.toPx()
			awaitEachGesture {
				val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
				finger = down.position
				scope.launch { press.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 700f)) }
				try {
					while (true) {
						val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
						// Die Seite scrollt: das war kein Druck auf den Knopf
						if (!change.pressed || (change.isConsumed && !followDrag && change.position != down.position)) break
						finger = change.position
						val d = change.position - down.position
						// Wie Gummi: je weiter der Finger zieht, desto weniger gibt das Glas nach
						val length = d.getDistance()
						val target = if (followDrag || length < 1f) Offset.Zero else d * (limit / (length + limit * 4f))
						scope.launch { pull.snapTo(target) }
					}
				} finally {
					scope.launch { press.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 320f)) }
					scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.42f, stiffness = 320f)) }
				}
			}
		}
		.graphicsLayer {
			val grow = 1f + (scale - 1f) * press.value
			val p = pull.value
			val x = if (size.width > 0f) abs(p.x) / size.width else 0f
			val y = if (size.height > 0f) abs(p.y) / size.height else 0f
			scaleX = grow * (1f + x - y * 0.5f)
			scaleY = grow * (1f + y - x * 0.5f)
			translationX = p.x
			translationY = p.y
		}
		.drawWithContent {
			drawContent()
			val strength = press.value.coerceIn(0f, 1f)
			if (strength > 0.01f) drawOutline(
				shape.createOutline(size, layoutDirection, this),
				Brush.radialGradient(
					0f to Color.White.copy(alpha = 0.42f * strength),
					0.5f to Color.White.copy(alpha = 0.16f * strength),
					1f to Color.Transparent,
					center = finger,
					radius = (maxOf(size.width.coerceAtMost(size.height * 2.5f), size.height) * 1.1f).coerceAtLeast(1f)
				),
				blendMode = BlendMode.Plus
			)
		}
}

/** Fenster ploppen aus der Mitte auf, statt nur eingeblendet zu werden */
@Composable
internal fun Modifier.liquidPop(): Modifier {
	val design = LocalMegaDesign.current
	if (!design.liquidAll || design.reducedEffects) return this
	val open = remember { Animatable(0f) }
	LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f)) }
	return this.graphicsLayer {
		val s = 0.86f + 0.14f * open.value
		scaleX = s
		scaleY = s
		alpha = (open.value * 2.5f).coerceIn(0f, 1f)
	}
}

/** Knopfreihe unten in einem Fenster: `true` = bestätigen (kräftig), `false` = die übrigen; `null` = kein Fenster */
internal val LocalDialogButton = staticCompositionLocalOf<Boolean?> { null }

/** Glaskapsel mit Lichtkante; [fill] ist die Grundfarbe des Glases */
@Composable
private fun GlassCapsule(
	onClick: () -> Unit,
	modifier: Modifier,
	enabled: Boolean,
	fill: Brush,
	contentColor: Color,
	edge: Brush?,
	minHeight: Dp = 44.dp,
	horizontal: Dp = 20.dp,
	selected: Boolean? = null,
	content: @Composable RowScope.() -> Unit,
) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.Center,
		modifier = modifier
			.liquidTouch(CircleShape, 1.05f, enabled)
			.alpha(if (enabled) 1f else 0.4f)
			.clip(CircleShape)
			.background(fill, CircleShape)
			.then(if (edge != null) Modifier.border(MegaGlassDefaults.EdgeWidth, edge, CircleShape) else Modifier)
			.clickable(enabled = enabled, role = if (selected == null) Role.Button else Role.Checkbox, onClick = onClick)
			.then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
			.defaultMinSize(minWidth = 58.dp, minHeight = minHeight)
			.padding(horizontal = horizontal, vertical = 6.dp)
	) {
		CompositionLocalProvider(LocalContentColor provides contentColor) {
			ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
		}
	}
}

/** Farbiges Glas: oben heller, damit es gewölbt wirkt */
private fun tintedGlass(color: Color) = Brush.verticalGradient(listOf(lerp(color, Color.White, 0.16f), color))

/** Farbloses Glas für Knöpfe im Inhalt */
@Composable
private fun plainGlass(): Brush {
	val base = if (MegaGlassDefaults.isDark()) lerp(MaterialTheme.colorScheme.background, Color.White, 0.2f) else Color.White
	return Brush.verticalGradient(listOf(base.copy(alpha = 0.95f), base.copy(alpha = 0.7f)))
}

/** Wichtiger Knopf: mit Liquid Glass eine Kapsel aus farbigem Glas */
@Composable
fun MegaButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	shape: Shape = ButtonDefaults.shape,
	colors: ButtonColors = ButtonDefaults.buttonColors(),
	content: @Composable RowScope.() -> Unit,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		Button(onClick = onClick, modifier = modifier, enabled = enabled, shape = shape, colors = colors, content = content)
		return
	}
	GlassCapsule(onClick, modifier, enabled, tintedGlass(colors.containerColor), colors.contentColor, liquidEdge(MegaGlassDefaults.isDark()), content = content)
}

/** Zweitwichtiger Knopf: mit Liquid Glass eine farblose Glaskapsel, außer [colors] ist angegeben */
@Composable
fun MegaTonalButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	colors: ButtonColors? = null,
	content: @Composable RowScope.() -> Unit,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		FilledTonalButton(
			onClick = onClick, modifier = modifier, enabled = enabled,
			colors = colors ?: ButtonDefaults.filledTonalButtonColors(), content = content
		)
		return
	}
	GlassCapsule(
		onClick, modifier, enabled,
		if (colors != null) tintedGlass(colors.containerColor) else plainGlass(),
		colors?.contentColor ?: MaterialTheme.colorScheme.onSurface,
		liquidEdge(MegaGlassDefaults.isDark()), content = content
	)
}

/** Umrandeter Knopf: mit Liquid Glass eine farblose Glaskapsel */
@Composable
fun MegaOutlinedButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	content: @Composable RowScope.() -> Unit,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		OutlinedButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
		return
	}
	GlassCapsule(
		onClick, modifier, enabled, plainGlass(), MaterialTheme.colorScheme.primary,
		liquidEdge(MegaGlassDefaults.isDark()), content = content
	)
}

/**
 * Textknopf: in der Knopfreihe eines Fensters mit Liquid Glass eine Kapsel, sonst wie gewohnt
 * @param prominent `false`, wenn neben ihm ein wichtigerer Bestätigen-Knopf steht (nur einer ist farbig)
 */
@Composable
fun MegaTextButton(
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	prominent: Boolean = true,
	content: @Composable RowScope.() -> Unit,
) {
	val confirm = LocalDialogButton.current?.let { it && prominent }
	if (confirm == null || !LocalMegaDesign.current.liquidAll) {
		TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
		return
	}
	val scheme = MaterialTheme.colorScheme
	// Kein Glas auf Glas: auf der Scheibe des Fensters liegen gefüllte Kapseln
	GlassCapsule(
		onClick, modifier, enabled,
		if (confirm) tintedGlass(scheme.primary) else Brush.verticalGradient(List(2) { scheme.onSurface.copy(alpha = 0.1f) }),
		if (confirm) scheme.onPrimary else scheme.onSurface,
		if (confirm) liquidEdge(MegaGlassDefaults.isDark()) else null,
		content = content
	)
}

/** Textknopf in der Kopfzeile: mit Liquid Glass eine Kapsel aus brechendem Glas */
@Composable
fun MegaBarTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
	val glass = Modifier.liquidTouch(CircleShape, 1.06f, enabled).headerGlassOrNull(null)
	if (glass == null) {
		TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
		return
	}
	Box(modifier.padding(horizontal = 4.dp).then(glass)) {
		TextButton(onClick = onClick, enabled = enabled, content = content)
	}
}

/** Auswahl-Chip: mit Liquid Glass eine kleine Glaskapsel */
@Composable
fun MegaFilterChip(
	selected: Boolean,
	onClick: () -> Unit,
	label: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	leadingIcon: @Composable (() -> Unit)? = null,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled, leadingIcon = leadingIcon)
		return
	}
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	GlassCapsule(
		onClick, modifier.padding(vertical = 4.dp), enabled,
		if (selected) tintedGlass(scheme.primary) else plainGlass(),
		if (selected) scheme.onPrimary else scheme.onSurface,
		liquidEdge(dark), minHeight = 36.dp, horizontal = 14.dp, selected = selected
	) {
		leadingIcon?.let { Box(Modifier.padding(end = 6.dp)) { it() } }
		label()
	}
}
