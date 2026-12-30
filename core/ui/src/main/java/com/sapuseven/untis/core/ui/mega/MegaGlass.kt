package com.sapuseven.untis.core.ui.mega

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

/*
 * MEGA Untis: experimentelles neues Design.
 *
 * Die schwebende Glas-Leiste ist der Leiste der Morphe-App nachempfunden
 * (https://github.com/MorpheApp/morphe-manager, GPLv3): eine runde Pille über dem Inhalt,
 * darunter verschwimmt der Inhalt, die Auswahl gleitet von Knopf zu Knopf.
 */

/** Einstellungen des Designs, und wie viel Platz unten für die schwebende Leiste frei bleiben muss. */
@Immutable
data class MegaDesign(
	val glassBlur: Boolean = true,
	/** Beschriftung unter den Symbolen der Leiste (aus = größere Symbole) */
	val barLabels: Boolean = true,
	/** Experimentell: Glas-Optik der Leiste in der ganzen App (siehe MegaGlassEverywhere.kt) */
	val glassEverywhere: Boolean = false,
	/** Woher die Farbflecken kommen (siehe [MegaGlassColors]) */
	val glassColorMode: Int = MegaGlassColors.THEME,
	/** Farben für „wie der Stundenplan“ und „eigene Farben“ */
	val glassColors: List<Color> = emptyList(),
	/** Deckkraft der Glasflächen (0 = klar, 1 = deckend) */
	val glassOpacity: Float = 0.55f,
	/** Unschärfe hinter der schwebenden Leiste */
	val glassBlurRadius: Dp = 24.dp,
	/** Helligkeit der Lichtkante (0 = keine Kante) */
	val glassRim: Float = 0.6f,
	/** Stärke der Farbflecken im Hintergrund (1 = normal) */
	val glassColorStrength: Float = 1f,
	/** Glas in der Designfarbe tönen statt weiß/rauchgrau */
	val glassTint: Boolean = false,
	/** Energiesparmodus (bzw. niedriger Akku): weniger Effekte, kürzere Übergänge (siehe MegaPowerSave.kt) */
	val reducedEffects: Boolean = false,
	/** „Liquid Glass“ der schwebenden Leiste (siehe MegaLiquidGlass.kt) */
	val liquid: MegaLiquid = MegaLiquid(),
) {
	/** Platz über der Navigationsleiste des Systems, den die schwebende Leiste belegt. */
	val bottomBarSpace get() = MegaGlassDefaults.BarHeight + MegaGlassDefaults.BarBottomMargin + 8.dp
}

val LocalMegaDesign = staticCompositionLocalOf { MegaDesign() }

/** Woher die Farben hinter der Glas-Optik kommen (gleiche Nummern wie GlassColorMode in settings.proto) */
object MegaGlassColors {
	const val THEME = 0
	const val TIMETABLE = 1
	const val COLORFUL = 2
	const val CUSTOM = 3
	const val PLAIN = 4
}

/** Ebenen über dem Inhalt (z. B. die Stunden-Details) blenden die schwebende Leiste aus. */
@Stable
class MegaBarState {
	var overlayOpen by mutableStateOf(false)

	/** Eine Seite der Leiste (Hausaufgaben, Prüfungen, …) liegt über dem Stundenplan. */
	var pageOverlay by mutableStateOf(false)

	/**
	 * Zählt hoch, wenn „Mehr“ unten erneut angetippt wird, während „Mehr“ schon offen ist:
	 * Die Mehr-Seite schließt dann alle Untermenüs und springt nach oben (MEGA Untis).
	 */
	var moreReselected by mutableStateOf(0)

	/** Zählt hoch, wenn „Stundenplan“ angetippt wird, während er schon offen ist: zurück zur aktuellen Woche */
	var timetableReselected by mutableStateOf(0)
}

val LocalMegaBarState = staticCompositionLocalOf { MegaBarState() }

/** Der Inhalt, den schwebende Glasflächen verschwimmen lassen. Null = keine Unschärfe, nur getönte Fläche. */
val LocalGlassHaze = staticCompositionLocalOf<HazeState?> { null }

object MegaGlassDefaults {
	val BarHeight = 64.dp
	val BarBottomMargin = 12.dp
	val ActionHeight = 52.dp
	val BarInset = 6.dp
	val SlotMaxWidth = 96.dp
	val LabelPadding = 4.dp
	val EdgeWidth = 1.dp

	@Composable
	fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

	/** Getönte Glasfläche (durchscheinend). Mit „Glas-Optik überall“ helles Milchglas statt Grau. */
	@Composable
	fun containerColor(selected: Boolean = false): Color {
		val dark = isDark()
		if (LocalMegaDesign.current.glassEverywhere) return MegaFrost.fill(selected, dark)
		return if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (dark) 0.55f else 0.72f)
		else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.35f else 0.6f)
	}

	@Composable
	fun contentColor(selected: Boolean = false): Color =
		if (selected) MaterialTheme.colorScheme.onPrimaryContainer
		else MaterialTheme.colorScheme.onSurfaceVariant

	/** Feiner Rand, der die Glasfläche vom Hintergrund abhebt. */
	@Composable
	fun borderColor(selected: Boolean = false): Color {
		val dark = isDark()
		if (LocalMegaDesign.current.glassEverywhere) return MegaFrost.edge(selected, dark)
		return if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.55f else 0.45f)
		else MaterialTheme.colorScheme.outline.copy(alpha = if (dark) 0.4f else 0.6f)
	}

	/** Rand als Verlauf: oben links hell wie eine Lichtkante, unten rechts schwach (nur „Glas-Optik überall“) */
	@Composable
	fun borderBrush(selected: Boolean = false): Brush =
		if (LocalMegaDesign.current.glassEverywhere) MegaFrost.edgeBrush(selected, isDark())
		else SolidColor(borderColor(selected))
}

/**
 * Füllt eine Fläche wie Glas: Ist [haze] da, verschwimmt der Inhalt darunter unter der Tönung [glass],
 * sonst wird die Tönung deckend auf den Hintergrund gelegt.
 */
@Composable
fun Modifier.glassFill(
	glass: Color,
	shape: Shape,
	haze: HazeState? = LocalGlassHaze.current,
): Modifier {
	val screen = MaterialTheme.colorScheme.background
	val solid = glass.compositeOver(screen)
	val design = LocalMegaDesign.current
	if (haze == null || design.glassBlurRadius <= 0.dp) return this.background(solid, shape)
	// Deckkraft und Unschärfe sind einstellbar (wie bei den Glas-Leisten von Morphe)
	val tintAlpha = design.glassOpacity.coerceIn(0f, 1f)
	val radius = design.glassBlurRadius
	return this
		.clip(shape)
		.hazeEffect(haze) {
			backgroundColor = screen
			tints = listOf(HazeTint(solid.copy(alpha = tintAlpha)))
			fallbackTint = HazeTint(solid)
			blurRadius = radius
			noiseFactor = 0f
			inputScale = HazeInputScale.Auto
		}
}

/**
 * Glasfläche mit Rand – für Karten, Knöpfe und Leisten im neuen Design (ohne Unschärfe).
 *
 * [panel] = große Fläche auf dem Seitenhintergrund: Mit „Glas-Optik überall“ bleibt sie durchscheinend,
 * damit der Farbverlauf dahinter durchschimmert. Knöpfe über anderem Inhalt bleiben deckend.
 */
@Composable
fun Modifier.glassCard(shape: Shape, selected: Boolean = false, panel: Boolean = false): Modifier {
	if (LocalMegaDesign.current.glassEverywhere) {
		val dark = MegaGlassDefaults.isDark()
		// Milchglas: oben etwas heller als unten, dazu eine leuchtende Kante
		val fill = if (panel) MegaFrost.fillBrush(selected, dark)
		else SolidColor(MegaFrost.fill(selected, dark).compositeOver(MaterialTheme.colorScheme.background))
		return this
			.background(fill, shape)
			.border(MegaGlassDefaults.EdgeWidth, MegaFrost.edgeBrush(selected, dark), shape)
			.clip(shape)
	}
	val color = MegaGlassDefaults.containerColor(selected).compositeOver(MaterialTheme.colorScheme.background)
	return this
		.background(color, shape)
		.border(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderColor(selected), shape)
		.clip(shape)
}

/** Knöpfe geben beim Drücken leicht nach. */
@Composable
fun Modifier.pressScale(interactionSource: MutableInteractionSource, pressedScale: Float = 0.94f): Modifier {
	val pressed by interactionSource.collectIsPressedAsState()
	val scale by animateFloatAsState(
		if (pressed) pressedScale else 1f,
		spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
		label = "pressScale"
	)
	return this.graphicsLayer {
		scaleX = scale
		scaleY = scale
	}
}

@Immutable
class MegaPillItem(
	val icon: Painter,
	val label: String,
	val selected: Boolean,
	val onClick: () -> Unit,
)

/**
 * Die schwebende Glas-Leiste unten. Nimmt den Abstand zur Navigationsleiste des Systems selbst.
 */
@Composable
fun MegaPillBar(
	items: List<MegaPillItem>,
	modifier: Modifier = Modifier,
	showLabels: Boolean = LocalMegaDesign.current.barLabels,
) {
	Box(
		modifier = modifier
			.fillMaxWidth()
			.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
			.padding(start = 16.dp, end = 16.dp, bottom = MegaGlassDefaults.BarBottomMargin),
		contentAlignment = Alignment.Center
	) {
		MegaPill(
			items = items,
			showLabels = showLabels,
			modifier = Modifier
				.widthIn(max = MegaGlassDefaults.BarInset * 2 + MegaGlassDefaults.SlotMaxWidth * items.size)
				.fillMaxWidth()
				// Festtags-Optik: Zweige an den Ecken der Leiste
				.megaSeasonSprig()
				.megaSeasonSprig(atEnd = true)
		)
	}
}

/** Die Leiste selbst, ohne Abstände zum Bildschirmrand (auch für die Vorschau in den Einstellungen) */
@Composable
fun MegaPill(items: List<MegaPillItem>, modifier: Modifier = Modifier, showLabels: Boolean = LocalMegaDesign.current.barLabels) {
	val shape = CircleShape
	val design = LocalMegaDesign.current
	val haze = LocalGlassHaze.current
	val shaders = rememberLiquidShaders(design.liquidActive && haze != null)
	val liquid = shaders != null && haze != null
	val density = LocalDensity.current
	val haptics = LocalHapticFeedback.current

	// Wo jeder Knopf liegt, damit die Auswahl dorthin gleiten kann
	val slots = remember { mutableStateMapOf<Int, IntRange>() }
	val selectedIndex = items.indexOfFirst { it.selected }

	// Finger auf der Leiste: Die Auswahl folgt ihm, beim Loslassen öffnet sich die Seite darunter
	var dragX by remember { mutableStateOf<Float?>(null) }
	val currentItems by rememberUpdatedState(items)
	fun slotAt(x: Float): Int? = slots.entries
		.filter { it.key in currentItems.indices }
		.minByOrNull { kotlin.math.abs((it.value.first + it.value.last) / 2f - x) }?.key
	val activeIndex by remember { derivedStateOf { dragX?.let(::slotAt) } }
	val shownIndex = activeIndex ?: selectedIndex

	Box(
		modifier = modifier
			.height(MegaGlassDefaults.BarHeight)
			.then(if (liquid) Modifier.shadow(5.dp, shape, clip = false) else Modifier)
	) {
		val lens = if (liquid) rememberLens(slots[shownIndex], dragX) else null
		if (liquid) LiquidBackground(shaders!!, haze!!, lens!!, Modifier.matchParentSize())
		else Box(
			Modifier
				.matchParentSize()
				.glassFill(MegaGlassDefaults.containerColor(), shape)
				.border(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderBrush(), shape)
		)
		BoxWithConstraints(
			modifier = Modifier
				.fillMaxSize()
				.then(
					if (liquid) Modifier.graphicsLayer {
						// Nur solange sich die Linse bewegt – in Ruhe bleiben Symbole und Schrift ganz scharf
						val lift = lens!!.lift.value
						val rect = lens.rect(density.density)
						renderEffect = if (lift > 0.01f && rect != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU)
							shaders!!.lensEffect(density.density, design.liquid, rect, lift)
						else null
					} else Modifier
				)
				.padding(horizontal = MegaGlassDefaults.BarInset)
				.then(
					if (liquid && design.liquid.drag) Modifier.pointerInput(Unit) {
						detectHorizontalDragGestures(
							onDragStart = { dragX = it.x },
							onDragCancel = { dragX = null },
							onDragEnd = {
								val item = dragX?.let(::slotAt)?.let(currentItems::getOrNull)
								dragX = null
								if (item != null && !item.selected) item.onClick()
							},
						) { change, _ ->
							change.consume()
							val before = dragX?.let(::slotAt)
							dragX = change.position.x.coerceIn(0f, size.width.toFloat())
							if (before != null && dragX?.let(::slotAt) != before) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
						}
					} else Modifier
				)
		) {
			val weights = if (showLabels) pillLabelWeights(items.map { it.label }, maxWidth) else items.map { 1f }

			if (!liquid) SelectionIndicator(
				span = slots[selectedIndex],
				modifier = Modifier.align(AbsoluteAlignment.CenterLeft)
			)

			Row(
				modifier = Modifier.fillMaxSize(),
				verticalAlignment = Alignment.CenterVertically
			) {
				items.forEachIndexed { index, item ->
					PillAction(
						item = item,
						active = index == shownIndex,
						liquid = liquid,
						weight = weights[index],
						showLabel = showLabels,
						modifier = Modifier.onPlaced { coordinates ->
							val left = coordinates.positionInParent().x.roundToInt()
							slots[index] = left until left + coordinates.size.width
						}
					)
				}
			}
		}
	}
}

/** Lage der Auswahl-Linse in der Leiste; [lift] = 1, solange sie gezogen wird oder unterwegs ist */
private class PillLens(
	private val left: androidx.compose.runtime.State<Float>,
	private val right: androidx.compose.runtime.State<Float>,
	val lift: androidx.compose.runtime.State<Float>,
	private val visible: Boolean,
) {
	fun rect(density: Float): Rect? {
		if (!visible || right.value <= left.value) return null
		val inset = MegaGlassDefaults.BarInset.value * density
		val grow = 3f * density * lift.value
		val top = (MegaGlassDefaults.BarHeight - MegaGlassDefaults.ActionHeight).value / 2 * density
		return Rect(
			inset + left.value - grow,
			top - grow,
			inset + right.value + grow,
			top + MegaGlassDefaults.ActionHeight.value * density + grow,
		)
	}
}

/** Zwei Federn: Die vordere Kante eilt voraus, die hintere zieht nach – so streckt sich die Linse wie ein Tropfen. */
@Composable
private fun rememberLens(span: IntRange?, dragX: Float?): PillLens {
	val width = ((span?.last ?: -1) + 1 - (span?.first ?: 0)).toFloat()
	val targetLeft = if (dragX != null) dragX - width / 2 else (span?.first ?: 0).toFloat()
	val last = remember { floatArrayOf(targetLeft) }
	val toRight = remember(targetLeft) { (targetLeft >= last[0]).also { last[0] = targetLeft } }
	fun edge(front: Boolean) = spring<Float>(dampingRatio = 0.78f, stiffness = if (dragX != null) 900f else if (front) 460f else 220f)
	// Bis die Knöpfe ihren Platz haben, ist die Linse unsichtbar und springt dann direkt an ihren Platz
	val placed = remember(span == null) { span != null }
	val left = remember(placed) { androidx.compose.animation.core.Animatable(targetLeft) }
	val right = remember(placed) { androidx.compose.animation.core.Animatable(targetLeft + width) }
	androidx.compose.runtime.LaunchedEffect(left, targetLeft) { left.animateTo(targetLeft, edge(front = !toRight)) }
	androidx.compose.runtime.LaunchedEffect(right, targetLeft + width) { right.animateTo(targetLeft + width, edge(front = toRight)) }
	val moving by remember(left, right) {
		derivedStateOf { kotlin.math.abs(left.value - left.targetValue) > 8f || kotlin.math.abs(right.value - right.targetValue) > 8f }
	}
	val lift = animateFloatAsState(if (dragX != null || moving) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 380f), label = "pillLensLift")
	return remember(left, right, lift, placed) { PillLens(left.asState(), right.asState(), lift, placed) }
}

@Composable
private fun LiquidBackground(shaders: MegaLiquidShaders, haze: HazeState, lens: PillLens, modifier: Modifier) {
	val design = LocalMegaDesign.current
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val tint = when {
		design.glassTint -> scheme.primaryContainer
		dark -> scheme.surfaceContainer
		else -> Color.White
	}
	val lensColor = scheme.primaryContainer.copy(alpha = design.liquid.lensColor)
	val background = scheme.background
	var position by remember { mutableStateOf(Offset.Unspecified) }
	Box(
		modifier
			.onGloballyPositioned { position = it.positionOnScreen() }
			.graphicsLayer {
				clip = true
				if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && size.width > 0f)
					renderEffect = shaders.glassEffect(size, density, design.liquid, dark, tint, lens.rect(density), lens.lift.value, lensColor)
			}
			// Den mitgezeichneten Inhalt selbst hinlegen: hazeEffect zeichnet ihn immer weich und oft verkleinert
			.drawBehind {
				drawRect(background)
				if (!position.isSpecified) return@drawBehind
				haze.areas.sortedBy { it.zIndex }.forEach { area ->
					val layer = area.contentLayer?.takeUnless { it.isReleased } ?: return@forEach
					val offset = area.positionOnScreen.takeIf { it.isSpecified } ?: return@forEach
					translate(offset.x - position.x, offset.y - position.y) { drawLayer(layer) }
				}
			}
	)
}

@Composable
private fun SelectionIndicator(span: IntRange?, modifier: Modifier = Modifier) {
	span ?: return
	val animation = spring<Int>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
	val left by animateIntAsState(span.first, animation, label = "pillIndicatorLeft")
	val width by animateIntAsState(span.last + 1 - span.first, animation, label = "pillIndicatorWidth")
	val density = LocalDensity.current

	Box(
		modifier = modifier
			.absoluteOffset { IntOffset(left, 0) }
			.width(with(density) { width.toDp() })
			.height(MegaGlassDefaults.ActionHeight)
			.background(MegaGlassDefaults.containerColor(selected = true), CircleShape)
			.border(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderBrush(selected = true), CircleShape)
	)
}

@Composable
private fun RowScope.PillAction(
	item: MegaPillItem,
	active: Boolean,
	liquid: Boolean,
	weight: Float,
	showLabel: Boolean,
	modifier: Modifier = Modifier,
) {
	val contentColor by animateColorAsState(
		// Durch das klare Glas scheint mehr durch – darum die kräftigere Schriftfarbe
		when {
			!liquid -> MegaGlassDefaults.contentColor(active)
			!active -> MaterialTheme.colorScheme.onSurface
			// Ohne Farbe in der Linse zeigt das Symbol selbst, was ausgewählt ist
			LocalMegaDesign.current.liquid.lensColor < 0.4f -> MaterialTheme.colorScheme.primary
			else -> MegaGlassDefaults.contentColor(true)
		},
		label = "pillContent"
	)
	val interactionSource = remember { MutableInteractionSource() }
	val haptics = LocalHapticFeedback.current

	Column(
		modifier = modifier
			.weight(weight)
			.height(MegaGlassDefaults.ActionHeight)
			.pressScale(interactionSource)
			.clip(CircleShape)
			.clickable(
				interactionSource = interactionSource,
				indication = ripple(),
				role = Role.Tab,
				onClick = {
					haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
					item.onClick()
				}
			)
			.semantics { selected = item.selected },
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center
	) {
		Icon(
			painter = item.icon,
			// ohne Beschriftung liest die Bedienungshilfe den Namen am Symbol vor
			contentDescription = if (showLabel) null else item.label,
			tint = contentColor,
			modifier = Modifier.size(if (showLabel) 22.dp else 28.dp)
		)
		if (showLabel) {
			val style = MaterialTheme.typography.labelSmall
			// Lange Namen (z. B. „Prüfungen & Noten“) werden etwas kleiner statt abgeschnitten
			androidx.compose.foundation.text.BasicText(
				text = item.label,
				style = style.copy(color = contentColor),
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
					minFontSize = 8.sp,
					maxFontSize = style.fontSize,
					stepSize = 0.5.sp
				),
				modifier = Modifier.padding(horizontal = MegaGlassDefaults.LabelPadding)
			)
		}
	}
}

/**
 * Breitenanteile der Knöpfe: gleich breit, solange jede Beschriftung in ihren Anteil passt,
 * sonst nach Länge der Beschriftung (der übrige Platz wird gleichmäßig verteilt), damit lange
 * Wörter wie „Hausaufgaben“ nicht abgeschnitten werden.
 */
@Composable
private fun pillLabelWeights(labels: List<String>, width: Dp): List<Float> {
	val measurer = rememberTextMeasurer()
	val style = MaterialTheme.typography.labelSmall
	val density = LocalDensity.current
	val labelWidths = remember(labels, style, density) {
		labels.map { label ->
			with(density) { measurer.measure(label, style, maxLines = 1).size.width.toDp() }
		}
	}
	return remember(labelWidths, width) {
		if (labels.isEmpty()) return@remember emptyList()
		val needed = labelWidths.map { it + MegaGlassDefaults.LabelPadding * 2 + 4.dp }
		val total = needed.fold(0.dp) { sum, w -> sum + w }
		when {
			needed.all { it <= width / labels.size } -> labels.map { 1f }
			total <= width -> needed.map { (it + (width - total) / labels.size).value }
			else -> needed.map { it.value }
		}
	}
}
