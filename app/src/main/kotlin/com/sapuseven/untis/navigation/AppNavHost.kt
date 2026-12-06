package com.sapuseven.untis.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.sapuseven.untis.core.datastore.model.PeriodTransition
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.feature.infocenter.navigation.examsRoute
import com.sapuseven.untis.feature.infocenter.navigation.homeworkRoute
import com.sapuseven.untis.feature.infocenter.navigation.absencesRoute
import com.sapuseven.untis.feature.infocenter.navigation.messagesRoute
import com.sapuseven.untis.feature.infocenter.navigation.infoCenterScreen
import com.sapuseven.untis.feature.login.navigation.loginScreen
import com.sapuseven.untis.feature.login.navigation.navigateToLoginDataInput
import com.sapuseven.untis.feature.roomfinder.navigation.roomFinderRoute
import com.sapuseven.untis.feature.roomfinder.navigation.roomFinderScreen
import com.sapuseven.untis.feature.settings.navigation.settingsRoute
import com.sapuseven.untis.feature.settings.navigation.settingsScreen
import com.sapuseven.untis.feature.timetable.navigation.navigateToPeriodDetails
import com.sapuseven.untis.feature.timetable.navigation.navigateToTimetable
import com.sapuseven.untis.feature.timetable.navigation.navigateToUserDelete
import com.sapuseven.untis.feature.timetable.navigation.periodDetailsScreen
import com.sapuseven.untis.feature.timetable.navigation.timetableScreen
import com.sapuseven.untis.feature.timetable.navigation.userListScreen

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(
	modifier: Modifier = Modifier,
	navController: NavHostController = rememberNavController(),
	startDestination: Any,
	periodTransition: PeriodTransition = PeriodTransition.TRANSITION_SHEET,
) {
	val currentPeriodTransition by rememberUpdatedState(periodTransition)
	SharedTransitionLayout {
		NavHost(
			modifier = modifier,
			navController = navController,
			startDestination = startDestination,
			enterTransition = {
				fadeIn(tween(250)) + slideInHorizontally { it / 2 }
			},
			exitTransition = {
				fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
			},
			popEnterTransition = {
				fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
			},
			popExitTransition = {
				fadeOut(tween(200)) + slideOutHorizontally { it / 2 }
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
