package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch

/**
 * MEGA Untis: Fächer ausblenden (z. B. nicht gewählte Kurse). Ausgeblendete Fächer erscheinen nicht im
 * Stundenplan, im Widget, bei „Jetzt/Nächste“ und auf der Uhr; es gibt keine Benachrichtigungen dafür.
 */
@Composable
fun HiddenSubjectsPreference(viewModel: SettingsViewModel) {
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = UserSettings.getDefaultInstance())
	val hidden = settings.hiddenSubjectsList.toSet()
	var showDialog by remember { mutableStateOf(false) }

	Preference(
		title = { Text(stringResource(R.string.feature_settings_mega_hidden_subjects)) },
		modifier = Modifier.searchTarget(R.string.feature_settings_mega_hidden_subjects),
		summary = {
			Text(
				if (hidden.isEmpty()) stringResource(R.string.feature_settings_mega_hidden_subjects_none)
				else pluralStringResource(R.plurals.feature_settings_mega_hidden_subjects_count, hidden.size, hidden.size, hidden.sorted().joinToString(", "))
			)
		},
		leadingContent = { Icon(painterResource(R.drawable.settings_hide_cancelled), null) },
		onClick = {
			viewModel.loadMySubjects()
			showDialog = true
		}
	)

	if (showDialog) HiddenSubjectsDialog(viewModel, hidden) { showDialog = false }
}

@Composable
private fun HiddenSubjectsDialog(viewModel: SettingsViewModel, initial: Set<String>, onDismiss: () -> Unit) {
	val scope = rememberCoroutineScope()
	val mySubjects by viewModel.mySubjects.collectAsState()
	var selection by remember { mutableStateOf(initial) }

	// Eigene Fächer + bereits ausgeblendete, die gerade nicht im Plan stehen (sonst könnte man sie nicht mehr einblenden)
	val subjects = remember(mySubjects, initial) {
		val own = mySubjects.orEmpty().map { it.shortName to it.longName.ifBlank { it.shortName } }
		(own + initial.filter { short -> own.none { it.first == short } }.map { it to it })
			.distinctBy { it.first }
			.sortedBy { it.second.lowercase() }
	}

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_settings_mega_hidden_subjects)) },
		text = {
			Column {
				Text(
					stringResource(R.string.feature_settings_mega_hidden_subjects_desc),
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(bottom = 8.dp)
				)
				if (mySubjects == null) {
					Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
				} else if (subjects.isEmpty()) {
					Text(stringResource(R.string.feature_settings_mega_hidden_subjects_empty))
				} else {
					Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						MegaTextButton(onClick = { selection = subjects.map { it.first }.toSet() }) {
							Text(stringResource(R.string.feature_settings_mega_select_all))
						}
						MegaTextButton(onClick = { selection = emptySet() }) {
							Text(stringResource(R.string.feature_settings_mega_select_none))
						}
					}
					LazyColumn(Modifier.heightIn(max = 380.dp)) {
						items(subjects, key = { it.first }) { (short, long) ->
							val checked = short in selection
							Row(
								verticalAlignment = Alignment.CenterVertically,
								modifier = Modifier
									.fillMaxWidth()
									.toggleable(checked, role = Role.Checkbox) {
										selection = if (it) selection + short else selection - short
									}
									.padding(vertical = 4.dp)
							) {
								Checkbox(checked = checked, onCheckedChange = null)
								Column(Modifier.padding(start = 12.dp)) {
									Text(long, style = MaterialTheme.typography.bodyLarge)
									if (long != short) Text(short, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
								}
							}
						}
					}
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = {
				scope.launch { viewModel.setHiddenSubjects(selection) }
				onDismiss()
			}) { Text(stringResource(android.R.string.ok)) }
		},
		dismissButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
		}
	)
}
