package com.sapuseven.untis.core.ui.mega

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/*
 * MEGA Untis: Pop-up-Fenster (Dialoge) im Stil der App.
 *
 * [MegaAlertDialog] kann überall statt `AlertDialog` benutzt werden (gleiche Parameter).
 * Ohne „Glas-Optik überall“ ist es der normale Material-Dialog. Mit Glas-Optik wird das Fenster zu
 * einer Glasscheibe: der Bildschirm dahinter wird unscharf (ab Android 12), das Fenster ist in der
 * Designfarbe getönt und hat eine helle Lichtkante – wie die Glas-Menüs von Morphe
 * (https://github.com/MorpheApp/morphe-patches, GPLv3).
 */

/** Ecken von Fenstern aus Liquid Glass: runder, passend zu den Kapsel-Knöpfen darin */
private val LiquidCorner = 34.dp

/** Wie stark Pop-up-Fenster in der Designfarbe getönt sind (neutrales Liquid Glass: gar nicht) */
@Composable
private fun megaDialogTint(dark: Boolean) = if (LocalMegaDesign.current.neutral) 0f else if (dark) 0.1f else 0.07f

/** Glas-Hintergrund eines Pop-up-Fensters; `blur` = der Bildschirm dahinter ist unscharf */
@Composable
fun Modifier.megaDialogGlass(shape: Shape, blur: Boolean, openBottom: Boolean = false, corner: Dp = 28.dp): Modifier {
	val scheme = MaterialTheme.colorScheme
	val dark = MegaGlassDefaults.isDark()
	// Liquid Glass in der ganzen App: gewölbte Scheibe, der Rand bricht die Seite dahinter
	liquidSurfaceOrNull(
		backdrop = LocalAppBackdrop.current,
		shape = shape,
		corner = corner,
		tint = lerp(if (dark) scheme.surfaceContainerHigh.copy(alpha = 1f) else Color.White, scheme.primaryContainer, 0.12f),
		minTint = 0.72f,
		minFrost = 10.dp,
		openBottom = openBottom,
		opensWithScale = true,
	)?.let { return it }
	val design = LocalMegaDesign.current
	// Grundton: Dialogfarbe leicht in Designfarbe getönt; mit Unschärfe dahinter durchsichtiger
	val tint = lerp(scheme.surfaceContainerHigh.copy(alpha = 1f), scheme.primary, megaDialogTint(dark))
	val opacity = design.glassOpacity.coerceIn(0f, 1f)
	val alpha = if (blur) (0.62f + opacity * 0.3f).coerceIn(0.6f, 0.95f) else 0.97f
	val top = lerp(tint, Color.White, if (dark) 0.06f else 0.35f).copy(alpha = alpha)
	val bottom = tint.copy(alpha = alpha)
	return this
		.clip(shape)
		.background(Brush.verticalGradient(listOf(top, bottom)))
		.border(MegaGlassDefaults.EdgeWidth, MegaFrost.edgeBrush(false, dark), shape)
}

/** Feste Farbe für Dialoge der Bibliothek (Glas-Optik: leicht getönt, deckend) */
@Composable
fun megaDialogContainerColor(): Color {
	val scheme = MaterialTheme.colorScheme
	if (!megaGlassEverywhere()) return scheme.surfaceContainerHigh
	val dark = MegaGlassDefaults.isDark()
	return lerp(scheme.surfaceContainerHigh.copy(alpha = 1f), scheme.primary, megaDialogTint(dark))
		.compositeOver(scheme.background.copy(alpha = 1f))
}

/**
 * Macht den Bildschirm hinter dem aktuellen Dialogfenster unscharf (ab Android 12, wenn das Gerät
 * es erlaubt). Muss *innerhalb* des Dialogs aufgerufen werden.
 * @return `true`, wenn die Unschärfe aktiv ist
 */
@Composable
fun rememberDialogBlurBehind(radius: Dp = 18.dp, dim: Float = 0.3f): Boolean {
	val window = (LocalView.current.parent as? DialogWindowProvider)?.window
	val px = with(LocalDensity.current) { radius.roundToPx() }
	val supported = remember(window) {
		Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
			window?.windowManager?.isCrossWindowBlurEnabled == true
	}
	DisposableEffect(window, supported, px) {
		if (window != null && supported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
			window.attributes = window.attributes.apply { blurBehindRadius = px }
			window.setDimAmount(dim)
		}
		onDispose { }
	}
	return supported && px > 0
}

/** Wie `AlertDialog` aus Material 3 – mit Glas-Optik als Glasscheibe */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MegaAlertDialog(
	onDismissRequest: () -> Unit,
	confirmButton: @Composable () -> Unit,
	modifier: Modifier = Modifier,
	dismissButton: @Composable (() -> Unit)? = null,
	icon: @Composable (() -> Unit)? = null,
	title: @Composable (() -> Unit)? = null,
	text: @Composable (() -> Unit)? = null,
	shape: Shape = AlertDialogDefaults.shape,
	containerColor: Color = AlertDialogDefaults.containerColor,
	iconContentColor: Color = AlertDialogDefaults.iconContentColor,
	titleContentColor: Color = AlertDialogDefaults.titleContentColor,
	textContentColor: Color = AlertDialogDefaults.textContentColor,
	tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
	properties: DialogProperties = DialogProperties(),
) {
	if (!megaGlassEverywhere()) {
		AlertDialog(
			onDismissRequest = onDismissRequest,
			confirmButton = confirmButton,
			modifier = modifier,
			dismissButton = dismissButton,
			icon = icon,
			title = title,
			text = text,
			shape = shape,
			containerColor = containerColor,
			iconContentColor = iconContentColor,
			titleContentColor = titleContentColor,
			textContentColor = textContentColor,
			tonalElevation = tonalElevation,
			properties = properties,
		)
		return
	}

	BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier, properties = properties) {
		val design = LocalMegaDesign.current
		val blur = rememberDialogBlurBehind(radius = if (design.glassBlur && !(design.liquidAll && LocalAppBackdrop.current != null)) design.glassBlurRadius else 0.dp)
		Box(
			Modifier
				.widthIn(min = 280.dp, max = 560.dp)
				.liquidPop()
				.megaDialogGlass(if (design.liquidAll) RoundedCornerShape(LiquidCorner) else shape, blur, corner = if (design.liquidAll) LiquidCorner else 28.dp)
		) {
			Column(Modifier.padding(24.dp)) {
				icon?.let {
					CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
						Box(
							Modifier
								.padding(bottom = 16.dp)
								.align(Alignment.CenterHorizontally)
						) { icon() }
					}
				}
				title?.let {
					CompositionLocalProvider(LocalContentColor provides titleContentColor) {
						ProvideTextStyle(MaterialTheme.typography.headlineSmall.let { if (design.liquidAll) it.copy(fontWeight = FontWeight.Bold) else it }) {
							Box(
								Modifier
									.padding(bottom = 16.dp)
									.align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally)
							) { title() }
						}
					}
				}
				text?.let {
					CompositionLocalProvider(LocalContentColor provides textContentColor) {
						ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
							Box(
								Modifier
									.weight(weight = 1f, fill = false)
									.padding(bottom = 24.dp)
									.align(Alignment.Start)
							) { text() }
						}
					}
				}
				CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
					ProvideTextStyle(MaterialTheme.typography.labelLarge) {
						FlowRow(
							horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
							verticalArrangement = Arrangement.spacedBy(if (design.liquidAll) 8.dp else 0.dp),
							modifier = Modifier.fillMaxWidth()
						) {
							CompositionLocalProvider(LocalDialogButton provides false) { dismissButton?.invoke() }
							CompositionLocalProvider(LocalDialogButton provides true) { confirmButton() }
						}
					}
				}
			}
		}
	}
}

/**
 * Fläche für eigene Dialoge (statt `Surface` in einem `Dialog`): normal deckend, mit Glas-Optik
 * eine Glasscheibe mit unscharfem Hintergrund.
 */
@Composable
fun MegaDialogSurface(
	modifier: Modifier = Modifier,
	shape: Shape = AlertDialogDefaults.shape,
	color: Color = AlertDialogDefaults.containerColor,
	tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
	content: @Composable () -> Unit,
) {
	if (!megaGlassEverywhere()) {
		androidx.compose.material3.Surface(modifier = modifier, shape = shape, color = color, tonalElevation = tonalElevation, content = content)
		return
	}
	val design = LocalMegaDesign.current
	val blur = rememberDialogBlurBehind(radius = if (design.glassBlur && !(design.liquidAll && LocalAppBackdrop.current != null)) design.glassBlurRadius else 0.dp)
	Box(modifier.liquidPop().megaDialogGlass(if (design.liquidAll) RoundedCornerShape(LiquidCorner) else shape, blur, corner = if (design.liquidAll) LiquidCorner else 28.dp)) {
		CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
	}
}
