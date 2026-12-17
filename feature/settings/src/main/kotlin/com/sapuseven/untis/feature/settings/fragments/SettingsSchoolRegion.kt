package com.sapuseven.untis.feature.settings.fragments

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.core.domain.grades.HalfYearWeighting
import com.sapuseven.untis.core.domain.region.HalfYearCalendar
import com.sapuseven.untis.core.domain.region.SchoolStateSetting
import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.ui.dialogs.DatePickerDialog
import com.sapuseven.untis.core.ui.utils.LocalizedDate
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.preference.ListPreference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.todayIn

/**
 * MEGA Untis: Bundesland der Schule (Feiertage, Halbjahre) und Tag des Halbjahreszeugnisses.
 */
@Composable
internal fun SchoolRegionPreferences(viewModel: SettingsViewModel) {
	val info by viewModel.halfYear.collectAsStateWithLifecycle()
	val data = viewModel.userSettingsDataSource
	val scope = rememberCoroutineScope()
	var picker by remember { mutableStateOf(false) }

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_school)) {
		val autoLabel = info?.detected?.let { stringResource(R.string.feature_settings_mega_school_state_auto, it.displayName) }
			?: stringResource(R.string.feature_settings_mega_school_state_auto_unknown)
		val entries = arrayOf(SchoolStateSetting.AUTO) + GermanState.entries.map { it.code } + SchoolStateSetting.NONE
		val labels = arrayOf(autoLabel) + GermanState.entries.map { it.displayName } +
			stringResource(R.string.feature_settings_mega_school_state_none)

		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_school_state)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_school_state),
			summary = { Text(stringResource(R.string.feature_settings_mega_school_state_desc)) },
			supportingContent = { value, _ -> Text(value.second) },
			entries = entries,
			entryLabels = labels,
			settingsDataSource = data,
			value = { it.schoolState.takeIf { code -> code in entries } ?: SchoolStateSetting.AUTO },
			onValueChange = { schoolState = it }
		)

		// MEGA Untis: Wie zählt das 1. Halbjahr in die Jahresnote? Standard je nach Bundesland.
		val weightLabel = @Composable { w: HalfYearWeighting ->
			stringResource(
				when (w) {
					HalfYearWeighting.EQUAL -> R.string.feature_settings_mega_half_year_weighting_equal
					HalfYearWeighting.SECOND_DOUBLE -> R.string.feature_settings_mega_half_year_weighting_double
					HalfYearWeighting.SECOND_ONLY -> R.string.feature_settings_mega_half_year_weighting_only
				}
			)
		}
		val weightAuto = info?.state?.let {
			stringResource(R.string.feature_settings_mega_half_year_weighting_auto, it.displayName, weightLabel(HalfYearWeighting.forState(it)))
		} ?: stringResource(R.string.feature_settings_mega_half_year_weighting_auto_unknown)
		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_half_year_weighting)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_half_year_weighting),
			summary = { Text(stringResource(R.string.feature_settings_mega_half_year_weighting_desc)) },
			supportingContent = { value, _ -> Text(value.second) },
			entries = arrayOf(HalfYearWeighting.AUTO) + HalfYearWeighting.entries.map { it.name },
			entryLabels = arrayOf(weightAuto) + HalfYearWeighting.entries.map { weightLabel(it) },
			settingsDataSource = data,
			value = { it.halfYearWeighting.takeIf { v -> HalfYearWeighting.entries.any { e -> e.name == v } } ?: HalfYearWeighting.AUTO },
			onValueChange = { halfYearWeighting = it }
		)

		val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
		val report = info?.report(HalfYearCalendar.schoolYearOf(today))
		val dateText = report?.date?.let { LocalizedDate.formatter("EEEddMMyyyy").format(it.toJavaLocalDate()) } ?: "–"
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_half_year_report)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_half_year_report),
			summary = {
				Text(
					stringResource(
						when {
							report == null -> R.string.feature_settings_mega_half_year_report_rule
							report.custom -> R.string.feature_settings_mega_half_year_report_custom
							report.official -> R.string.feature_settings_mega_half_year_report_official
							else -> R.string.feature_settings_mega_half_year_report_rule
						},
						dateText
					)
				)
			},
			onClick = { picker = true }
		)

		if (report?.custom == true) {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_half_year_report_reset)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_half_year_report_reset_desc)) },
				onClick = { scope.launch { data.updateSettings { halfYearReportOverride = 0L } } }
			)
		}

		if (picker) {
			DatePickerDialog(
				initialSelection = (report?.date ?: today).toJavaLocalDate(),
				onDismiss = { picker = false },
				onDateSelected = { date ->
					picker = false
					scope.launch { data.updateSettings { halfYearReportOverride = date.toKotlinLocalDate().toEpochDays().toLong() } }
				}
			)
		}
	}
}
