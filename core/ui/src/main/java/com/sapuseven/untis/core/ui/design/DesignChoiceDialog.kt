package com.sapuseven.untis.core.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaSegment
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.megaDesignOf
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.theme.AppThemeVariant

/**
 * Fenster zur Auswahl des Designs mit einer Vorschau zum Antippen. Das ganze Fenster zeigt sich im gerade
 * angesehenen Design; übernommen wird erst beim Tippen auf einen der beiden Knöpfe.
 *
 * @param beforeLiquid siehe [DesignChoice.old]
 * @param settingsPath wo man es später umstellt („Einstellungen → …“)
 * @param onChoose Umwandlung der Einstellungen des Profils
 * @param onDismiss Zurück-Taste ohne Auswahl
 */
@Composable
fun DesignChoiceDialog(
	settings: UserSettings,
	beforeLiquid: Boolean,
	settingsPath: String,
	onChoose: (transform: (UserSettings) -> UserSettings) -> Unit,
	onDismiss: () -> Unit,
) {
	// Vom Öffnen festgehalten, damit sich die Vorschau beim Speichern nicht noch einmal ändert
	val initial = remember { settings }
	val old = remember { DesignChoice.old(initial, beforeLiquid) }
	val liquid = remember { DesignChoice.liquid(initial, old) }
	var showLiquid by rememberSaveable { mutableStateOf(true) }
	val shown = if (showLiquid) liquid else old

	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)
	) {
		AppThemeVariant(neutralSurfaces = DesignChoice.isLiquid(shown)) {
			CompositionLocalProvider(LocalMegaDesign provides remember(shown) { megaDesignOf(shown) }) {
				MegaGlassPage {
					Surface(color = megaScreenColor(), contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxSize()) {
						BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
							val preview = @Composable { modifier: Modifier ->
								DesignPreviewPhone(shown, modifier)
							}
							val buttons = @Composable {
								Buttons(
									settingsPath = settingsPath,
									onLiquid = { onChoose { DesignChoice.liquid(it, DesignChoice.old(it, beforeLiquid)) } },
									onOld = { onChoose { DesignChoice.old(it, beforeLiquid) } },
								)
							}
							// Querformat und sehr niedrige Bildschirme: Vorschau links, Text und Knöpfe rechts
							if (maxHeight < 560.dp && maxWidth > maxHeight) Row(
								horizontalArrangement = Arrangement.spacedBy(24.dp),
								verticalAlignment = Alignment.CenterVertically,
								modifier = Modifier.fillMaxSize()
							) {
								preview(Modifier.fillMaxHeight())
								Column(
									verticalArrangement = Arrangement.spacedBy(12.dp),
									horizontalAlignment = Alignment.CenterHorizontally,
									modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
								) {
									Heading()
									Tabs(showLiquid) { showLiquid = it }
									buttons()
								}
							}
							else Column(
								verticalArrangement = Arrangement.spacedBy(12.dp),
								horizontalAlignment = Alignment.CenterHorizontally,
								modifier = Modifier.fillMaxSize()
							) {
								Heading()
								Tabs(showLiquid) { showLiquid = it }
								Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { preview(Modifier.fillMaxHeight()) }
								buttons()
							}
						}
					}
				}
			}
		}
	}
}

@Composable
private fun Heading() {
	Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Text(
			stringResource(R.string.core_ui_design_title),
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.Bold,
			textAlign = TextAlign.Center
		)
		Text(
			stringResource(R.string.core_ui_design_text),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.widthIn(max = 480.dp)
		)
	}
}

@Composable
private fun Tabs(showLiquid: Boolean, onChange: (Boolean) -> Unit) {
	MegaSegmentedRow(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
		MegaSegment(
			selected = showLiquid,
			onClick = { onChange(true) },
			shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
			label = { Text(stringResource(R.string.core_ui_design_liquid), maxLines = 1) }
		)
		MegaSegment(
			selected = !showLiquid,
			onClick = { onChange(false) },
			shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp),
			label = { Text(stringResource(R.string.core_ui_design_old), maxLines = 1) }
		)
	}
}

@Composable
private fun Buttons(settingsPath: String, onLiquid: () -> Unit, onOld: () -> Unit) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(4.dp),
		modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
	) {
		MegaButton(onClick = onLiquid, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.core_ui_design_try)) }
		MegaOutlinedButton(onClick = onOld, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.core_ui_design_keep)) }
		Text(
			stringResource(R.string.core_ui_design_later, settingsPath),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = 4.dp)
		)
	}
}
