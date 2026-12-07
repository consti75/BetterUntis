package com.sapuseven.untis.feature.settings.fragments

import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.compose.protostore.ui.preferences.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.RangeInputPreference
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.preference.ElementPickerPreference

/**
 * Stundenplan-Einstellungen (MEGA Untis): was angezeigt wird – Aussehen und Farben stehen unter „Design“.
 */
@Composable
fun SettingsCategoryTimetable(
	viewModel: SettingsViewModel,
	@StringRes highlightTitle: Int? = null,
) {
	val elements by viewModel.elements.collectAsStateWithLifecycle()

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_my_timetable)) {
		ElementPickerPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_personal_timetable)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_account_personal),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetablePersonalTimetable },
			onValueChange = { timetablePersonalTimetable = it },
			elements = elements,
			highlight = highlightTitle == R.string.feature_settings_preference_timetable_personal_timetable,
		)
	}

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_display_options)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_hide_cancelled)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_hide_cancelled_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_hide_cancelled),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableHideCancelled },
			onValueChange = { timetableHideCancelled = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_long_subject_names)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_long_subject_names_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_long_names),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableLongSubjectNames },
			onValueChange = { timetableLongSubjectNames = it }
		)

		RangeInputPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_range)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableRange },
			onValueChange = { timetableRange = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_range_index_reset)) },
			summary = { Text(stringResource(R.string.feature_settings_preference_timetable_range_index_reset_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range_reset),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableRangeIndexReset },
			onValueChange = { timetableRangeIndexReset = it }
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_highlight)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_highlight_current)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_highlight_current_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableHighlightCurrent },
			onValueChange = { timetableHighlightCurrent = it }
		)

		val context = LocalContext.current
		val demoStarted = stringResource(R.string.feature_settings_mega_highlight_demo_started)
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_highlight_demo)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_highlight_demo_desc)) },
			onClick = {
				viewModel.startHighlightDemo()
				android.widget.Toast.makeText(context, demoStarted, android.widget.Toast.LENGTH_LONG).show()
			}
		)
	}
}
