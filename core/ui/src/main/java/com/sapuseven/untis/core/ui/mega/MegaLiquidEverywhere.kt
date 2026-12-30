package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.LayoutCoordinates
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.layout.Arrangement
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.protobuf.MessageLite
import com.sapuseven.compose.protostore.data.SettingsDataSource
import com.sapuseven.compose.protostore.ui.preferences.Preference
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * MEGA Untis: „Liquid Glass in der ganzen App“.
 *
 * Alles, was über dem Inhalt schwebt (Plus-Knöpfe, Pop-up-Fenster, Eingabe-Fenster von unten), wird zu
 * echtem Glas, das den Inhalt dahinter bricht. Schalter und Auswahlleisten bekommen eine Linse, die wie
 * in der Leiste unten gleitet. Karten im Inhalt bleiben Milchglas, damit Text gut lesbar ist.
 *
 * Alle Bausteine hier fallen ohne die Einstellung auf die normalen Material-Bausteine zurück.
 */

/** Liquid Glass gilt in der ganzen App, nicht nur in der Leiste */
val MegaDesign.liquidAll: Boolean get() = liquidActive && liquid.everywhere

/** Inhalt der ganzen App für Fenster darüber (Dialoge). Nie innerhalb der Seiten selbst verwenden! */
val LocalAppBackdrop = staticCompositionLocalOf<HazeState?> { null }

/**
 * Schwebende Fläche aus echtem Liquid Glass über [backdrop]. Der eigene Inhalt bleibt scharf.
 * @param corner Eckenradius; `null` = Kapsel/Kreis
 * @param minTint,minFrost Mindestwerte, damit Text auf großen Fenstern lesbar bleibt
 * @param openBottom die Unterkante liegt außerhalb des Bildschirms (Fenster von unten)
 * @param opensWithScale wächst beim Öffnen (Menü): die Lage auf dem Bildschirm so lange nachführen
 * @return `null`, wenn hier kein Liquid Glass möglich ist
 */
@Composable
internal fun Modifier.liquidSurfaceOrNull(
	backdrop: HazeState?,
	shape: Shape,
	corner: Dp?,
	tint: Color,
	minTint: Float = 0f,
	minFrost: Dp = 0.dp,
	openBottom: Boolean = false,
	opensWithScale: Boolean = false,
): Modifier? {
	val design = LocalMegaDesign.current
	val shaders = rememberLiquidShaders(design.liquidAll && backdrop != null)
	if (shaders == null || backdrop == null) return null
	val liquid = remember(design.liquid, minTint, minFrost) {
		design.liquid.copy(tint = maxOf(design.liquid.tint, minTint), blur = maxOf(design.liquid.blur, minFrost))
	}
	val dark = MegaGlassDefaults.isDark()
	val background = MaterialTheme.colorScheme.background.copy(alpha = 1f)
	val layer = rememberGraphicsLayer()
	var position by remember { mutableStateOf(Offset.Unspecified) }
	val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
	if (opensWithScale) LaunchedEffect(Unit) {
		repeat(40) {
			withFrameNanos { }
			coordinates[0]?.takeIf { it.isAttached }?.let { position = it.positionOnScreen() }
		}
	}
	return this
		.onGloballyPositioned {
			coordinates[0] = it
			position = it.positionOnScreen()
		}
		.clip(shape)
		.drawBehind {
			layer.record {
				drawRect(background)
				drawBackdrop(backdrop, position)
			}
			layer.clip = true
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && size.width >= 1f && size.height >= 1f)
				layer.renderEffect = shaders.glassEffect(
					size, density, liquid, dark, tint, null, 0f, Color.Transparent,
					corner = corner?.toPx(), openBottom = openBottom
				)
			drawLayer(layer)
		}
}

/** Zeichnet den mitgezeichneten Inhalt so, wie er hinter einer Fläche an [position] liegt */
internal fun DrawScope.drawBackdrop(backdrop: HazeState, position: Offset) {
	if (!position.isSpecified) return
	backdrop.areas.sortedBy { it.zIndex }.forEach { area ->
		val content = area.contentLayer?.takeUnless { it.isReleased } ?: return@forEach
		val offset = area.positionOnScreen.takeIf { it.isSpecified } ?: return@forEach
		translate(offset.x - position.x, offset.y - position.y) { drawLayer(content) }
	}
}

/** Schwebender Knopf (z. B. Plus): Liquid Glass über [backdrop], sonst `null` */
@Composable
fun Modifier.liquidButtonOrNull(backdrop: HazeState?): Modifier? {
	val dark = MegaGlassDefaults.isDark()
	val scheme = MaterialTheme.colorScheme
	// leicht abgesetzt, damit der Knopf als Knopf erkennbar bleibt; hell und neutral: reines Weiß
	val tint = lerp(
		if (dark) scheme.surfaceContainer else Color.White, scheme.primaryContainer,
		if (LocalMegaDesign.current.neutral && !dark) 0f else 0.7f
	)
	return Modifier.liquidSurfaceOrNull(backdrop, CircleShape, null, tint, minTint = 0.35f)
		?.let { this.shadow(6.dp, CircleShape, clip = false).then(it) }
}

/** Runder Knopf in Kopfzeilen (Zurück, Schließen …) – mit Liquid Glass eine kleine Glasperle */
@Composable
fun MegaBarIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
	if (!LocalMegaDesign.current.liquidAll) {
		IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
		return
	}
	val interaction = remember { MutableInteractionSource() }
	Box(modifier.size(52.dp).liquidTouch(CircleShape, 1.12f, enabled), contentAlignment = Alignment.Center) {
		Box(Modifier.size(44.dp).then(Modifier.headerGlassOrNull(null) ?: Modifier.shadow(3.dp, CircleShape, clip = false).glassPearl(CircleShape)))
		IconButton(onClick = onClick, enabled = enabled, interactionSource = interaction, content = content)
	}
}

/** Echtes Glas für Knöpfe in der Kopfzeile, unter der der Inhalt durchläuft; `null` = keine schwebende Kopfzeile */
@Composable
internal fun Modifier.headerGlassOrNull(corner: Dp?): Modifier? {
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val shape = if (corner == null) CircleShape else RoundedCornerShape(corner)
	val tint = if (dark) lerp(scheme.background.copy(alpha = 1f), Color.White, 0.2f) else Color.White
	return Modifier.liquidSurfaceOrNull(LocalHeaderBackdrop.current, shape, corner, tint, minTint = 0.45f, minFrost = 2.dp)
		?.let { this.shadow(4.dp, shape, clip = false).then(it) }
}

/** Gezeichnete Glasfläche ohne Brechung: für kleine Teile, hinter denen nur der Hintergrund liegt */
@Composable
private fun Modifier.glassPearl(shape: Shape): Modifier {
	val dark = MegaGlassDefaults.isDark()
	val base = if (dark) lerp(MaterialTheme.colorScheme.background, Color.White, 0.16f) else Color.White
	return this
		.background(Brush.verticalGradient(listOf(base.copy(alpha = if (dark) 0.85f else 0.95f), base.copy(alpha = 0.72f))), shape)
		.border(MegaGlassDefaults.EdgeWidth, liquidEdge(dark), shape)
}

/** Lichtkante wie bei gewölbtem Glas: zwei gegenüberliegende Ecken leuchten */
@Composable
internal fun liquidEdge(dark: Boolean): Brush {
	val gloss = LocalMegaDesign.current.liquid.gloss
	val bright = Color.White.copy(alpha = ((if (dark) 0.5f else 1f) * (0.4f + gloss)).coerceIn(0f, 1f))
	val dim = if (dark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
	return remember(bright, dim) { Brush.linearGradient(0f to bright, 0.35f to dim, 0.65f to dim, 1f to bright) }
}

/** Zeichnet die bewegte Linse von Schaltern und Auswahlleisten */
private fun DrawScope.drawThumb(left: Float, right: Float, top: Float, bottom: Float, color: Color, lift: Float, edge: Brush) {
	val radius = CornerRadius((bottom - top) / 2)
	val at = Offset(left, top)
	val size = Size((right - left).coerceAtLeast(1f), bottom - top)
	// weicher Schatten darunter, damit sie über der Bahn schwebt
	for (i in 1..3) drawRoundRect(
		Color.Black.copy(alpha = 0.035f), at + Offset(-i * density * 0.6f, i * density * 0.5f),
		Size(size.width + i * density * 1.2f, size.height + i * density * 0.8f), CornerRadius(radius.x + i * density)
	)
	drawRoundRect(color.copy(alpha = color.alpha * (1f - 0.45f * lift)), at, size, radius)
	drawRoundRect(edge, at, size, radius, style = Stroke(density))
}

/** Schalter: mit Liquid Glass eine Kapsel, deren Glaslinse von Seite zu Seite gleitet */
@Composable
fun MegaSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
	if (!LocalMegaDesign.current.liquidAll) {
		Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
		return
	}
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val haptics = LocalHapticFeedback.current
	val track by animateColorAsState(
		if (checked) scheme.primary else scheme.onSurface.copy(alpha = if (dark) 0.26f else 0.16f), label = "switchTrack"
	)
	val edge = liquidEdge(dark)
	val density = androidx.compose.ui.platform.LocalDensity.current
	val span = with(density) {
		val left = if (checked) 23.dp.roundToPx() else 3.dp.roundToPx()
		left until left + 34.dp.roundToPx()
	}
	val motion = rememberLensMotion(span)
	Box(
		modifier
			.then(
				if (onCheckedChange != null) Modifier.toggleable(
					value = checked, enabled = enabled, role = Role.Switch, interactionSource = null, indication = null
				) {
					haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
					onCheckedChange(it)
				} else Modifier
			)
			.alpha(if (enabled) 1f else 0.4f)
			.defaultMinSize(minHeight = 44.dp)
			.padding(vertical = 7.dp)
			.size(60.dp, 30.dp)
			.drawBehind {
				drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
				if (motion.placed) {
					val grow = 3.dp.toPx() * motion.lift
					drawThumb(motion.left - grow, motion.right + grow, 3.dp.toPx() - grow, size.height - 3.dp.toPx() + grow, Color.White, motion.lift, edge)
				}
			}
	)
}

/** Bereich in [MegaSegmentedRow]: entweder die Material-Leiste oder unsere Glas-Leiste */
@Stable
class MegaSegmentScope internal constructor(
	internal val row: RowScope,
	internal val material: SingleChoiceSegmentedButtonRowScope?,
	internal val report: (IntRange) -> Unit,
)

/** Auswahlleiste (statt `SingleChoiceSegmentedButtonRow`): mit Liquid Glass gleitet eine Glaslinse zur Auswahl */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MegaSegmentedRow(modifier: Modifier = Modifier, inHeader: Boolean = false, content: @Composable MegaSegmentScope.() -> Unit) {
	if (!LocalMegaDesign.current.liquidAll) {
		SingleChoiceSegmentedButtonRow(modifier) { MegaSegmentScope(this, this) {}.content() }
		return
	}
	val dark = MegaGlassDefaults.isDark()
	var span by remember { mutableStateOf<IntRange?>(null) }
	val motion = rememberLensMotion(span)
	val edge = liquidEdge(dark)
	val thumb = if (dark) lerp(MaterialTheme.colorScheme.background, Color.White, 0.3f) else Color.White
	val track = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.14f else 0.08f)
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = modifier
			.defaultMinSize(minHeight = 40.dp)
			// In der Kopfzeile läuft der Inhalt darunter durch: die Bahn ist dann selbst brechendes Glas
			.let { if (inHeader) it.headerGlassOrNull(null) ?: it else it }
			.drawBehind {
				drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
				if (motion.placed) {
					val inset = 3.dp.toPx()
					val grow = 3.dp.toPx() * motion.lift
					drawThumb(motion.left + inset - grow, motion.right - inset + grow, inset - grow, size.height - inset + grow, thumb, motion.lift, edge)
				}
			}
	) {
		val scope = remember(this) { MegaSegmentScope(this, null) { if (span != it) span = it } }
		scope.content()
	}
}

/** Ein Knopf in [MegaSegmentedRow] (gleiche Parameter wie `SegmentedButton`) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MegaSegmentScope.MegaSegment(
	selected: Boolean,
	onClick: () -> Unit,
	shape: Shape,
	enabled: Boolean = true,
	icon: @Composable () -> Unit = { SegmentedButtonDefaults.Icon(selected) },
	label: @Composable () -> Unit,
) {
	if (material != null) {
		with(material) { SegmentedButton(selected = selected, onClick = onClick, shape = shape, enabled = enabled, icon = icon, label = label) }
		return
	}
	val scheme = MaterialTheme.colorScheme
	val haptics = LocalHapticFeedback.current
	val color by animateColorAsState(if (selected) scheme.primary else scheme.onSurface, label = "segment")
	var bounds by remember { mutableStateOf<IntRange?>(null) }
	LaunchedEffect(selected, bounds) { if (selected) bounds?.let(report) }
	with(row) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.weight(1f)
				.onPlaced {
					val left = it.positionInParent().x.toInt()
					bounds = left until left + it.size.width
				}
				.clip(CircleShape)
				.clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.RadioButton) {
					if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
					onClick()
				}
				.semantics { this.selected = selected }
				.defaultMinSize(minHeight = 40.dp)
				.alpha(if (enabled) 1f else 0.4f)
				.padding(horizontal = 8.dp)
		) {
			CompositionLocalProvider(LocalContentColor provides color) {
				ProvideTextStyle(MaterialTheme.typography.labelLarge) { label() }
			}
		}
	}
}

/** Schalter-Einstellung wie aus der Bibliothek, aber mit [MegaSwitch] */
@Composable
fun <Model : MessageLite, ModelBuilder : MessageLite.Builder> SwitchPreference(
	title: @Composable () -> Unit,
	summary: (@Composable () -> Unit)? = null,
	supportingContent: @Composable ((value: Boolean, enabled: Boolean) -> Unit)? = null,
	leadingContent: (@Composable () -> Unit)? = null,
	settingsDataSource: SettingsDataSource<Model, ModelBuilder>,
	value: (Model) -> Boolean,
	scope: CoroutineScope = rememberCoroutineScope(),
	enabledCondition: (Model) -> Boolean = { true },
	highlight: Boolean = false,
	onValueChange: (ModelBuilder.(checked: Boolean) -> Unit)? = null,
	modifier: Modifier = Modifier,
) {
	val update: (Boolean) -> Unit = { checked ->
		scope.launch { settingsDataSource.updateSettings { onValueChange?.invoke(this, checked) } }
	}
	Preference(
		title = title,
		summary = summary,
		supportingContent = supportingContent,
		leadingContent = leadingContent,
		trailingContent = { current, enabled -> MegaSwitch(checked = current, onCheckedChange = update, enabled = enabled) },
		settingsDataSource = settingsDataSource,
		value = value,
		scope = scope,
		enabledCondition = enabledCondition,
		highlight = highlight,
		onClick = { current -> update(!current) },
		modifier = modifier
	)
}

/** Aufnahme des Seiteninhalts für einen schwebenden Knopf; `null`, wenn die App kein Liquid Glass nutzt */
@Composable
fun rememberPageBackdrop(): HazeState? = if (LocalMegaDesign.current.liquidAll) rememberHazeState() else null

/** Seiteninhalt für [rememberPageBackdrop] mitzeichnen (der Knopf selbst darf nicht darin liegen) */
fun Modifier.pageBackdrop(backdrop: HazeState?): Modifier = if (backdrop != null) hazeSource(backdrop) else this

/** Schwebender Knopf mit Symbol und optional Text; ohne Liquid Glass wird [fallback] gezeigt */
@Composable
fun MegaFloatingButton(
	backdrop: HazeState?,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	fallback: @Composable () -> Unit,
	content: @Composable RowScope.() -> Unit,
) {
	val interaction = remember { MutableInteractionSource() }
	val glass = Modifier.liquidTouch(CircleShape, 1.1f).liquidButtonOrNull(backdrop) ?: return fallback()
	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
		modifier = modifier
			.then(glass)
			.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
			.defaultMinSize(minWidth = 60.dp, minHeight = 60.dp)
			.padding(horizontal = 18.dp)
	) {
		CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer) {
			ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
		}
	}
}
