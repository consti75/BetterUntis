package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.feature.settings.search.searchTarget
import android.Manifest
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.domain.homework.ReminderTime
import com.sapuseven.untis.core.ui.dialogs.TimePickerDialog
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Texte einer Erinnerungs-Gruppe */
private class ReminderTexts(
	val category: Int,
	val enable: Int,
	val enableDesc: Int,
	val add: Int,
	val test: Int,
	val testDesc: Int,
	val sameDay: Int,
	val sameDayOption: Int,
)

private val HomeworkTexts = ReminderTexts(
	category = R.string.feature_settings_mega_homework_category,
	enable = R.string.feature_settings_mega_homework_enable,
	enableDesc = R.string.feature_settings_mega_homework_enable_desc,
	add = R.string.feature_settings_mega_homework_add,
	test = R.string.feature_settings_mega_homework_test,
	testDesc = R.string.feature_settings_mega_homework_test_desc,
	sameDay = R.string.feature_settings_mega_homework_same_day,
	sameDayOption = R.string.feature_settings_mega_homework_option_same_day,
)

private val ExamTexts = ReminderTexts(
	category = R.string.feature_settings_mega_exam_category,
	enable = R.string.feature_settings_mega_exam_enable,
	enableDesc = R.string.feature_settings_mega_exam_enable_desc,
	add = R.string.feature_settings_mega_exam_add,
	test = R.string.feature_settings_mega_exam_test,
	testDesc = R.string.feature_settings_mega_exam_test_desc,
	sameDay = R.string.feature_settings_mega_exam_same_day,
	sameDayOption = R.string.feature_settings_mega_exam_option_same_day,
)

/** Einstellungen für die Erinnerungen an Hausaufgaben und Prüfungen (MEGA Untis) */
@Composable
fun SettingsHomeworkReminders(viewModel: SettingsViewModel) {
	ReminderGroup(viewModel, exams = false, texts = HomeworkTexts)
	ReminderGroup(viewModel, exams = true, texts = ExamTexts)
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun ReminderGroup(viewModel: SettingsViewModel, exams: Boolean, texts: ReminderTexts) {
	val scope = rememberCoroutineScope()
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val enabled = settings?.let { if (exams) it.examReminderEnable else it.homeworkReminderEnable } ?: true
	val times = viewModel.reminderTimes(exams, settings)

	val permissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
			scope.launch { viewModel.setReminder(exams, granted) }
		}
	else null

	var addDialog by remember { mutableStateOf(false) }

	PreferenceGroup(stringResource(texts.category)) {
		SwitchPreference(
			title = { Text(stringResource(texts.enable)) },
			modifier = Modifier.searchTarget(texts.enable),
			summary = { Text(stringResource(texts.enableDesc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { if (exams) it.examReminderEnable else it.homeworkReminderEnable },
			onValueChange = { enable ->
				if (enable && permissionState?.status?.isGranted == false) permissionState.launchPermissionRequest()
				else scope.launch { viewModel.setReminder(exams, enable) }
			}
		)

		times.forEach { time ->
			Preference(
				title = { Text(reminderLabel(time, texts.sameDay)) },
				leadingContent = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
				trailingContent = {
					IconButton(
						onClick = { scope.launch { viewModel.removeReminder(exams, times, time) } },
						enabled = enabled
					) {
						Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.feature_settings_mega_homework_remove))
					}
				},
				enabledCondition = { enabled },
				onClick = {}
			)
		}

		if (times.isEmpty()) {
			Text(
				stringResource(R.string.feature_settings_mega_homework_none),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
			)
		}

		Preference(
			title = { Text(stringResource(texts.add)) },
			modifier = Modifier.searchTarget(texts.add),
			leadingContent = { Icon(Icons.Outlined.Add, contentDescription = null) },
			enabledCondition = { enabled },
			onClick = { addDialog = true }
		)

		Preference(
			title = { Text(stringResource(texts.test)) },
			modifier = Modifier.searchTarget(texts.test),
			summary = { Text(stringResource(texts.testDesc)) },
			onClick = {
				if (permissionState?.status?.isGranted == false) permissionState.launchPermissionRequest()
				else viewModel.sendTestReminder(exams)
			}
		)
	}

	if (addDialog) {
		AddReminderDialog(
			title = texts.add,
			sameDayOption = texts.sameDayOption,
			onDismiss = { addDialog = false },
			onAdd = { time ->
				addDialog = false
				scope.launch { viewModel.addReminder(exams, times, time) }
			}
		)
	}
}

@Composable
private fun reminderLabel(time: ReminderTime, sameDay: Int): String {
	val clock = "%02d:%02d".format(time.minuteOfDay / 60, time.minuteOfDay % 60)
	return when (time.daysBefore) {
		0 -> stringResource(sameDay, clock)
		else -> pluralStringResource(R.plurals.feature_settings_mega_homework_days_before, time.daysBefore, time.daysBefore, clock)
	}
}

@Composable
private fun AddReminderDialog(title: Int, sameDayOption: Int, onDismiss: () -> Unit, onAdd: (ReminderTime) -> Unit) {
	val options = listOf(0, 1, 2, 3, 7)
	var days by remember { mutableIntStateOf(1) }
	var minute by remember { mutableIntStateOf(18 * 60) }
	var timePicker by remember { mutableStateOf(false) }

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(title)) },
		text = {
			Column {
				Text(stringResource(R.string.feature_settings_mega_homework_when), style = MaterialTheme.typography.labelLarge)
				options.forEach { option ->
					Row(
						verticalAlignment = Alignment.CenterVertically,
						modifier = Modifier
							.fillMaxWidth()
							.selectable(selected = days == option, onClick = { days = option })
					) {
						RadioButton(selected = days == option, onClick = { days = option })
						Text(
							if (option == 0) stringResource(sameDayOption)
							else pluralStringResource(R.plurals.feature_settings_mega_homework_option_days, option, option)
						)
					}
				}
				Text(
					stringResource(R.string.feature_settings_mega_homework_time),
					style = MaterialTheme.typography.labelLarge,
					modifier = Modifier.padding(top = 12.dp)
				)
				MegaOutlinedButton(onClick = { timePicker = true }, modifier = Modifier.padding(top = 4.dp)) {
					Text("%02d:%02d".format(minute / 60, minute % 60), style = MaterialTheme.typography.titleMedium)
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = { onAdd(ReminderTime(days, minute)) }) {
				Text(stringResource(R.string.feature_settings_mega_homework_add_confirm))
			}
		},
		dismissButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_settings_mega_homework_cancel)) }
		}
	)

	if (timePicker) {
		TimePickerDialog(
			initialSelection = LocalTime.of(minute / 60, minute % 60),
			onDismiss = { timePicker = false },
			onTimeSelected = {
				minute = it.hour * 60 + it.minute
				timePicker = false
			}
		)
	}
}
