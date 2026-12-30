package com.sapuseven.untis.feature.settings.preference

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.google.protobuf.MessageLite
import com.sapuseven.compose.protostore.data.SettingsDataSource
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.feature.settings.R
import kotlinx.coroutines.launch

/**
 * MEGA Untis: Auswahlliste für Einstellungen (ersetzt `ListPreference` der Bibliothek).
 *
 * Gleiche Parameter wie das Original, aber das Pop-up ist ein [MegaAlertDialog] – mit
 * „Glas-Optik überall“ also eine Glasscheibe mit unscharfem Hintergrund, und deutsch beschriftet.
 * Ein Tipp auf einen Eintrag speichert sofort und schließt das Fenster.
 */
@Composable
fun <Model : MessageLite, ModelBuilder : MessageLite.Builder> ListPreference(
	title: @Composable () -> Unit,
	settingsDataSource: SettingsDataSource<Model, ModelBuilder>,
	value: (Model) -> String,
	entries: Array<String>,
	entryLabels: Array<String>,
	onValueChange: ModelBuilder.(String) -> Unit,
	modifier: Modifier = Modifier,
	summary: (@Composable () -> Unit)? = null,
	supportingContent: (@Composable (Pair<String, String>, Boolean) -> Unit)? = null,
	leadingContent: (@Composable () -> Unit)? = null,
	enabledCondition: (Model) -> Boolean = { true },
	highlight: Boolean = false,
) {
	val scope = rememberCoroutineScope()
	var dialogValue by remember { mutableStateOf<String?>(null) }
	val labels = remember(entries, entryLabels) { entries.zip(entryLabels).toMap() }

	Preference(
		title = title,
		summary = summary,
		supportingContent = { current: String, enabled: Boolean ->
			supportingContent?.invoke(current to (labels[current] ?: current), enabled)
		},
		leadingContent = leadingContent,
		settingsDataSource = settingsDataSource,
		value = value,
		enabledCondition = enabledCondition,
		highlight = highlight,
		onClick = { current -> dialogValue = current },
		modifier = modifier,
	)

	dialogValue?.let { selected ->
		MegaAlertDialog(
			onDismissRequest = { dialogValue = null },
			title = title,
			text = {
				LazyColumn(Modifier.heightIn(max = 420.dp)) {
					itemsIndexed(entries) { index, entry ->
						val isSelected = entry == selected
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier
								.fillMaxWidth()
								.clip(RoundedCornerShape(16.dp))
								.selectable(selected = isSelected, role = Role.RadioButton) {
									dialogValue = null
									scope.launch { settingsDataSource.updateSettings { onValueChange(entry) } }
								}
								.padding(vertical = 10.dp, horizontal = 4.dp)
						) {
							RadioButton(selected = isSelected, onClick = null)
							Text(
								entryLabels.getOrElse(index) { entry },
								style = MaterialTheme.typography.bodyLarge,
								modifier = Modifier.padding(start = 16.dp)
							)
						}
					}
				}
			},
			confirmButton = {
				MegaTextButton(onClick = { dialogValue = null }) {
					Text(stringResource(R.string.feature_settings_mega_dialog_cancel))
				}
			}
		)
	}
}
