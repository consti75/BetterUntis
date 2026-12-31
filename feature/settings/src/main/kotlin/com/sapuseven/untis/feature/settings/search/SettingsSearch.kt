package com.sapuseven.untis.feature.settings.search

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import com.sapuseven.untis.core.ui.R as CoreUiR
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.navigation.SettingsRoute
import kotlinx.coroutines.delay

/**
 * Ein Eintrag der Einstellungssuche (MEGA Untis).
 *
 * @property title Name der Einstellung
 * @property summary Beschreibung (wird mit durchsucht)
 * @property group Abschnitt innerhalb der Seite
 * @property category Seite der Einstellungen
 * @property route Ziel beim Antippen
 */
class SettingsSearchEntry(
	@StringRes val title: Int,
	@StringRes val summary: Int?,
	@StringRes val group: Int?,
	@StringRes val category: Int,
	val route: () -> Any,
)

/**
 * Einstellung, die nach einer Suche angesprungen werden soll. Die Seite scrollt dorthin und lässt
 * den Eintrag kurz aufleuchten.
 */
object SettingsHighlight {
	var pending by mutableIntStateOf(0)
		private set
	private var requestedAt = 0L

	/** Nach dem Antippen eines Suchergebnisses: diese Einstellung zeigen */
	fun request(@StringRes title: Int) {
		requestedAt = android.os.SystemClock.uptimeMillis()
		pending = title
	}

	/** Nur kurz nach der Suche gültig, damit später nichts unerwartet aufleuchtet */
	fun isPending(@StringRes title: Int) =
		pending == title && android.os.SystemClock.uptimeMillis() - requestedAt < 3_000

	fun clear() {
		pending = 0
	}
}

/** Markiert eine Einstellung als Ziel der Suche: wird nach dem Antippen eines Suchergebnisses angezeigt. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.searchTarget(@StringRes title: Int): Modifier = composed {
	if (!SettingsHighlight.isPending(title)) return@composed this
	val requester = remember { BringIntoViewRequester() }
	val flash = remember { Animatable(0f) }
	LaunchedEffect(title) {
		delay(350) // Seitenwechsel abwarten
		requester.bringIntoView()
		repeat(2) {
			flash.animateTo(1f, tween(250))
			flash.animateTo(0f, tween(450))
		}
		SettingsHighlight.clear()
	}
	val color = MaterialTheme.colorScheme.primary
	this
		.bringIntoViewRequester(requester)
		.background(color.copy(alpha = 0.22f * flash.value).takeIf { flash.value > 0f } ?: Color.Transparent)
}

/** Sucht in Name, Beschreibung, Abschnitt und Seite; alle Wörter der Suche müssen vorkommen. */
fun searchSettings(query: String, text: (Int) -> String): List<SettingsSearchEntry> {
	val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
	if (words.isEmpty()) return emptyList()
	return SETTINGS_SEARCH_INDEX
		.map { entry ->
			val title = text(entry.title).lowercase()
			val haystack = listOfNotNull(
				title,
				entry.summary?.let(text),
				entry.group?.let(text),
				text(entry.category)
			).joinToString(" ").lowercase()
			entry to when {
				!words.all { haystack.contains(it) } -> -1
				words.all { title.contains(it) } -> 2
				else -> 1
			}
		}
		.filter { it.second > 0 }
		.sortedByDescending { it.second }
		.map { it.first }
}

/** Alle durchsuchbaren Einstellungen */
val SETTINGS_SEARCH_INDEX: List<SettingsSearchEntry> = listOf(
	SettingsSearchEntry(R.string.feature_settings_mega_ai_enable, R.string.feature_settings_mega_ai_intro, null, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_teams, R.string.feature_settings_mega_ai_teams_desc, R.string.feature_settings_mega_ai_category_teams, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_threshold, null, R.string.feature_settings_mega_ai_category_teams, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_test, R.string.feature_settings_mega_ai_test_desc, R.string.feature_settings_mega_ai_category_teams, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_category_channels, R.string.feature_settings_mega_ai_channels_hint, null, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_mode_title, R.string.feature_settings_mega_ai_channels_mode_hint, R.string.feature_settings_mega_ai_category_channels, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_search, R.string.feature_settings_mega_ai_search_desc, R.string.feature_settings_mega_ai_category_search, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_ai_delete_all, null, null, R.string.feature_settings_mega_ai) { SettingsRoute.Ai },
	SettingsSearchEntry(R.string.feature_settings_mega_presets, R.string.feature_settings_mega_presets_desc_subject, null, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_mega_subject_colors_title, R.string.feature_settings_mega_subject_colors_hint, null, R.string.feature_settings_preferences_styling) { SettingsRoute.SubjectColors },
	SettingsSearchEntry(R.string.feature_settings_preference_automute_enable, R.string.feature_settings_preference_automute_enable_summary, R.string.feature_settings_preference_category_general_automute, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_preference_automute_preferences, null, R.string.feature_settings_preference_category_general_automute, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_mega_attachments_autosave, R.string.feature_settings_mega_attachments_autosave_desc, R.string.feature_settings_mega_category_messages, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_preference_reports_info, R.string.feature_settings_preference_reports_info_desc, R.string.feature_settings_preference_category_reports, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_mega_report_now, R.string.feature_settings_mega_report_now_desc, R.string.feature_settings_preference_category_reports, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_preference_reports_enable, R.string.feature_settings_mega_reports_enable_desc, R.string.feature_settings_preference_category_reports, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_preference_app_language, null, null, R.string.feature_settings_preferences_general) { SettingsRoute.General },
	SettingsSearchEntry(R.string.feature_settings_mega_design_choice, R.string.feature_settings_mega_design_choice_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_blur, R.string.feature_settings_mega_glass_blur_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_glass, R.string.feature_settings_mega_liquid_glass_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_everywhere, R.string.feature_settings_mega_liquid_everywhere_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_power_save, R.string.feature_settings_mega_liquid_power_save_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_refraction, R.string.feature_settings_mega_liquid_refraction_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_dispersion, R.string.feature_settings_mega_liquid_dispersion_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_blur, R.string.feature_settings_mega_liquid_blur_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_tint, R.string.feature_settings_mega_liquid_tint_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_lens, R.string.feature_settings_mega_liquid_lens_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_gloss, R.string.feature_settings_mega_liquid_gloss_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_drag, R.string.feature_settings_mega_liquid_drag_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_liquid_shrink, R.string.feature_settings_mega_liquid_shrink_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_everywhere, R.string.feature_settings_mega_glass_everywhere_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_colors, null, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_color1, null, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_color2, null, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_color3, null, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_color_strength, R.string.feature_settings_mega_glass_color_strength_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_opacity, R.string.feature_settings_mega_glass_opacity_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_blur_radius, R.string.feature_settings_mega_glass_blur_radius_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_rim, R.string.feature_settings_mega_glass_rim_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_tint, R.string.feature_settings_mega_glass_tint_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_power_save, R.string.feature_settings_mega_power_save_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_power_low_battery, R.string.feature_settings_mega_power_low_battery_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_glass_reset, R.string.feature_settings_mega_glass_reset_desc, R.string.feature_settings_mega_category_glass, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_bar_labels, R.string.feature_settings_mega_bar_labels_desc, R.string.feature_settings_mega_category_display, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_mega_holiday_countdown, R.string.feature_settings_mega_holiday_countdown_desc, R.string.feature_settings_mega_category_display, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_mega_regular_mode, null, R.string.feature_settings_mega_category_regular, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_subject_colors, R.string.feature_settings_mega_subject_colors_desc, R.string.feature_settings_mega_category_regular, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_subject_palette, null, R.string.feature_settings_mega_category_regular, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_regular_custom, null, R.string.feature_settings_mega_category_regular, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_homework_icon_color, R.string.feature_settings_mega_homework_icon_color_desc, R.string.feature_settings_mega_category_regular, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_background_projected, null, R.string.feature_settings_mega_category_projected, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_background_irregular, R.string.feature_settings_mega_background_irregular_desc, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_background_teacher_absent, R.string.feature_settings_mega_background_teacher_absent_desc, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_background_exam, null, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_background_cancelled, null, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_strike_cancelled, null, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_colors_reset, R.string.feature_settings_mega_colors_reset_desc, R.string.feature_settings_mega_category_status, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_holiday_illustrations, null, R.string.feature_settings_mega_category_holidays, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_seasonal, R.string.feature_settings_mega_seasonal_desc, R.string.feature_settings_mega_category_holidays, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_seasonal_preview_christmas, R.string.feature_settings_mega_seasonal_preview_desc, R.string.feature_settings_mega_category_holidays, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_seasonal_preview_new_year, R.string.feature_settings_mega_seasonal_preview_desc, R.string.feature_settings_mega_category_holidays, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_preference_background_future, null, R.string.feature_settings_mega_category_background, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_preference_background_past, null, R.string.feature_settings_mega_category_background, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_background_holiday, R.string.feature_settings_mega_background_holiday_desc, R.string.feature_settings_mega_category_background, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_background_absence, R.string.feature_settings_mega_background_absence_desc, R.string.feature_settings_mega_category_background, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_marker, null, R.string.feature_settings_mega_category_background, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_preferences_theme_color, R.string.feature_settings_mega_theme_color_desc, R.string.feature_settings_preference_category_styling_themes, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_preference_dark_theme, null, R.string.feature_settings_preference_category_styling_themes, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_preference_dark_theme_oled, R.string.feature_settings_preference_dark_theme_oled_desc, R.string.feature_settings_preference_category_styling_themes, R.string.feature_settings_preferences_styling) { SettingsRoute.Styling },
	SettingsSearchEntry(R.string.feature_settings_mega_category_glass, R.string.feature_settings_mega_page_glass_off, null, R.string.feature_settings_preferences_styling) { SettingsRoute.Glass },
	SettingsSearchEntry(R.string.feature_settings_mega_page_colors, R.string.feature_settings_mega_page_colors_desc, null, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingColors },
	SettingsSearchEntry(R.string.feature_settings_mega_page_background, R.string.feature_settings_mega_page_background_desc, null, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingBackground },
	SettingsSearchEntry(R.string.feature_settings_mega_page_layout, R.string.feature_settings_mega_page_layout_desc, null, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_item_padding, null, R.string.feature_settings_preference_category_timetable_item_appearance, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_item_corner_radius, null, R.string.feature_settings_preference_category_timetable_item_appearance, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_lesson_name_font_size, null, R.string.feature_settings_preference_category_timetable_lesson_text, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_lesson_info_font_size, null, R.string.feature_settings_preference_category_timetable_lesson_text, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_centered_lesson_info, null, R.string.feature_settings_preference_category_timetable_lesson_text, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_bold_lesson_name, null, R.string.feature_settings_preference_category_timetable_lesson_text, R.string.feature_settings_preferences_styling) { SettingsRoute.StylingLayout },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_personal_timetable, null, R.string.feature_settings_mega_category_my_timetable, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_school_state, R.string.feature_settings_mega_school_state_desc, R.string.feature_settings_mega_category_school, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_half_year_report, null, R.string.feature_settings_mega_category_school, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_half_year_weighting, R.string.feature_settings_mega_half_year_weighting_desc, R.string.feature_settings_mega_category_school, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_hidden_subjects, R.string.feature_settings_mega_hidden_subjects_desc, R.string.feature_settings_mega_category_my_timetable, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_hide_cancelled, R.string.feature_settings_mega_hide_cancelled_desc, R.string.feature_settings_preference_category_display_options, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_long_subject_names, R.string.feature_settings_mega_long_subject_names_desc, R.string.feature_settings_preference_category_display_options, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_details_layout, R.string.feature_settings_mega_details_layout_desc, null, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_preference_timetable_range_index_reset, R.string.feature_settings_preference_timetable_range_index_reset_desc, R.string.feature_settings_preference_category_display_options, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_fit_screen, R.string.feature_settings_mega_fit_screen_desc, R.string.feature_settings_mega_category_size, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_zoom_level, null, R.string.feature_settings_mega_category_size, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_zoom_gesture, R.string.feature_settings_mega_zoom_gesture_desc, R.string.feature_settings_mega_category_size, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_highlight_current, R.string.feature_settings_mega_highlight_current_desc, R.string.feature_settings_mega_category_highlight, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_highlight_style, null, R.string.feature_settings_mega_category_highlight, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_highlight_demo, R.string.feature_settings_mega_highlight_demo_desc, R.string.feature_settings_mega_category_highlight, R.string.feature_settings_preferences_timetable) { SettingsRoute.Timetable() },
	SettingsSearchEntry(R.string.feature_settings_mega_notif_overview_system, R.string.feature_settings_mega_notif_overview_allowed, R.string.feature_settings_mega_notif_overview_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_messages, R.string.feature_settings_mega_new_messages_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_homework, R.string.feature_settings_mega_new_homework_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_exams, R.string.feature_settings_mega_new_exams_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_interval, R.string.feature_settings_mega_new_interval_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_check, R.string.feature_settings_mega_new_check_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_new_test, R.string.feature_settings_mega_new_test_desc, R.string.feature_settings_mega_new_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_notif_notes_info, R.string.feature_settings_mega_notif_notes_info_desc, R.string.feature_settings_mega_notif_notes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_preference_notifications_enable, R.string.feature_settings_preference_notifications_enable_desc, null, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_preference_notifications_multiple, R.string.feature_settings_preference_notifications_multiple_desc, null, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_preference_notifications_first_lesson, R.string.feature_settings_preference_notifications_first_lesson_desc, null, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_preference_notifications_clear, null, null, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_enable, R.string.feature_settings_mega_changes_enable_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_saver, R.string.feature_settings_mega_changes_saver_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_wifi_only, R.string.feature_settings_mega_changes_wifi_only_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_status, R.string.feature_settings_mega_changes_status_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_battery, null, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_autostart, R.string.feature_settings_mega_changes_autostart_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_check_now, null, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_changes_test, R.string.feature_settings_mega_changes_test_desc, R.string.feature_settings_mega_changes_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_homework_enable, R.string.feature_settings_mega_homework_enable_desc, R.string.feature_settings_mega_homework_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_exam_enable, R.string.feature_settings_mega_exam_enable_desc, R.string.feature_settings_mega_exam_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_exam_add, null, R.string.feature_settings_mega_exam_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_exam_test, R.string.feature_settings_mega_exam_test_desc, R.string.feature_settings_mega_exam_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_homework_add, null, R.string.feature_settings_mega_homework_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_homework_test, R.string.feature_settings_mega_homework_test_desc, R.string.feature_settings_mega_homework_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_lateness_enable, R.string.feature_settings_mega_lateness_enable_desc, R.string.feature_settings_mega_lateness_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_lateness_ask_all, R.string.feature_settings_mega_lateness_ask_all_desc, R.string.feature_settings_mega_lateness_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_lateness_teachers, R.string.feature_settings_mega_lateness_teachers_desc, R.string.feature_settings_mega_lateness_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_enable, R.string.feature_settings_mega_wake_up_enable_desc, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_minutes, null, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_sound, R.string.feature_settings_mega_wake_up_sound_desc, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_vibrate, null, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_snooze, null, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_wake_up_test, R.string.feature_settings_mega_wake_up_test_desc, R.string.feature_settings_mega_wake_up_category, R.string.feature_settings_preferences_notifications) { SettingsRoute.Notifications },
	SettingsSearchEntry(R.string.feature_settings_mega_backup_export, R.string.feature_settings_mega_backup_export_desc, R.string.feature_settings_mega_backup_category_manual, R.string.feature_settings_mega_backup) { SettingsRoute.Backup },
	SettingsSearchEntry(R.string.feature_settings_mega_backup_import, R.string.feature_settings_mega_backup_import_desc, R.string.feature_settings_mega_backup_category_manual, R.string.feature_settings_mega_backup) { SettingsRoute.Backup },
	SettingsSearchEntry(R.string.feature_settings_mega_backup_auto, R.string.feature_settings_mega_backup_auto_desc, R.string.feature_settings_mega_backup_category_auto, R.string.feature_settings_mega_backup) { SettingsRoute.Backup },
	SettingsSearchEntry(R.string.feature_settings_mega_backup_folder, null, R.string.feature_settings_mega_backup_category_auto, R.string.feature_settings_mega_backup) { SettingsRoute.Backup },
	SettingsSearchEntry(R.string.feature_settings_mega_backup_android_info, R.string.feature_settings_mega_backup_android_info_desc, R.string.feature_settings_mega_backup_category_android, R.string.feature_settings_mega_backup) { SettingsRoute.Backup },
	SettingsSearchEntry(R.string.feature_settings_preference_info_app_version, null, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_github, null, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_onboarding, R.string.feature_settings_preference_info_onboarding_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_update_test, R.string.feature_settings_preference_info_update_test_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_changelog, R.string.feature_settings_preference_info_changelog_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_update_check, R.string.feature_settings_preference_info_update_check_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_update_auto, R.string.feature_settings_preference_info_update_auto_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_based_on, R.string.feature_settings_preference_info_based_on_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_license, R.string.feature_settings_preference_info_license_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_contributors, R.string.feature_settings_preference_info_contributors_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_libraries, R.string.feature_settings_preference_info_libraries_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
	SettingsSearchEntry(R.string.feature_settings_preference_info_export_logs, R.string.feature_settings_preference_info_export_logs_desc, R.string.feature_settings_preference_info_general, R.string.feature_settings_preferences_info) { SettingsRoute.About },
)
