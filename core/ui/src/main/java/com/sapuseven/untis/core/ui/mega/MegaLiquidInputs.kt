package com.sapuseven.untis.core.ui.mega

import android.os.Build
import androidx.annotation.IntRange
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.google.protobuf.MessageLite
import com.sapuseven.compose.protostore.data.SettingsDataSource
import com.sapuseven.compose.protostore.ui.preferences.DefaultSupportingContent
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.compose.protostore.ui.preferences.convertRangeToPair
import dev.chrisbanes.haze.HazeState
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.sapuseven.compose.protostore.R as ProtostoreR
import com.sapuseven.compose.protostore.ui.preferences.NumericInputPreference as MaterialNumericInputPreference
import com.sapuseven.compose.protostore.ui.preferences.RangeInputPreference as MaterialRangeInputPreference

/*
 * MEGA Untis: Aufklappmenüs, Schieberegler und Textfelder aus Liquid Glass.
 * Ohne „Liquid Glass in der ganzen App“ sind es die normalen Material-Bausteine.
 */

/** Inhalt, über dem sich ein Menü öffnet, falls es nicht die Seite ist (z. B. in einem Fenster von unten) */
val LocalMenuBackdrop = staticCompositionLocalOf<HazeState?> { null }

/** Aufklappmenü: mit Liquid Glass eine Glasscheibe, durch die der Inhalt dahinter schimmert */
@Composable
fun MegaDropdownMenu(
	expanded: Boolean,
	onDismissRequest: () -> Unit,
	modifier: Modifier = Modifier,
	offset: DpOffset = DpOffset(0.dp, 0.dp),
	shape: Shape = MenuDefaults.shape,
	containerColor: Color = MenuDefaults.containerColor,
	border: BorderStroke? = null,
	content: @Composable ColumnScope.() -> Unit,
) {
	val backdrop = LocalMenuBackdrop.current ?: LocalAppBackdrop.current
	if (!LocalMegaDesign.current.liquidAll || backdrop == null) {
		DropdownMenu(
			expanded = expanded,
			onDismissRequest = onDismissRequest,
			modifier = modifier,
			offset = offset,
			shape = shape,
			containerColor = containerColor,
			border = border,
			content = content
		)
		return
	}
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val glassShape = RoundedCornerShape(22.dp)
	val tint = lerp(if (dark) scheme.surfaceContainerHigh.copy(alpha = 1f) else Color.White, scheme.primaryContainer, 0.12f)
	DropdownMenu(
		expanded = expanded,
		onDismissRequest = onDismissRequest,
		offset = offset,
		shape = glassShape,
		containerColor = Color.Transparent,
		tonalElevation = 0.dp,
		shadowElevation = 8.dp,
		border = null,
		// Nur zusammengesetzt, solange das Menü offen ist
		modifier = (Modifier.liquidSurfaceOrNull(
			backdrop, glassShape, 22.dp, tint, minTint = 0.62f, minFrost = 8.dp, opensWithScale = true
		) ?: Modifier.background(tint, glassShape)).then(modifier),
		content = content
	)
}

/** Ein Satz Shader für alle Schieberegler – es wird immer nur einer bewegt */
private val sliderShaders: MegaLiquidShaders? by lazy {
	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { MegaLiquidShaders() }.getOrNull() else null
}

/** Schieberegler: der Griff ist eine Kapsel, die beim Anfassen zu klarem Glas wird und die Bahn darunter bricht */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MegaSlider(
	value: Float,
	onValueChange: (Float) -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
	@IntRange(from = 0) steps: Int = 0,
	onValueChangeFinished: (() -> Unit)? = null,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		Slider(
			value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
			valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished
		)
		return
	}
	val interaction = remember { MutableInteractionSource() }
	val dragged by interaction.collectIsDraggedAsState()
	val pressed by interaction.collectIsPressedAsState()
	val lift = animateFloatAsState(if (dragged || pressed) 1f else 0f, label = "sliderLift")
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val active = scheme.primary
	val rest = scheme.onSurface.copy(alpha = if (dark) 0.24f else 0.15f)
	Slider(
		value = value,
		onValueChange = onValueChange,
		modifier = modifier.alpha(if (enabled) 1f else 0.4f),
		enabled = enabled,
		valueRange = valueRange,
		steps = steps,
		onValueChangeFinished = onValueChangeFinished,
		interactionSource = interaction,
		thumb = { SliderThumb({ lift.value }, active, rest.compositeOver(scheme.background)) },
		track = { state ->
			Box(
				Modifier
					.fillMaxWidth()
					.height(6.dp)
					.drawBehind {
						val range = state.valueRange.endInclusive - state.valueRange.start
						val fraction = if (range <= 0f) 0f else ((state.value - state.valueRange.start) / range).coerceIn(0f, 1f)
						// Die Bahn reicht bis unter die Ränder des Griffs
						val over = SliderThumbWidth.toPx() / 2 - 2.dp.toPx()
						val round = CornerRadius(size.height / 2)
						drawRoundRect(rest, Offset(-over, 0f), Size(size.width + 2 * over, size.height), round)
						drawRoundRect(active, Offset(-over, 0f), Size(over + size.width * fraction, size.height), round)
					}
			)
		}
	)
}

private val SliderThumbWidth = 38.dp

@Composable
private fun SliderThumb(lift: () -> Float, active: Color, rest: Color) {
	val dark = MegaGlassDefaults.isDark()
	val liquid = LocalMegaDesign.current.liquid.copy(tint = 0.08f, blur = 0.dp)
	val background = MaterialTheme.colorScheme.background.copy(alpha = 1f)
	val edge = liquidEdge(dark)
	val layer = rememberGraphicsLayer()
	// Höhe 44 dp, damit sich der Regler gut treffen lässt
	Box(Modifier.size(SliderThumbWidth, 44.dp), contentAlignment = Alignment.Center) {
		Box(
			Modifier
				.graphicsLayer {
					scaleX = 1f + 0.28f * lift()
					scaleY = scaleX
				}
				.size(SliderThumbWidth, 24.dp)
				.shadow(4.dp, CircleShape, clip = false)
				.clip(CircleShape)
				.drawBehind {
					val amount = lift()
					val shaders = if (amount > 0.01f) sliderShaders else null
					if (shaders != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
						layer.record {
							drawRect(background)
							val bar = 6.dp.toPx()
							val top = (size.height - bar) / 2
							drawRect(rest, Offset(0f, top), Size(size.width, bar))
							drawRect(active, Offset(0f, top), Size(size.width / 2, bar))
						}
						layer.renderEffect = shaders.glassEffect(size, density, liquid, dark, Color.White, null, 0f, Color.Transparent)
						drawLayer(layer)
						drawRect(Color.White.copy(alpha = 1f - 0.9f * amount))
					} else drawRect(Color.White)
				}
				.border(MegaGlassDefaults.EdgeWidth, edge, CircleShape)
		)
	}
}

/** Textfeld: mit Liquid Glass eine durchscheinende Glasfläche mit Lichtkante, beim Schreiben in der Designfarbe umrandet */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MegaTextField(
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	label: @Composable (() -> Unit)? = null,
	placeholder: @Composable (() -> Unit)? = null,
	leadingIcon: @Composable (() -> Unit)? = null,
	trailingIcon: @Composable (() -> Unit)? = null,
	supportingText: @Composable (() -> Unit)? = null,
	isError: Boolean = false,
	visualTransformation: VisualTransformation = VisualTransformation.None,
	keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
	keyboardActions: KeyboardActions = KeyboardActions.Default,
	singleLine: Boolean = false,
	maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
	minLines: Int = 1,
	shape: Shape = OutlinedTextFieldDefaults.shape,
	colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
	if (!LocalMegaDesign.current.liquidAll) {
		OutlinedTextField(
			value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
			label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
			supportingText = supportingText, isError = isError, visualTransformation = visualTransformation,
			keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine,
			maxLines = maxLines, minLines = minLines, shape = shape, colors = colors
		)
		return
	}
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	val interaction = remember { MutableInteractionSource() }
	val focused by interaction.collectIsFocusedAsState()
	val glassShape = RoundedCornerShape(if (singleLine) 28.dp else 22.dp)
	val clear = Color.Transparent
	val fieldColors = TextFieldDefaults.colors(
		focusedContainerColor = clear, unfocusedContainerColor = clear, disabledContainerColor = clear, errorContainerColor = clear,
		focusedIndicatorColor = clear, unfocusedIndicatorColor = clear, disabledIndicatorColor = clear, errorIndicatorColor = clear,
	)
	val edge = when {
		isError -> SolidColor(scheme.error)
		focused -> SolidColor(scheme.primary)
		else -> liquidEdge(dark)
	}
	BasicTextField(
		value = value,
		onValueChange = onValueChange,
		modifier = modifier
			.then(if (isError) Modifier.semantics { error("") } else Modifier)
			.defaultMinSize(TextFieldDefaults.MinWidth, TextFieldDefaults.MinHeight),
		enabled = enabled,
		textStyle = LocalTextStyle.current.merge(MaterialTheme.typography.bodyLarge)
			.copy(color = scheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f)),
		cursorBrush = SolidColor(if (isError) scheme.error else scheme.primary),
		visualTransformation = visualTransformation,
		keyboardOptions = keyboardOptions,
		keyboardActions = keyboardActions,
		interactionSource = interaction,
		singleLine = singleLine,
		maxLines = maxLines,
		minLines = minLines,
		decorationBox = { inner ->
			TextFieldDefaults.DecorationBox(
				value = value,
				innerTextField = inner,
				enabled = enabled,
				singleLine = singleLine,
				visualTransformation = visualTransformation,
				interactionSource = interaction,
				isError = isError,
				label = label,
				placeholder = placeholder,
				leadingIcon = leadingIcon,
				trailingIcon = trailingIcon,
				supportingText = supportingText,
				shape = glassShape,
				colors = fieldColors,
				container = {
					Box(
						Modifier
							.background(
								Brush.verticalGradient(
									if (dark) listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.14f))
									else listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.8f))
								), glassShape
							)
							.border(if (focused || isError) 1.5.dp else MegaGlassDefaults.EdgeWidth, edge, glassShape)
					)
				}
			)
		}
	)
}

/** Regler-Einstellung wie aus der Bibliothek, aber mit [MegaSlider] */
@Composable
fun <Model : MessageLite, ModelBuilder : MessageLite.Builder> SliderPreference(
	title: (@Composable () -> Unit),
	summary: (@Composable () -> Unit)? = null,
	leadingContent: (@Composable () -> Unit)? = null,
	trailingContent: @Composable ((value: Float, enabled: Boolean) -> Unit)? = null,
	settingsDataSource: SettingsDataSource<Model, ModelBuilder>,
	value: (Model) -> Float,
	scope: CoroutineScope = rememberCoroutineScope(),
	enabledCondition: (Model) -> Boolean = { true },
	highlight: Boolean = false,
	valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
	@IntRange(from = 0) steps: Int = 0,
	showSeekBarValue: Boolean = false,
	onValueChange: (ModelBuilder.(value: Float) -> Unit)? = null,
	modifier: Modifier = Modifier,
) {
	Preference(
		title = title,
		summary = summary,
		supportingContent = { current, enabled ->
			Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
				MegaSlider(
					value = current,
					onValueChange = { new -> scope.launch { settingsDataSource.updateSettings { onValueChange?.invoke(this, new) } } },
					modifier = Modifier.weight(1f),
					enabled = enabled,
					valueRange = valueRange,
					steps = steps
				)
				if (showSeekBarValue) Text(
					modifier = Modifier
						.padding(start = 8.dp)
						.defaultMinSize(minWidth = 24.dp),
					style = MaterialTheme.typography.labelLarge,
					textAlign = TextAlign.End,
					text = DecimalFormat("0", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).run {
						maximumFractionDigits = 2
						isGroupingUsed = false
						format(current.toDouble())
					}
				)
			}
		},
		leadingContent = leadingContent,
		trailingContent = trailingContent,
		settingsDataSource = settingsDataSource,
		value = value,
		scope = scope,
		enabledCondition = enabledCondition,
		highlight = highlight,
		modifier = modifier
	)
}

@Composable
private fun InputDialog(title: @Composable () -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit, content: @Composable () -> Unit) {
	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = title,
		text = content,
		confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(ProtostoreR.string.dialog_ok)) } },
		dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(ProtostoreR.string.dialog_cancel)) } }
	)
}

private val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

/** Zahlen-Einstellung wie aus der Bibliothek, mit Liquid Glass aber im Glas-Fenster */
@Composable
fun <Model : MessageLite, ModelBuilder : MessageLite.Builder> NumericInputPreference(
	title: (@Composable () -> Unit),
	summary: (@Composable () -> Unit)? = null,
	supportingContent: @Composable ((value: String, enabled: Boolean) -> Unit)? = { current, enabled -> DefaultSupportingContent(current, enabled) },
	leadingContent: (@Composable () -> Unit)? = null,
	trailingContent: (@Composable (value: Int, enabled: Boolean) -> Unit)? = null,
	settingsDataSource: SettingsDataSource<Model, ModelBuilder>,
	value: (Model) -> Int,
	unit: String? = null,
	scope: CoroutineScope = rememberCoroutineScope(),
	enabledCondition: (Model) -> Boolean = { true },
	highlight: Boolean = false,
	onValueChange: (ModelBuilder.(checked: Int) -> Unit)? = null,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		MaterialNumericInputPreference(
			title, summary, supportingContent, leadingContent, trailingContent, settingsDataSource,
			value, unit, scope, enabledCondition, highlight, onValueChange
		)
		return
	}
	var input by remember { mutableStateOf<String?>(null) }
	Preference(
		title = title,
		summary = summary,
		supportingContent = { current, enabled -> supportingContent?.invoke(unit?.let { "$current $it" } ?: current.toString(), enabled) },
		leadingContent = leadingContent,
		trailingContent = trailingContent,
		settingsDataSource = settingsDataSource,
		value = value,
		scope = scope,
		enabledCondition = enabledCondition,
		highlight = highlight,
		onClick = { input = it.toString() }
	)
	input?.let { text ->
		InputDialog(
			title = title,
			onConfirm = {
				input = null
				scope.launch { settingsDataSource.updateSettings { onValueChange?.invoke(this, text.toIntOrNull() ?: 0) } }
			},
			onDismiss = { input = null }
		) {
			Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
				MegaTextField(text, { input = it }, Modifier.weight(1f), singleLine = true, keyboardOptions = NumberKeyboard)
				unit?.let { Text(it, Modifier.padding(start = 8.dp)) }
			}
		}
	}
}

/** Von-bis-Einstellung wie aus der Bibliothek, mit Liquid Glass aber im Glas-Fenster */
@Composable
fun <Model : MessageLite, ModelBuilder : MessageLite.Builder> RangeInputPreference(
	title: (@Composable () -> Unit),
	summary: (@Composable () -> Unit)? = null,
	supportingContent: @Composable ((value: String, enabled: Boolean) -> Unit)? = { current, enabled -> DefaultSupportingContent(current, enabled) },
	leadingContent: (@Composable () -> Unit)? = null,
	trailingContent: (@Composable (value: String, enabled: Boolean) -> Unit)? = null,
	settingsDataSource: SettingsDataSource<Model, ModelBuilder>,
	value: (Model) -> String,
	scope: CoroutineScope = rememberCoroutineScope(),
	enabledCondition: (Model) -> Boolean = { true },
	highlight: Boolean = false,
	onValueChange: (ModelBuilder.(checked: String) -> Unit)? = null,
) {
	if (!LocalMegaDesign.current.liquidAll) {
		MaterialRangeInputPreference(
			title, summary, supportingContent, leadingContent, trailingContent, settingsDataSource,
			value, scope, enabledCondition, highlight, onValueChange
		)
		return
	}
	var input by remember { mutableStateOf<Pair<String, String>?>(null) }
	Preference(
		title = title,
		summary = summary,
		supportingContent = { current, enabled -> if (current.isNotEmpty()) supportingContent?.invoke(current, enabled) },
		leadingContent = leadingContent,
		trailingContent = trailingContent,
		settingsDataSource = settingsDataSource,
		value = value,
		scope = scope,
		enabledCondition = enabledCondition,
		highlight = highlight,
		onClick = { current ->
			val range = current.convertRangeToPair()
			input = range?.first?.toString().orEmpty() to range?.second?.toString().orEmpty()
		}
	)
	input?.let { (from, to) ->
		InputDialog(
			title = title,
			onConfirm = {
				input = null
				scope.launch {
					settingsDataSource.updateSettings { onValueChange?.invoke(this, if (from.isNotBlank() && to.isNotBlank()) "$from-$to" else "") }
				}
			},
			onDismiss = { input = null }
		) {
			Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
				MegaTextField(
					from, { input = it to to }, Modifier.weight(1f).padding(end = 6.dp), singleLine = true, keyboardOptions = NumberKeyboard,
					label = { Text(stringResource(ProtostoreR.string.preference_range_from)) }
				)
				MegaTextField(
					to, { input = from to it }, Modifier.weight(1f).padding(start = 6.dp), singleLine = true, keyboardOptions = NumberKeyboard,
					label = { Text(stringResource(ProtostoreR.string.preference_range_to)) }
				)
			}
		}
	}
}
