package com.sapuseven.untis.feature.settings.fragments

import androidx.compose.ui.Modifier
import com.sapuseven.untis.feature.settings.search.searchTarget
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.sapuseven.untis.core.ui.mega.DetailsLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.feature.settings.preference.ListPreference
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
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
	onOpenDetailsLayout: () -> Unit = {},
) {
	val elements by viewModel.elements.collectAsStateWithLifecycle()

	// MEGA Untis: Stunden-Details anordnen (Editor mit Live-Vorschau) – gut sichtbar ganz oben
	DetailsLayoutEntry(viewModel, onOpenDetailsLayout)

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

		HiddenSubjectsPreference(viewModel)
	}

	// MEGA Untis: Bundesland (Feiertage, Halbjahre) und Halbjahreszeugnis
	SchoolRegionPreferences(viewModel)

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_display_options)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_hide_cancelled)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_timetable_hide_cancelled),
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
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_long_subject_names),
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
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_timetable_range_index_reset),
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

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_size)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_fit_screen)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_fit_screen),
			summary = { Text(stringResource(R.string.feature_settings_mega_fit_screen_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableFitToScreen },
			onValueChange = { timetableFitToScreen = it }
		)

		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_zoom_level)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_zoom_level),
			supportingContent = { value, _ -> Text(value.second) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_zoom_level),
					contentDescription = null
				)
			},
			entries = ZOOM_STEPS.map { it.toString() }.toTypedArray(),
			entryLabels = ZOOM_STEPS.map {
				if (it == 1f) stringResource(R.string.feature_settings_mega_zoom_default)
				else "${(it * 100).toInt()} %"
			}.toTypedArray(),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { settings ->
				val current = settings.timetableZoomLevel.takeIf { it > 0f } ?: 1f
				ZOOM_STEPS.minBy { kotlin.math.abs(it - current) }.toString()
			},
			onValueChange = { timetableZoomLevel = it.toFloatOrNull() ?: 1f }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_zoom_gesture)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_zoom_gesture),
			summary = { Text(stringResource(R.string.feature_settings_mega_zoom_gesture_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_zoom_gesture),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableZoomEnabled },
			onValueChange = { timetableZoomEnabled = it }
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_highlight)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_highlight_current)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_highlight_current),
			summary = { Text(stringResource(R.string.feature_settings_mega_highlight_current_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableHighlightCurrent },
			onValueChange = { timetableHighlightCurrent = it }
		)

		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_highlight_style)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_highlight_style),
			supportingContent = { value, _ -> Text(value.second) },
			enabledCondition = { it.timetableHighlightCurrent },
			entries = arrayOf("0", "1", "2"),
			entryLabels = androidx.compose.ui.res.stringArrayResource(R.array.feature_settings_mega_highlight_style_entries),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableHighlightStyle.coerceIn(0, 2).toString() },
			onValueChange = { timetableHighlightStyle = it.toIntOrNull() ?: 0 }
		)

		val context = LocalContext.current
		val demoStarted = stringResource(R.string.feature_settings_mega_highlight_demo_started)
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_highlight_demo)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_highlight_demo),
			summary = { Text(stringResource(R.string.feature_settings_mega_highlight_demo_desc)) },
			onClick = {
				viewModel.startHighlightDemo()
				android.widget.Toast.makeText(context, demoStarted, android.widget.Toast.LENGTH_LONG).show()
			}
		)
	}
}

/** Auswahl für die Größe des Stundenplans (1 = genau Bildschirmhöhe) */
private val ZOOM_STEPS = listOf(0.75f, 0.9f, 1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f)

/**
 * MEGA Untis: auffälliger Eintrag „Stunden-Details anordnen“ – öffnet den Editor mit Live-Vorschau.
 */
@Composable
private fun DetailsLayoutEntry(viewModel: SettingsViewModel, onOpen: () -> Unit) {
	val settings by viewModel.userSettingsDataSource.getSettings()
		.collectAsStateWithLifecycle(initialValue = com.sapuseven.untis.core.datastore.model.UserSettings.getDefaultInstance())
	val layout = DetailsLayout.parse(settings.detailsLayout)
	val context = LocalContext.current

	androidx.compose.material3.Card(
		onClick = onOpen,
		shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
		colors = androidx.compose.material3.CardDefaults.cardColors(
			containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
			contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
		),
		modifier = Modifier
			.searchTarget(R.string.feature_settings_mega_details_layout)
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 8.dp)
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.padding(16.dp)
		) {
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier
					.size(48.dp)
					.background(androidx.compose.material3.MaterialTheme.colorScheme.primary, CircleShape)
			) {
				Icon(
					painterResource(R.drawable.settings_timetable),
					contentDescription = null,
					tint = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
				)
			}
			Spacer(Modifier.width(16.dp))
			Column(Modifier.weight(1f)) {
				Text(
					stringResource(R.string.feature_settings_mega_details_layout),
					style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold
				)
				Text(
					if (layout.isDefault()) stringResource(R.string.feature_settings_mega_details_layout_desc)
					else layout.visible.joinToString(" · ") { context.getString(it.label) },
					style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis
				)
			}
			Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
		}
	}
}
