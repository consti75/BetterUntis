package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.Manifest
import android.os.Build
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
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch

/**
 * MEGA Untis: Einstellungen zu „Wie spät kommt die Lehrkraft?“.
 *
 * Zu Beginn einer Stunde kommt eine leise Benachrichtigung mit dem Knopf „Jetzt da“ –
 * entweder bei jeder Stunde oder nur bei den ausgewählten Lehrkräften.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsTeacherLateness(viewModel: SettingsViewModel) {
	val scope = rememberCoroutineScope()
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = UserSettings.getDefaultInstance())
	val data by viewModel.latenessData.collectAsState()
	val enabled = settings.teacherLatenessEnabled
	val askAll = settings.teacherLatenessAskAll
	val selected = data?.askTeachers.orEmpty()
	var showDialog by remember { mutableStateOf(false) }

	// Android 13+: erst nach der Erlaubnis für Benachrichtigungen einschalten
	var pendingTeachers by remember { mutableStateOf<Set<Long>?>(null) }
	val permissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
			val teachers = pendingTeachers
			pendingTeachers = null
			if (granted) scope.launch {
				if (teachers != null) viewModel.setLatenessTeachers(teachers)
				else viewModel.setLatenessAskAll(true)
			}
		}
	else null

	PreferenceGroup(stringResource(R.string.feature_settings_mega_lateness_category)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_lateness_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_lateness_enable),
			summary = { Text(stringResource(R.string.feature_settings_mega_lateness_enable_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.settings_teacher_lateness), contentDescription = null) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.teacherLatenessEnabled },
			onValueChange = { enable -> scope.launch { viewModel.setLatenessEnabled(enable) } }
		)

		if (enabled) SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_lateness_ask_all)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_lateness_ask_all),
			summary = { Text(stringResource(R.string.feature_settings_mega_lateness_ask_all_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.settings_teacher_lateness), contentDescription = null) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.teacherLatenessAskAll },
			onValueChange = { enable ->
				if (enable && permissionState?.status?.isGranted == false) {
					pendingTeachers = null
					permissionState.launchPermissionRequest()
				} else scope.launch { viewModel.setLatenessAskAll(enable) }
			}
		)

		if (enabled) Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_lateness_teachers)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_lateness_teachers),
			summary = {
				Text(
					when {
						askAll -> stringResource(R.string.feature_settings_mega_lateness_teachers_all)
						selected.isEmpty() -> stringResource(R.string.feature_settings_mega_lateness_teachers_none)
						else -> pluralStringResource(R.plurals.feature_settings_mega_lateness_teachers_count, selected.size, selected.size)
					}
				)
			},
			leadingContent = { Icon(painterResource(com.sapuseven.untis.core.ui.R.drawable.core_ui_teachers), contentDescription = null) },
			enabledCondition = { !askAll },
			onClick = {
				viewModel.loadMyTeachers()
				showDialog = true
			}
		)

		if (enabled) Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_lateness_how)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_lateness_how_desc)) },
			onClick = {}
		)
	}

	if (showDialog) TeacherSelectionDialog(
		viewModel = viewModel,
		initial = selected,
		onSave = { teachers ->
			if (teachers.isNotEmpty() && permissionState?.status?.isGranted == false) {
				pendingTeachers = teachers
				permissionState.launchPermissionRequest()
			} else scope.launch { viewModel.setLatenessTeachers(teachers) }
		},
		onDismiss = { showDialog = false }
	)
}

@Composable
private fun TeacherSelectionDialog(
	viewModel: SettingsViewModel,
	initial: Set<Long>,
	onSave: (Set<Long>) -> Unit,
	onDismiss: () -> Unit,
) {
	val myTeachers by viewModel.myTeachers.collectAsState()
	val data by viewModel.latenessData.collectAsState()
	var selection by remember { mutableStateOf(initial) }
	val unknown = stringResource(R.string.feature_settings_mega_lateness_teacher_unknown)

	// Eigene Lehrkräfte + schon erfasste + bereits ausgewählte (sonst könnte man sie nicht mehr abwählen)
	val teachers = remember(myTeachers, data, initial) {
		val own = myTeachers.orEmpty().map { it.id to it.longName.ifBlank { it.shortName } }
		val recorded = data?.entries.orEmpty().sortedByDescending { it.lessonStart }.map { it.teacherId to it.teacherName }
		val known = (own + recorded).distinctBy { it.first }
		(known + initial.filter { id -> known.none { it.first == id } }.map { it to unknown })
			.sortedBy { it.second.lowercase() }
	}

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_settings_mega_lateness_teachers)) },
		text = {
			Column {
				Text(
					stringResource(R.string.feature_settings_mega_lateness_teachers_desc),
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(bottom = 8.dp)
				)
				if (myTeachers == null) {
					Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
				} else if (teachers.isEmpty()) {
					Text(stringResource(R.string.feature_settings_mega_lateness_teachers_empty))
				} else {
					Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						MegaTextButton(onClick = { selection = teachers.map { it.first }.toSet() }) {
							Text(stringResource(R.string.feature_settings_mega_select_all))
						}
						MegaTextButton(onClick = { selection = emptySet() }) {
							Text(stringResource(R.string.feature_settings_mega_select_none))
						}
					}
					LazyColumn(Modifier.heightIn(max = 380.dp)) {
						items(teachers, key = { it.first }) { (id, name) ->
							val checked = id in selection
							Row(
								verticalAlignment = Alignment.CenterVertically,
								modifier = Modifier
									.fillMaxWidth()
									.toggleable(checked, role = Role.Checkbox) {
										selection = if (it) selection + id else selection - id
									}
									.padding(vertical = 4.dp)
							) {
								Checkbox(checked = checked, onCheckedChange = null)
								Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
							}
						}
					}
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = {
				onSave(selection)
				onDismiss()
			}) { Text(stringResource(android.R.string.ok)) }
		},
		dismissButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
		}
	)
}
