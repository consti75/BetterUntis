package com.sapuseven.untis.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sapuseven.untis.core.datastore.model.PeriodTransition
import com.sapuseven.untis.core.domain.navigation.FeatureRoute
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.mega.LocalGlassHaze
import com.sapuseven.untis.core.ui.mega.LocalMegaBarState
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaBarState
import com.sapuseven.untis.core.ui.mega.MegaDesign
import com.sapuseven.untis.core.ui.mega.MegaPillBar
import com.sapuseven.untis.core.ui.mega.MegaPillItem
import com.sapuseven.untis.feature.infocenter.navigation.AbsencesRoute
import com.sapuseven.untis.feature.infocenter.navigation.ExamsRoute
import com.sapuseven.untis.feature.infocenter.navigation.HomeworkRoute
import com.sapuseven.untis.feature.infocenter.navigation.absencesRoute
import com.sapuseven.untis.feature.infocenter.navigation.examsRoute
import com.sapuseven.untis.feature.infocenter.navigation.homeworkRoute
import com.sapuseven.untis.feature.infocenter.navigation.infoCenterScreen
import com.sapuseven.untis.feature.infocenter.navigation.messagesRoute
import com.sapuseven.untis.feature.login.navigation.loginScreen
import com.sapuseven.untis.feature.login.navigation.navigateToLoginDataInput
import com.sapuseven.untis.feature.roomfinder.navigation.roomFinderRoute
import com.sapuseven.untis.feature.roomfinder.navigation.roomFinderScreen
import com.sapuseven.untis.feature.settings.navigation.settingsRoute
import com.sapuseven.untis.feature.settings.navigation.settingsScreen
import com.sapuseven.untis.feature.timetable.navigation.MoreRoute
import com.sapuseven.untis.feature.timetable.navigation.TAB_FADE_IN_MILLIS
import com.sapuseven.untis.feature.timetable.navigation.TAB_FADE_OUT_MILLIS
import com.sapuseven.untis.feature.timetable.navigation.TimetableBaseRoute
import com.sapuseven.untis.feature.timetable.navigation.TimetableRoute
import com.sapuseven.untis.feature.timetable.navigation.moreScreen
import com.sapuseven.untis.feature.timetable.navigation.navigateToPeriodDetails
import com.sapuseven.untis.feature.timetable.navigation.navigateToTimetable
import com.sapuseven.untis.feature.timetable.navigation.navigateToUserDelete
import com.sapuseven.untis.feature.timetable.navigation.navigateToUserList
import com.sapuseven.untis.feature.timetable.navigation.periodDetailsScreen
import com.sapuseven.untis.feature.timetable.navigation.timetableScreen
import com.sapuseven.untis.feature.timetable.navigation.userListScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.sapuseven.untis.feature.timetable.R as TimetableR

/** Die Seiten, zwischen denen die schwebende Leiste des neuen Designs wechselt. */
private enum class MegaTab { TIMETABLE, HOMEWORK, EXAMS, ABSENCES, MORE }

private fun NavDestination.megaTab(): MegaTab? = when {
	hasRoute<TimetableRoute>() -> MegaTab.TIMETABLE
	hasRoute<HomeworkRoute>() -> MegaTab.HOMEWORK
	hasRoute<ExamsRoute>() -> MegaTab.EXAMS
	hasRoute<AbsencesRoute>() -> MegaTab.ABSENCES
	hasRoute<MoreRoute>() -> MegaTab.MORE
	else -> null
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(
	modifier: Modifier = Modifier,
	navController: NavHostController = rememberNavController(),
	startDestination: Any,
	periodTransition: PeriodTransition = PeriodTransition.TRANSITION_SHEET,
	megaDesign: MegaDesign = MegaDesign(),
) {
	val currentPeriodTransition by rememberUpdatedState(periodTransition)
	val currentMegaDesign by rememberUpdatedState(megaDesign)

	// Wechsel zwischen zwei Knöpfen der schwebenden Leiste: nur kurz überblenden
	val isTabSwitch: AnimatedContentTransitionScope<NavBackStackEntry>.() -> Boolean = remember {
		{
			currentMegaDesign.enabled &&
					initialState.destination.megaTab() != null &&
					targetState.destination.megaTab() != null
		}
	}

	val megaBarState = remember { MegaBarState() }
	val hazeState = rememberHazeState()
	val blur = megaDesign.enabled && megaDesign.glassBlur

	Box(modifier.fillMaxSize()) {
		CompositionLocalProvider(LocalMegaDesign provides megaDesign, LocalMegaBarState provides megaBarState) {
			SharedTransitionLayout(
				// Nur mit Glas-Unschärfe wird der Inhalt für die Leiste mitgezeichnet
				modifier = if (blur) Modifier.hazeSource(hazeState) else Modifier
			) {
				NavHost(
					navController = navController,
					startDestination = startDestination,
					enterTransition = {
						if (isTabSwitch()) fadeIn(tween(TAB_FADE_IN_MILLIS))
						else fadeIn(tween(250)) + slideInHorizontally { it / 2 }
					},
					exitTransition = {
						if (isTabSwitch()) fadeOut(tween(TAB_FADE_OUT_MILLIS))
						else fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
					},
					popEnterTransition = {
						if (isTabSwitch()) fadeIn(tween(TAB_FADE_IN_MILLIS))
						else fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
					},
					popExitTransition = {
						if (isTabSwitch()) fadeOut(tween(TAB_FADE_OUT_MILLIS))
						else fadeOut(tween(200)) + slideOutHorizontally { it / 2 }
					},
				) {
					loginScreen(
						navController = navController,
						onComplete = {
							navController.navigateToTimetable { popUpTo(0) }
						}
					)

					timetableScreen(
						navController = navController,
						onElementClick = navController::navigateToTimetable,
						onPeriodDetails = navController::navigateToPeriodDetails,
						sharedTransitionScope = this@SharedTransitionLayout,
						featureRoutes = {
							listOf(
								examsRoute(),
								homeworkRoute(),
								absencesRoute(),
								messagesRoute(),
								roomFinderRoute(),
								settingsRoute(),
							)
						},
						userListDestination = {
							userListScreen(
								onBackClick = navController::popBackStack,
								onUserEdit = navController::navigateToLoginDataInput,
								onUserDelete = navController::navigateToUserDelete,
							)
						},
						periodDetailsDestination = {
							periodDetailsScreen(
								onBackClick = navController::popBackStack,
								onElementClick = navController::navigateToTimetable,
								sharedTransitionScope = this@SharedTransitionLayout,
								periodTransition = { currentPeriodTransition },
							)
						},
						periodTransition = { currentPeriodTransition },
						isTabSwitch = isTabSwitch,
					)

					moreScreen(
						// alles aus der Seitenleiste, was nicht unten in der Leiste steht
						routes = {
							listOf(
								roomFinderRoute(),
								messagesRoute(),
								settingsRoute(),
							)
						},
						onNavigate = navController::navigate,
						onElementClick = navController::navigateToTimetable,
						onUserListClick = navController::navigateToUserList,
					)

					infoCenterScreen(
						navController = navController,
					)

					roomFinderScreen(
						navController = navController,
						onRoomClick = { navController.navigateToTimetable(it, ElementType.ROOM) }
					)

					settingsScreen(
						navController = navController
					)
				}
			}
		}

		if (megaDesign.enabled) {
			val backStackEntry by navController.currentBackStackEntryAsState()
			val currentTab = backStackEntry?.destination?.megaTab()

			AnimatedVisibility(
				visible = currentTab != null && !megaBarState.overlayOpen,
				enter = slideInVertically { it } + fadeIn(),
				exit = slideOutVertically { it } + fadeOut(),
				modifier = Modifier.align(Alignment.BottomCenter)
			) {
				CompositionLocalProvider(LocalGlassHaze provides if (blur) hazeState else null) {
					MegaBottomBar(
						currentTab = currentTab,
						onTabClick = { tab ->
							navController.navigateToMegaTab(tab, currentTab, backStackEntry)
						}
					)
				}
			}
		}
	}
}

@Composable
private fun MegaBottomBar(
	currentTab: MegaTab?,
	onTabClick: (MegaTab) -> Unit,
) {
	val homework = FeatureRoute.homeworkRoute()
	val exams = FeatureRoute.examsRoute()
	val absences = FeatureRoute.absencesRoute()

	MegaPillBar(
		items = listOf(
			MegaPillItem(
				icon = rememberVectorPainter(Icons.Outlined.DateRange),
				label = stringResource(TimetableR.string.feature_timetable_mega_nav_timetable),
				selected = currentTab == MegaTab.TIMETABLE,
				onClick = { onTabClick(MegaTab.TIMETABLE) }
			),
			MegaPillItem(
				icon = painterResource(homework.icon),
				label = stringResource(homework.label),
				selected = currentTab == MegaTab.HOMEWORK,
				onClick = { onTabClick(MegaTab.HOMEWORK) }
			),
			MegaPillItem(
				icon = painterResource(exams.icon),
				label = stringResource(exams.label),
				selected = currentTab == MegaTab.EXAMS,
				onClick = { onTabClick(MegaTab.EXAMS) }
			),
			MegaPillItem(
				icon = painterResource(absences.icon),
				label = stringResource(absences.label),
				selected = currentTab == MegaTab.ABSENCES,
				onClick = { onTabClick(MegaTab.ABSENCES) }
			),
			MegaPillItem(
				icon = painterResource(com.sapuseven.untis.core.ui.R.drawable.core_ui_nav_more),
				label = stringResource(TimetableR.string.feature_timetable_mega_nav_more),
				selected = currentTab == MegaTab.MORE,
				onClick = { onTabClick(MegaTab.MORE) }
			),
		)
	)
}

/**
 * Wechselt zu einem Knopf der schwebenden Leiste. Der zuletzt gezeigte Stundenplan bleibt dabei
 * immer unten im Verlauf, damit „Zurück“ dorthin führt.
 */
private fun NavHostController.navigateToMegaTab(tab: MegaTab, currentTab: MegaTab?, entry: NavBackStackEntry?) {
	when (tab) {
		MegaTab.TIMETABLE -> {
			if (currentTab != MegaTab.TIMETABLE) {
				if (!popBackStack<TimetableRoute>(inclusive = false)) navigateToTimetable()
			} else if (entry?.toRoute<TimetableRoute>()?.id != null) {
				// Stundenplan einer Klasse/eines Lehrers offen: zurück zum eigenen
				navigate(TimetableRoute()) {
					popUpTo<TimetableBaseRoute>()
					launchSingleTop = true
				}
			}
		}

		else -> {
			if (tab == currentTab) return
			val route: Any = when (tab) {
				MegaTab.HOMEWORK -> HomeworkRoute
				MegaTab.EXAMS -> ExamsRoute
				MegaTab.ABSENCES -> AbsencesRoute
				else -> MoreRoute
			}
			navigate(route) {
				popUpTo<TimetableRoute>()
				launchSingleTop = true
			}
		}
	}
}
