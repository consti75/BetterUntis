package com.sapuseven.untis.feature.settings.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.sapuseven.untis.core.domain.navigation.FeatureRoute
import com.sapuseven.untis.core.domain.navigation.FeatureRouteDsl
import com.sapuseven.untis.core.domain.navigation.FeatureRouteItem
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsCategoryScreen
import com.sapuseven.untis.feature.settings.debug.ApiDebugScreen
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryAbout
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryAboutContributors
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryAboutLibraries
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryGeneral
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryNotifications
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryStyling
import com.sapuseven.untis.feature.settings.fragments.SettingsGlass
import com.sapuseven.untis.feature.settings.fragments.SettingsStylingBackground
import com.sapuseven.untis.feature.settings.fragments.SettingsStylingColors
import com.sapuseven.untis.feature.settings.fragments.SettingsStylingLayout
import com.sapuseven.untis.feature.settings.fragments.StylingPage
import com.sapuseven.untis.feature.settings.fragments.SettingsSubjectColors
import com.sapuseven.untis.feature.settings.fragments.SettingsCategoryTimetable
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute {
	@Serializable
	data object Categories

	@Serializable
	data object General

	@Serializable
	data object Styling

	/** Eigene Farben pro Fach */
	@Serializable
	data object SubjectColors

	/** Unterseiten von „Design“ (MEGA Untis) */
	@Serializable
	data object Glass

	@Serializable
	data object StylingColors

	@Serializable
	data object StylingBackground

	@Serializable
	data object StylingLayout

	@Serializable
	data class Timetable(@StringRes val highlightTitle: Int = -1)

	@Serializable
	data object Notifications

	/** Sicherung der eigenen Daten (MEGA Untis) */
	@Serializable
	data object Backup

	/** Lokale KI-Funktionen (MEGA Untis) */
	@Serializable
	data object Ai

	@Serializable
	data object About {

		@Serializable
		data object Libraries

		@Serializable
		data object Contributors

		/** Versteckter Debug-Bildschirm für die Rohdaten der neuen API */
		@Serializable
		data object ApiDebug
	}
}

fun NavController.navigateToSettings() {
	navigate(route = SettingsRoute)
}

fun NavGraphBuilder.settingsScreen(
	navController: NavHostController,
	onOpenDetailsLayout: () -> Unit = {},
) {
	navigation<SettingsRoute>(startDestination = SettingsRoute.Categories) {
		composable<SettingsRoute.Categories> { entry ->
			SettingsScreen(
				onBackPressed = { navController.popBackStack() },
				onNavigate = { navController.navigate(it) },
			)
		}

		composable<SettingsRoute.General> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_preferences_general)
			) { viewModel ->
				SettingsCategoryGeneral(viewModel)
			}
		}

		composable<SettingsRoute.Styling> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_preferences_styling)
			) { viewModel ->
				SettingsCategoryStyling(
					viewModel,
					onOpenSubjectColors = { navController.navigate(SettingsRoute.SubjectColors) },
					onOpenPage = { page ->
						navController.navigate(
							when (page) {
								StylingPage.GLASS -> SettingsRoute.Glass
								StylingPage.COLORS -> SettingsRoute.StylingColors
								StylingPage.BACKGROUND -> SettingsRoute.StylingBackground
								StylingPage.LAYOUT -> SettingsRoute.StylingLayout
							}
						)
					}
				)
			}
		}

		composable<SettingsRoute.Glass> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_category_glass),
				header = { viewModel -> com.sapuseven.untis.feature.settings.fragments.SettingsGlassPreview(viewModel) },
			) { viewModel ->
				SettingsGlass(viewModel)
			}
		}

		composable<SettingsRoute.StylingColors> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_page_colors)
			) { viewModel ->
				SettingsStylingColors(
					viewModel,
					onOpenSubjectColors = { navController.navigate(SettingsRoute.SubjectColors) }
				)
			}
		}

		composable<SettingsRoute.StylingBackground> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_page_background)
			) { viewModel ->
				SettingsStylingBackground(viewModel)
			}
		}

		composable<SettingsRoute.StylingLayout> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_page_layout)
			) { viewModel ->
				SettingsStylingLayout(viewModel)
			}
		}

		composable<SettingsRoute.SubjectColors> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_subject_colors_title)
			) { viewModel ->
				SettingsSubjectColors(viewModel)
			}
		}

		composable<SettingsRoute.Timetable> { entry ->
			val args = entry.toRoute<SettingsRoute.Timetable>()

			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_preferences_timetable)
			) { viewModel ->
				SettingsCategoryTimetable(viewModel, highlightTitle = args.highlightTitle, onOpenDetailsLayout = onOpenDetailsLayout)
			}
		}

		composable<SettingsRoute.Notifications> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_preferences_notifications)
			) { viewModel ->
				SettingsCategoryNotifications(viewModel)
			}
		}

		composable<SettingsRoute.Backup> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_backup)
			) { viewModel ->
				com.sapuseven.untis.feature.settings.fragments.SettingsCategoryBackup(viewModel)
			}
		}

		composable<SettingsRoute.Ai> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_mega_ai)
			) { viewModel ->
				com.sapuseven.untis.feature.settings.fragments.SettingsCategoryAi(viewModel)
			}
		}

		composable<SettingsRoute.About> {
			SettingsCategoryScreen(
				navController = navController,
				title = stringResource(id = R.string.feature_settings_preferences_info)
			) { viewModel ->
				SettingsCategoryAbout(navController, viewModel)
			}
		}

		composable<SettingsRoute.About.Contributors> {
			SettingsCategoryAboutContributors(navController)
		}

		composable<SettingsRoute.About.ApiDebug> {
			ApiDebugScreen(onBack = { navController.navigateUp() })
		}

		composable<SettingsRoute.About.Libraries> {
			SettingsCategoryAboutLibraries(navController)
		}
	}
}

@FeatureRouteDsl
fun FeatureRoute.settingsRoute(): FeatureRouteItem = FeatureRouteItem(
	R.drawable.feature_settings_nav_icon,
	R.string.feature_settings_activity_title_settings,
	SettingsRoute,
	com.sapuseven.untis.core.domain.navigation.FeatureRouteGroup.BOTTOM
)
