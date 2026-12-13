@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.sapuseven.untis.feature.timetable.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import com.sapuseven.untis.core.datastore.model.PeriodTransition
import com.sapuseven.untis.core.domain.navigation.FeatureRoute
import com.sapuseven.untis.core.domain.navigation.FeatureRouteItem
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.feature.timetable.TimetableScreen
import com.sapuseven.untis.feature.timetable.TimetableViewModel
import com.sapuseven.untis.feature.timetable.details.PeriodDetailsScreen
import com.sapuseven.untis.feature.timetable.details.PeriodDetailsViewModel
import com.sapuseven.untis.feature.timetable.user.UserDeleteDialog
import com.sapuseven.untis.feature.timetable.user.UserListDialogContent
import com.sapuseven.untis.feature.timetable.user.UserListViewModel
import kotlinx.serialization.Serializable
import kotlin.reflect.typeOf

@Serializable
data object TimetableBaseRoute

@Serializable
data class TimetableRoute(
	val id: Long? = null,
	val type: ElementType? = null,
) {
	private companion object
}

@Serializable
data class PeriodDetailsRoute(
	val id: Long,
	val type: ElementType,
	val page: Int,
	val periodIds: List<Long>,
	val initialPeriod: Int,
) {
	private companion object
}

@Serializable
data object UserListRoute

/** „Mehr“-Seite im neuen Design (MEGA Untis) */
@Serializable
data object MoreRoute

@Serializable
data class UserDeleteRoute(
	val id: Long
)

fun NavController.navigateToTimetable(
	elementId: Long? = null,
	elementType: ElementType? = null,
	navOptions: NavOptionsBuilder.() -> Unit = {}
) {
	navigate(route = TimetableRoute(elementId, elementType)) {
		popUpTo<TimetableRoute>() // When navigating to a timetable, only keep the last visited timetable
		navOptions()
	}
}

fun NavController.navigateToPeriodDetails(
	id: Long,
	type: ElementType,
	page: Int,
	periodIds: List<Long>,
	initialPeriod: Int
) {
	navigate(route = PeriodDetailsRoute(id, type, page, periodIds, initialPeriod))
}

fun NavController.navigateToUserList() {
	navigate(route = UserListRoute)
}

fun NavController.navigateToUserDelete(id: Long) {
	navigate(route = UserDeleteRoute(id))
}

fun NavGraphBuilder.timetableScreen(
	navController: NavHostController,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	onPeriodDetails: (id: Long, type: ElementType, timetablePage: Int, periodIds: List<Long>, initialPeriod: Int) -> Unit,
	sharedTransitionScope: SharedTransitionScope,
	featureRoutes: @Composable FeatureRoute.() -> List<FeatureRouteItem>,
	userListDestination: NavGraphBuilder.() -> Unit,
	periodDetailsDestination: NavGraphBuilder.() -> Unit,
	periodTransition: () -> PeriodTransition = { PeriodTransition.TRANSITION_SHEET },
	isTabSwitch: AnimatedContentTransitionScope<NavBackStackEntry>.() -> Boolean = { false },
	tabOverlay: @Composable () -> Unit = {},
	/** Energiesparmodus: kürzere Überblendung */
	reducedEffects: () -> Boolean = { false },
) {
	val fadeMillis = { if (reducedEffects()) REDUCED_FADE_MILLIS else 500 }
	navigation<TimetableBaseRoute>(startDestination = TimetableRoute()) {
		composable<TimetableRoute>(
			typeMap = mapOf(typeOf<ElementType>() to NavType.EnumType(ElementType::class.java)),
			enterTransition = {
				if (isTabSwitch()) fadeIn(tween(TAB_FADE_IN_MILLIS))
				else fadeIn(animationSpec = tween(fadeMillis()))
			},
			exitTransition = {
				if (targetState.destination.hasRoute(PeriodDetailsRoute::class))
					PeriodTransitions.timetableExit()
				else if (isTabSwitch())
					fadeOut(tween(TAB_FADE_OUT_MILLIS))
				else
					fadeOut(animationSpec = tween(fadeMillis()))
			},
			popEnterTransition = {
				if (initialState.destination.hasRoute(PeriodDetailsRoute::class))
					PeriodTransitions.timetablePopEnter()
				else if (isTabSwitch())
					fadeIn(tween(TAB_FADE_IN_MILLIS))
				else
					fadeIn(animationSpec = tween(fadeMillis()))
			},
			popExitTransition = {
				if (isTabSwitch()) fadeOut(tween(TAB_FADE_OUT_MILLIS))
				else fadeOut(animationSpec = tween(fadeMillis()))
			},
		) { entry ->
			val (id, type) = entry.toRoute<TimetableRoute>()
			val viewModel = hiltViewModel<TimetableViewModel, TimetableViewModel.Factory>(
				key = "timetable-$type-$id"
			) { it.create(id, type) }

			TimetableScreen(
				viewModel = viewModel,
				featureRoutes = featureRoutes,
				onNavigate = navController::navigate,
				onUserListClick = navController::navigateToUserList,
				onElementClick = onElementClick,
				onPeriodDetails = onPeriodDetails,
				sharedTransitionScope = sharedTransitionScope,
				animatedVisibilityScope = this,
				tabOverlay = tabOverlay,
			)
		}

		userListDestination()
		periodDetailsDestination()
	}
}

fun NavGraphBuilder.userListScreen(
	onBackClick: () -> Unit,
	onUserEdit: (Long?) -> Unit,
	onUserDelete: (Long) -> Unit,
) {
	composable<UserListRoute>(
		typeMap = mapOf(typeOf<ElementType>() to NavType.EnumType(ElementType::class.java)),
		enterTransition = {
			fadeIn(tween(250)) + slideInVertically { it / 2 }
		},
		exitTransition = {
			fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
		},
		popEnterTransition = {
			fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
		},
		popExitTransition = {
			fadeOut(tween(200)) + slideOutVertically { it / 2 }
		},
	) {
		UserListDialogContent(
			onBackClick = onBackClick,
			onUserEdit = onUserEdit,
			onUserDelete = onUserDelete,
		)
	}

	dialog<UserDeleteRoute> { backStackEntry ->
		val route = backStackEntry.toRoute<UserDeleteRoute>()
		val viewModel: UserListViewModel = hiltViewModel(backStackEntry)

		UserDeleteDialog(
			onConfirm = {
				viewModel.deleteUser(route.id)
				onBackClick()
			},
			onDismiss = {
				onBackClick()
			}
		)
	}
}

fun NavGraphBuilder.periodDetailsScreen(
	onBackClick: () -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	sharedTransitionScope: SharedTransitionScope,
	periodTransition: () -> PeriodTransition = { PeriodTransition.TRANSITION_SHEET },
) {
	composable<PeriodDetailsRoute>(
		typeMap = mapOf(typeOf<ElementType>() to NavType.EnumType(ElementType::class.java)),
		enterTransition = { PeriodTransitions.detailsEnter() },
		exitTransition  = { ExitTransition.None },
		popEnterTransition = { EnterTransition.None },
		popExitTransition  = { PeriodTransitions.detailsPopExit() }
	) { backStackEntry ->
		val route = backStackEntry.toRoute<PeriodDetailsRoute>()
		val viewModel = hiltViewModel<PeriodDetailsViewModel, PeriodDetailsViewModel.Factory>(
			key = "period-${route.type}-${route.id}-${route.page}-${route.periodIds.hashCode()}"
		) { factory ->
			factory.create(
				id = route.id,
				type = route.type,
				page = route.page,
				periodIds = route.periodIds,
				initialPeriod = route.initialPeriod
			)
		}

		PeriodDetailsScreen(
			viewModel = viewModel,
			sharedTransitionScope = sharedTransitionScope,
			animatedVisibilityScope = this,
			useSharedBounds = false,
			initialPeriodId = route.periodIds[route.initialPeriod],
			onBackClick = onBackClick,
			onElementClick = onElementClick
		)
	}
}

/** Wechsel zwischen den Knöpfen der schwebenden Leiste: kurzes Überblenden statt Schieben */
const val TAB_FADE_IN_MILLIS = 220
const val TAB_FADE_OUT_MILLIS = 120

/** Energiesparmodus: Seitenwechsel nur kurz überblenden */
const val REDUCED_FADE_MILLIS = 120

/** „Mehr“-Seite als Inhalt (für die Ebene über dem Stundenplan im neuen Design) */
@Composable
fun MegaMoreContent(
	routes: List<FeatureRouteItem>,
	onNavigate: (Any) -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	onUserListClick: () -> Unit,
) {
	com.sapuseven.untis.feature.timetable.more.MoreScreen(
		routes = routes,
		onNavigate = onNavigate,
		onElementClick = onElementClick,
		onUserListClick = onUserListClick,
	)
}

/** „Mehr“-Seite (neues Design): Profil, Favoriten, Stundenpläne der Schule und alle weiteren Seiten */
fun NavGraphBuilder.moreScreen(
	routes: @Composable FeatureRoute.() -> List<FeatureRouteItem>,
	onNavigate: (Any) -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	onUserListClick: () -> Unit,
) {
	composable<MoreRoute> {
		com.sapuseven.untis.feature.timetable.more.MoreScreen(
			routes = FeatureRoute.routes(),
			onNavigate = onNavigate,
			onElementClick = onElementClick,
			onUserListClick = onUserListClick,
		)
	}
}
