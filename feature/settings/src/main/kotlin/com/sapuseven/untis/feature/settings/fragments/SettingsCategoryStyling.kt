package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.feature.settings.search.searchTarget
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sapuseven.compose.protostore.ui.preferences.ColorPreference
import com.sapuseven.compose.protostore.ui.preferences.ConfirmDialogPreference
import com.sapuseven.untis.feature.settings.preference.ListPreference
import com.sapuseven.untis.core.ui.mega.NumericInputPreference
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.datastore.model.DarkTheme
import com.sapuseven.untis.core.datastore.model.PeriodTransition
import com.sapuseven.untis.core.datastore.model.RegularColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.util.withDefault

/**
 * Design-Einstellungen (MEGA Untis) – Übersicht.
 *
 * Oben Live-Vorschau und Farbpakete, darunter Links zu den Unterseiten (Glas-Optik, Stundenfarben,
 * Hintergrund & Ferien, Größe & Schrift) und direkt die App-Einstellungen (Designfarbe, dunkles
 * Design, App-Symbol, Anzeige). Früher stand alles auf einer sehr langen Seite.
 */
@Composable
fun SettingsCategoryStyling(
	viewModel: SettingsViewModel,
	onOpenSubjectColors: () -> Unit = {},
	onOpenPage: (StylingPage) -> Unit = {},
) {
	val defaultThemeColor = MaterialTheme.colorScheme.primary

	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)

	TimetablePreview(settings)

	ColorPresetRow(settings, Modifier.searchTarget(R.string.feature_settings_mega_presets)) { viewModel.applyColorPreset(it) }

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_more_design)) {
		StylingPage.entries.forEach { page ->
			Preference(
				title = { Text(stringResource(page.title)) },
				summary = { Text(page.summary(settings)) },
				leadingContent = { Icon(painterResource(page.icon), contentDescription = null) },
				trailingContent = { _ -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
				onClick = { onOpenPage(page) }
			)
		}
	}

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_styling_themes)) {
		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_preferences_theme_color)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preferences_theme_color),
			summary = { Text(stringResource(R.string.feature_settings_mega_theme_color_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_format_paint),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.themeColor.withDefault(it.hasThemeColor(), defaultThemeColor.toArgb()) },
			onValueChange = {
				themeColor = it ?: run { clearThemeColor(); return@ColorPreference }
			},
			defaultColor = defaultThemeColor,
			defaultColorLabel = stringResource(id = R.string.feature_settings_preferences_theme_color_system)
		)

		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_dark_theme)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_dark_theme),
			supportingContent = { value, _ -> Text(value.second) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_brightness_medium),
					contentDescription = null
				)
			},
			entries = stringArrayResource(id = R.array.feature_settings_preference_dark_theme_values),
			entryLabels = stringArrayResource(id = R.array.feature_settings_preference_dark_theme),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.darkTheme.number.toString() },
			onValueChange = { darkTheme = DarkTheme.forNumber(it.toInt()) }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_dark_theme_oled)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_dark_theme_oled),
			summary = { Text(stringResource(R.string.feature_settings_preference_dark_theme_oled_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_format_oled),
					contentDescription = null
				)
			},
			enabledCondition = { it.darkTheme != DarkTheme.LIGHT },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.darkThemeOled },
			onValueChange = { darkThemeOled = it }
		)
	}

	PreferenceGroup(stringResource(com.sapuseven.untis.core.ui.R.string.core_ui_app_icon_title)) {
		val context = androidx.compose.ui.platform.LocalContext.current
		var showAppIconDialog by remember { mutableStateOf(false) }
		val currentIcon = remember(showAppIconDialog) { com.sapuseven.untis.core.ui.appicon.AppIcon.current(context) }
		Preference(
			title = { Text(stringResource(com.sapuseven.untis.core.ui.R.string.core_ui_app_icon_title)) },
			summary = { Text(stringResource(com.sapuseven.untis.core.ui.R.string.core_ui_app_icon_desc)) },
			leadingContent = { AppIconPreview(currentIcon, size = 36) },
			onClick = { showAppIconDialog = true }
		)
		if (showAppIconDialog) AppIconDialog(onDismiss = { showAppIconDialog = false })
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_display)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_bar_labels)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_bar_labels),
			summary = { Text(stringResource(R.string.feature_settings_mega_bar_labels_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.megaBarLabels },
			onValueChange = { megaBarLabels = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_holiday_countdown)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_holiday_countdown),
			summary = { Text(stringResource(R.string.feature_settings_mega_holiday_countdown_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.megaHolidayCountdown },
			onValueChange = { megaHolidayCountdown = it }
		)
	}
}

/** Unterseiten der Design-Einstellungen */
enum class StylingPage(@StringRes val title: Int, @DrawableRes val icon: Int) {
	GLASS(R.string.feature_settings_mega_category_glass, R.drawable.settings_glass),
	COLORS(R.string.feature_settings_mega_page_colors, R.drawable.settings_palette),
	BACKGROUND(R.string.feature_settings_mega_page_background, R.drawable.settings_image),
	LAYOUT(R.string.feature_settings_mega_page_layout, R.drawable.settings_timetable_font_size);

	@Composable
	fun summary(settings: UserSettings?): String = when (this) {
		GLASS -> if (com.sapuseven.untis.core.ui.mega.liquidEverywhereOn(settings)) stringResource(
			R.string.feature_settings_mega_page_glass_on, stringResource(R.string.feature_settings_mega_liquid_group)
		) else if (settings?.megaGlassEverywhere == true) stringResource(
			R.string.feature_settings_mega_page_glass_on,
			stringArrayResource(R.array.feature_settings_mega_glass_colors_entries)
				.getOrElse(settings.megaGlassColorModeValue.coerceIn(0, 4)) { "" }
		) else stringResource(R.string.feature_settings_mega_page_glass_off)
		COLORS -> stringResource(R.string.feature_settings_mega_page_colors_desc)
		BACKGROUND -> stringResource(R.string.feature_settings_mega_page_background_desc)
		LAYOUT -> stringResource(R.string.feature_settings_mega_page_layout_desc)
	}
}

/** Unterseite „Stundenfarben“: normale Stunden, Vorschau-Stunden, Farben für Änderungen */
@Composable
fun SettingsStylingColors(
	viewModel: SettingsViewModel,
	onOpenSubjectColors: () -> Unit = {},
) {
	val standardLabel = stringResource(R.string.feature_settings_mega_standard)
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)

	TimetablePreview(settings)

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_regular)) {
		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_regular_mode)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_regular_mode),
			supportingContent = { value, _ -> Text(value.second) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_format_paint),
					contentDescription = null
				)
			},
			entries = arrayOf("0", "1", "2"),
			entryLabels = stringArrayResource(R.array.feature_settings_mega_regular_mode_entries),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableRegularColorModeValue.toString() },
			onValueChange = {
				timetableRegularColorMode = RegularColorMode.forNumber(it.toInt()) ?: RegularColorMode.COLOR_MODE_SUBJECT
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_subject_colors)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_subject_colors),
			summary = { Text(stringResource(R.string.feature_settings_mega_subject_colors_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.subjectColorsCount + it.subjectImagesCount },
			onClick = { onOpenSubjectColors() },
		)

		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_subject_palette)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_subject_palette),
			supportingContent = { value, _ -> Text(value.second) },
			enabledCondition = { it.timetableRegularColorMode == RegularColorMode.COLOR_MODE_SUBJECT },
			entries = SubjectPalettes.ALL.map { it.id.toString() }.toTypedArray(),
			entryLabels = stringArrayResource(R.array.feature_settings_mega_subject_palette_entries),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { SubjectPalettes.byId(it.subjectPalette).id.toString() },
			onValueChange = { subjectPalette = it.toIntOrNull() ?: 0 }
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_regular_custom)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_regular_custom),
			enabledCondition = { it.timetableRegularColorMode == RegularColorMode.COLOR_MODE_CUSTOM },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundRegular.withDefault(it.hasBackgroundRegular(), TimetableColorDefaults.REGULAR) },
			showAlphaSlider = true,
			onValueChange = { backgroundRegular = it ?: run { clearBackgroundRegular(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.REGULAR),
			defaultColorLabel = standardLabel
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_homework_icon_color)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_homework_icon_color),
			summary = { Text(stringResource(R.string.feature_settings_mega_homework_icon_color_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.homeworkIconColor.withDefault(it.hasHomeworkIconColor(), TimetableColorDefaults.HOMEWORK) },
			onValueChange = { homeworkIconColor = it ?: run { clearHomeworkIconColor(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.HOMEWORK),
			defaultColorLabel = standardLabel
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_projected)) {
		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_projected)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_projected),
			summary = {
				Text(
					stringResource(
						if (settings?.hasBackgroundProjected() == true) R.string.feature_settings_mega_background_projected_custom
						else R.string.feature_settings_mega_background_projected_desc
					)
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundProjected.withDefault(it.hasBackgroundProjected(), TimetableColorDefaults.PROJECTED) },
			showAlphaSlider = true,
			onValueChange = { backgroundProjected = it ?: run { clearBackgroundProjected(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.PROJECTED),
			defaultColorLabel = stringResource(R.string.feature_settings_mega_background_projected_default)
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_status)) {
		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_irregular)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_irregular),
			summary = { Text(stringResource(R.string.feature_settings_mega_background_irregular_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundIrregular.withDefault(it.hasBackgroundIrregular(), TimetableColorDefaults.IRREGULAR) },
			showAlphaSlider = true,
			onValueChange = { backgroundIrregular = it ?: run { clearBackgroundIrregular(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.IRREGULAR),
			defaultColorLabel = standardLabel
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_teacher_absent)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_teacher_absent),
			summary = { Text(stringResource(R.string.feature_settings_mega_background_teacher_absent_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundTeacherAbsent.withDefault(it.hasBackgroundTeacherAbsent(), TimetableColorDefaults.TEACHER_ABSENT) },
			showAlphaSlider = true,
			onValueChange = { backgroundTeacherAbsent = it ?: run { clearBackgroundTeacherAbsent(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.TEACHER_ABSENT),
			defaultColorLabel = standardLabel
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_exam)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_exam),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundExam.withDefault(it.hasBackgroundExam(), TimetableColorDefaults.EXAM) },
			showAlphaSlider = true,
			onValueChange = { backgroundExam = it ?: run { clearBackgroundExam(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.EXAM),
			defaultColorLabel = standardLabel
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_cancelled)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_cancelled),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundCancelled.withDefault(it.hasBackgroundCancelled(), TimetableColorDefaults.CANCELLED) },
			showAlphaSlider = true,
			onValueChange = { backgroundCancelled = it ?: run { clearBackgroundCancelled(); return@ColorPreference } },
			defaultColor = Color(TimetableColorDefaults.CANCELLED),
			defaultColorLabel = standardLabel
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_strike_cancelled)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_strike_cancelled),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableStrikeCancelled },
			onValueChange = { timetableStrikeCancelled = it }
		)

		ConfirmDialogPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_colors_reset)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_timetable_colors_reset),
			summary = { Text(stringResource(R.string.feature_settings_mega_colors_reset_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_reset),
					contentDescription = null
				)
			},
			dialogTitle = { Text(stringResource(R.string.feature_settings_preference_dialog_colors_reset_title)) },
			dialogText = { Text(stringResource(R.string.feature_settings_mega_colors_reset_dialog)) },
			onConfirm = {
				viewModel.resetColors()
			}
		)
	}
}

/** Unterseite „Hintergrund & Ferien“ */
@Composable
fun SettingsStylingBackground(viewModel: SettingsViewModel) {
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_holidays)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_holiday_illustrations)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_holiday_illustrations),
			summary = {
				Text(
					stringResource(
						if (settings?.holidayIllustrations != false) R.string.feature_settings_mega_holiday_illustrations_on
						else R.string.feature_settings_mega_holiday_illustrations_off
					)
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.holidayIllustrations },
			onValueChange = { holidayIllustrations = it }
		)

		// MEGA Untis: Festtags-Optik (Schnee an Weihnachten, Feuerwerk an Silvester) mit Vorschau
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_seasonal)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_seasonal),
			summary = { Text(stringResource(R.string.feature_settings_mega_seasonal_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.megaSeasonal },
			onValueChange = { megaSeasonal = it }
		)

		val preview = com.sapuseven.untis.core.ui.mega.MegaSeasons.preview
		if (preview != null) {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_seasonal_preview_stop)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_seasonal_preview_stop),
				summary = {
					Text(
						stringResource(
							if (preview == com.sapuseven.untis.core.ui.mega.MegaSeason.CHRISTMAS) R.string.feature_settings_mega_seasonal_preview_christmas
							else R.string.feature_settings_mega_seasonal_preview_new_year
						)
					)
				},
				onClick = { com.sapuseven.untis.core.ui.mega.MegaSeasons.preview = null }
			)
		} else {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_seasonal_preview_christmas)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_seasonal_preview_christmas),
				summary = { Text(stringResource(R.string.feature_settings_mega_seasonal_preview_desc)) },
				onClick = { com.sapuseven.untis.core.ui.mega.MegaSeasons.preview = com.sapuseven.untis.core.ui.mega.MegaSeason.CHRISTMAS }
			)
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_seasonal_preview_new_year)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_seasonal_preview_new_year),
				summary = { Text(stringResource(R.string.feature_settings_mega_seasonal_preview_desc)) },
				onClick = { com.sapuseven.untis.core.ui.mega.MegaSeasons.preview = com.sapuseven.untis.core.ui.mega.MegaSeason.NEW_YEAR }
			)
		}
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_background)) {
		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_background_future)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_background_future),
			showAlphaSlider = true,
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundFuture.withDefault(it.hasBackgroundFuture(), it.defaultInstanceForType.backgroundFuture) },
			onValueChange = { backgroundFuture = it ?: run { clearBackgroundFuture(); return@ColorPreference } },
			defaultColorLabel = stringResource(R.string.feature_settings_preferences_default_color)
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_background_past)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_background_past),
			showAlphaSlider = true,
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundPast.withDefault(it.hasBackgroundPast(), it.defaultInstanceForType.backgroundPast) },
			onValueChange = { backgroundPast = it ?: run { clearBackgroundPast(); return@ColorPreference } },
			defaultColorLabel = stringResource(R.string.feature_settings_preferences_default_color)
		)

		// MEGA Untis: Sondertage einfärben (Idee nach UntisPlus 97be3a9d)
		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_holiday)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_holiday),
			summary = { Text(stringResource(R.string.feature_settings_mega_background_holiday_desc)) },
			showAlphaSlider = true,
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundHoliday.withDefault(it.hasBackgroundHoliday(), it.defaultInstanceForType.backgroundHoliday) },
			onValueChange = { backgroundHoliday = it ?: run { clearBackgroundHoliday(); return@ColorPreference } },
			defaultColorLabel = stringResource(R.string.feature_settings_preferences_default_color)
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_background_absence)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_background_absence),
			summary = { Text(stringResource(R.string.feature_settings_mega_background_absence_desc)) },
			showAlphaSlider = true,
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.backgroundAbsence.withDefault(it.hasBackgroundAbsence(), it.defaultInstanceForType.backgroundAbsence) },
			onValueChange = { backgroundAbsence = it ?: run { clearBackgroundAbsence(); return@ColorPreference } },
			defaultColorLabel = stringResource(R.string.feature_settings_preferences_default_color)
		)

		ColorPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_marker)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_marker),
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.marker.withDefault(it.hasMarker(), it.defaultInstanceForType.marker) },
			onValueChange = { marker = it ?: run { clearMarker(); return@ColorPreference } },
			defaultColorLabel = stringResource(R.string.feature_settings_preferences_default_color)
		)
	}
}

/** Unterseite „Größe & Schrift“ der Stunden */
@Composable
fun SettingsStylingLayout(viewModel: SettingsViewModel) {
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)

	TimetablePreview(settings)

	LayoutPreferences(viewModel)
}


/** Live-Vorschau: fünf Beispielstunden, die sofort die aktuellen Einstellungen zeigen. */
@Composable
private fun TimetablePreview(settings: UserSettings?) {
	val s = settings ?: UserSettings.getDefaultInstance()
	val colors = TimetableColors.from(s)

	data class Sample(val subject: String, val top: String, val bottom: String, val color: Color?, val label: Int, val cancelled: Boolean = false, val italic: Boolean = false)

	val samples = listOf(
		Sample("M", "MÜL", "A104", colors.regularColorFor("M")?.let { Color(it) }, R.string.feature_settings_mega_status_regular),
		Sample("D", "SCH", "B12", Color(colors.irregular), R.string.feature_settings_mega_status_irregular),
		Sample("E", "WEB", "A201", Color(colors.teacherAbsent), R.string.feature_settings_mega_status_teacher_absent),
		Sample("BIO", "KLE", "NW1", Color(colors.exam), R.string.feature_settings_mega_status_exam),
		Sample("GE", "HOF", "A003", Color(colors.cancelled), R.string.feature_settings_mega_status_cancelled, cancelled = true),
		Sample(
			"PH", "WIN", "12-14",
			colors.projected?.let { Color(it) }
				?: lerp(colors.regularColorFor("PH")?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
					MaterialTheme.colorScheme.surface.copy(alpha = 1f), TimetableColorDefaults.PROJECTED_DIM_FRACTION),
			R.string.feature_settings_mega_status_projected, italic = true
		),
	)

	Card(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 8.dp),
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
	) {
		Column(modifier = Modifier.padding(12.dp)) {
			Text(
				stringResource(R.string.feature_settings_mega_preview),
				style = MaterialTheme.typography.titleSmall,
				color = MaterialTheme.colorScheme.primary,
				modifier = Modifier.padding(bottom = 8.dp)
			)
			Row(horizontalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.fillMaxWidth()) {
				samples.forEach { sample ->
					Column(
						horizontalAlignment = Alignment.CenterHorizontally,
						modifier = Modifier.weight(1f)
					) {
						PreviewTile(sample.subject, sample.top, sample.bottom, sample.color, sample.cancelled && colors.strikeCancelled, s, sample.italic)
						Text(
							stringResource(sample.label),
							style = MaterialTheme.typography.labelSmall,
							textAlign = TextAlign.Center,
							maxLines = 2,
							modifier = Modifier.padding(top = 4.dp)
						)
					}
				}
			}
		}
	}
}

@Composable
private fun PreviewTile(
	subject: String,
	top: String,
	bottom: String,
	color: Color?,
	strike: Boolean,
	s: UserSettings,
	italic: Boolean = false,
) {
	val background = color ?: MaterialTheme.colorScheme.primary
	val textColor = when {
		color == null -> MaterialTheme.colorScheme.onPrimary
		background.luminance() > 0.4f -> Color.Black
		else -> Color.White
	}
	val decoration = if (strike) TextDecoration.LineThrough else TextDecoration.None
	val fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal
	val infoStyle = TextStyle(fontSize = s.timetableLessonInfoFontSize.sp, color = textColor, textDecoration = decoration, fontStyle = fontStyle)
	val nameStyle = TextStyle(
		fontSize = s.timetableLessonNameFontSize.sp,
		fontWeight = if (s.timetableBoldLessonName) FontWeight.Bold else FontWeight.Normal,
		color = textColor,
		textDecoration = decoration,
		fontStyle = fontStyle
	)

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.height(72.dp)
			.padding(s.timetableItemPadding.coerceAtMost(12).dp)
			.clip(RoundedCornerShape(s.timetableItemCornerRadius.coerceAtMost(32).dp))
			.background(background)
			.padding(horizontal = 2.dp)
	) {
		Text(
			top, style = infoStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
			textAlign = if (s.timetableCenteredLessonInfo) TextAlign.Center else TextAlign.Start,
			modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
		)
		Text(
			subject, style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
			modifier = Modifier.align(Alignment.Center)
		)
		Text(
			bottom, style = infoStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
			textAlign = if (s.timetableCenteredLessonInfo) TextAlign.Center else TextAlign.End,
			modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)
		)
	}
}

/** Größe, Abstände und Schrift der Stunden (früher unter „Stundenplan“). */
@Composable
private fun LayoutPreferences(viewModel: SettingsViewModel) {
	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_timetable_item_appearance)) {
		NumericInputPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_item_padding)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_padding),
					contentDescription = null
				)
			},
			unit = "dp",
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableItemPadding },
			onValueChange = { timetableItemPadding = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_item_corner_radius)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_rounded_corner),
					contentDescription = null
				)
			},
			unit = "dp",
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableItemCornerRadius },
			onValueChange = { timetableItemCornerRadius = it }
		)
	}

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_timetable_lesson_text)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_centered_lesson_info)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_timetable_centered_lesson_info),
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_align_center),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableCenteredLessonInfo },
			onValueChange = { timetableCenteredLessonInfo = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_bold_lesson_name)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_timetable_bold_lesson_name),
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_format_bold),
					contentDescription = null
				)
			},
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableBoldLessonName },
			onValueChange = { timetableBoldLessonName = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_lesson_name_font_size)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_font_size),
					contentDescription = null
				)
			},
			unit = "sp",
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableLessonNameFontSize },
			onValueChange = { timetableLessonNameFontSize = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_timetable_lesson_info_font_size)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_font_size),
					contentDescription = null
				)
			},
			unit = "sp",
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.timetableLessonInfoFontSize },
			onValueChange = { timetableLessonInfoFontSize = it }
		)
	}
}
