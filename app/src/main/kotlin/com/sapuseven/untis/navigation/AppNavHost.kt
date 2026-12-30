package com.sapuseven.untis.navigation

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sapuseven.untis.core.ui.mega.scrollEdge
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.BarShrinkConnection
import com.sapuseven.untis.core.ui.mega.LocalAppBackdrop
import androidx.activity.compose.BackHandler
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.sapuseven.untis.feature.infocenter.AbsencesScreen
import com.sapuseven.untis.feature.infocenter.ExamsScreen
import com.sapuseven.untis.feature.infocenter.HomeworkScreen
import com.sapuseven.untis.feature.timetable.navigation.MegaMoreContent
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
import androidx.compose.runtime.setValue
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
import com.sapuseven.untis.core.ui.mega.liquidActive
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
import com.sapuseven.untis.feature.timetable.navigation.REDUCED_FADE_MILLIS
import com.sapuseven.untis.feature.timetable.navigation.TAB_FADE_OUT_MILLIS
import com.sapuseven.untis.feature.timetable.navigation.TimetableBaseRoute
import com.sapuseven.untis.feature.timetable.navigation.TimetableRoute
import com.sapuseven.untis.feature.timetable.navigation.moreScreen
import com.sapuseven.untis.feature.timetable.details.detailsLayoutEditorScreen
import com.sapuseven.untis.feature.timetable.navigation.navigateToPeriodDetails
import com.sapuseven.untis.feature.timetable.navigation.navigateToTimetable
import com.sapuseven.untis.feature.timetable.navigation.navigateToUserDelete
import com.sapuseven.untis.feature.timetable.navigation.navigateToUserList
import com.sapuseven.untis.feature.timetable.navigation.periodDetailsScreen
import com.sapuseven.untis.feature.timetable.navigation.timetableScreen
import com.sapuseven.untis.feature.timetable.navigation.userListScreen
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.unit.dp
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
	// Energiesparmodus: Seiten nur kurz überblenden statt schieben
	val currentReduced by rememberUpdatedState(megaDesign.reducedEffects)

	// Wechsel zwischen zwei Knöpfen der schwebenden Leiste: nur kurz überblenden
	val isTabSwitch: AnimatedContentTransitionScope<NavBackStackEntry>.() -> Boolean = remember {
		{
			initialState.destination.megaTab() != null &&
					targetState.destination.megaTab() != null
		}
	}

	val megaBarState = remember { MegaBarState() }
	val hazeState = rememberHazeState()
	// Liquid Glass in der ganzen App: Die Leiste macht beim Runterscrollen Platz
	val density = LocalDensity.current
	val shrinkOnScroll = remember(megaBarState, density) { BarShrinkConnection(megaBarState, with(density) { 28.dp.toPx() }) }
	shrinkOnScroll.enabled = megaDesign.liquidAll && megaDesign.liquid.shrink
	LaunchedEffect(shrinkOnScroll.enabled) { if (!shrinkOnScroll.enabled) megaBarState.shrunk = false }
	// Unschärfe 0 = aus (wie der Schalter „Glas-Unschärfe“)
	val blur = (megaDesign.glassBlur && megaDesign.glassBlurRadius > 0.dp) || megaDesign.liquidActive

	// Neues Design: Seite der Leiste, die gerade über dem Stundenplan liegt (null = Stundenplan selbst)
	val overlayTabState = rememberSaveable { mutableStateOf<MegaTab?>(null) }
	val overlayTab = overlayTabState.value
	LaunchedEffect(overlayTab) { megaBarState.pageOverlay = overlayTab != null }

	Box(modifier.fillMaxSize()) {
		CompositionLocalProvider(LocalMegaDesign provides megaDesign, LocalMegaBarState provides megaBarState, LocalAppBackdrop provides if (blur) hazeState else null) {
			SharedTransitionLayout(
				// Nur mit Glas-Unschärfe wird der Inhalt für die Leiste mitgezeichnet
				modifier = (if (blur) Modifier.hazeSource(hazeState) else Modifier).nestedScroll(shrinkOnScroll)
			) {
				NavHost(
					navController = navController,
					startDestination = startDestination,
					enterTransition = {
						if (isTabSwitch()) fadeIn(tween(TAB_FADE_IN_MILLIS))
						else if (currentReduced) fadeIn(tween(REDUCED_FADE_MILLIS))
						else fadeIn(tween(250)) + slideInHorizontally { it / 2 }
					},
					exitTransition = {
						if (isTabSwitch()) fadeOut(tween(TAB_FADE_OUT_MILLIS))
						else if (currentReduced) fadeOut(tween(REDUCED_FADE_MILLIS))
						else fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
					},
					popEnterTransition = {
						if (isTabSwitch()) fadeIn(tween(TAB_FADE_IN_MILLIS))
						else if (currentReduced) fadeIn(tween(REDUCED_FADE_MILLIS))
						else fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
					},
					popExitTransition = {
						if (isTabSwitch()) fadeOut(tween(TAB_FADE_OUT_MILLIS))
						else if (currentReduced) fadeOut(tween(REDUCED_FADE_MILLIS))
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
						reducedEffects = { currentReduced },
						tabOverlay = {
							MegaTabOverlay(
								tab = overlayTabState.value,
								onClose = { overlayTabState.value = null },
								more = {
									MegaMoreContent(
										routes = FeatureRoute.moreRoutes(),
										onNavigate = navController::navigate,
										onElementClick = { id, type ->
											overlayTabState.value = null
											val current = navController.currentBackStackEntry
												?.takeIf { it.destination.hasRoute<TimetableRoute>() }
												?.toRoute<TimetableRoute>()
											// gleicher Stundenplan wie darunter: nur die Ebene schließen
											if (current == null || current.id != id || current.type != type)
												navController.navigateToTimetable(id, type)
										},
										onUserListClick = navController::navigateToUserList,
									)
								}
							)
						},
					)

					moreScreen(
						// alles aus der Seitenleiste, was nicht unten in der Leiste steht
						routes = { moreRoutes() },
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
						navController = navController,
						onOpenDetailsLayout = { navController.navigate(com.sapuseven.untis.feature.timetable.details.DetailsLayoutEditorRoute) },
					)

					// MEGA Untis: Stunden-Details anordnen (Live-Vorschau)
					detailsLayoutEditorScreen(navController)
				}
			}
		}

		run {
			val backStackEntry by navController.currentBackStackEntryAsState()
			val destination = backStackEntry?.destination
			val currentTab = when {
				destination == null -> null
				destination.hasRoute<TimetableRoute>() -> overlayTab ?: MegaTab.TIMETABLE
				else -> destination.megaTab()
			}

			// Andere Seite: Leiste wieder in voller Größe
			LaunchedEffect(currentTab) { megaBarState.shrunk = false }

			AnimatedVisibility(
				visible = currentTab != null && !megaBarState.overlayOpen,
				enter = slideInVertically { it } + fadeIn(),
				exit = slideOutVertically { it } + fadeOut(),
				modifier = Modifier.align(Alignment.BottomCenter)
			) {
				CompositionLocalProvider(LocalGlassHaze provides if (blur) hazeState else null) {
					Box {
					if (megaDesign.liquidAll) Box(Modifier.matchParentSize().scrollEdge(hazeState, top = false))
					MegaBottomBar(
						shrunk = megaBarState.shrunk,
						showLabels = megaDesign.barLabels,
						currentTab = currentTab,
						onTabClick = { tab ->
							megaBarState.shrunk = false
							// „Mehr“ erneut angetippt, während „Mehr“ offen ist → zurück zur Hauptseite von „Mehr“
							if (tab == MegaTab.MORE && currentTab == MegaTab.MORE) megaBarState.moreReselected++
							// „Stundenplan“ erneut angetippt → zurück zur aktuellen Woche
							if (tab == MegaTab.TIMETABLE && currentTab == MegaTab.TIMETABLE) megaBarState.timetableReselected++
							navController.selectMegaTab(tab, backStackEntry, overlayTabState)
						}
					)
					}
				}
			}
		}
	}
}

@Composable
private fun MegaBottomBar(
	currentTab: MegaTab?,
	shrunk: Boolean,
	showLabels: Boolean,
	onTabClick: (MegaTab) -> Unit,
) {
	val homework = FeatureRoute.homeworkRoute()
	val exams = FeatureRoute.examsRoute()
	val absences = FeatureRoute.absencesRoute()

	MegaPillBar(
		shrunk = shrunk,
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
		),
		showLabels = showLabels
	)
}

/** Alles aus der Seitenleiste, was nicht unten in der Leiste steht */
@Composable
private fun FeatureRoute.moreRoutes() = listOf(
	roomFinderRoute(),
	messagesRoute(),
	settingsRoute(),
)

/**
 * Hausaufgaben, Prüfungen, Fehlzeiten und „Mehr“ als Ebene über dem Stundenplan: Der Plan bleibt
 * darunter bestehen und muss beim Zurückwechseln nicht neu aufgebaut werden – der Wechsel bleibt
 * dadurch weich. Die Daten bleiben ebenfalls geladen.
 *
 * MEGA Untis (Leistung): Eine einmal geöffnete Seite bleibt danach im Hintergrund bestehen und wird
 * beim nächsten Antippen nur noch eingeblendet, statt im ersten Bild der Animation komplett neu
 * aufgebaut zu werden (das war das Ruckeln beim Wechseln). Verdeckte Seiten werden weder vermessen
 * noch gezeichnet und reagieren nicht auf die Zurück-Taste. „Mehr“ wird kurz nach dem Start schon
 * still vorbereitet – es lädt nichts aus dem Internet.
 */
@Composable
private fun MegaTabOverlay(
	tab: MegaTab?,
	onClose: () -> Unit,
	more: @Composable () -> Unit,
) {
	BackHandler(enabled = tab != null, onBack = onClose)

	val visited = remember { mutableStateListOf<MegaTab>() }
	val target = tab?.takeIf { it != MegaTab.TIMETABLE }
	// Zum ersten Mal geöffnet: Der Aufbau der Seite hält kurz alles an. Darum gleitet erst die Linse in der
	// Leiste hinüber, und die alte Seite bleibt so lange stehen – so ruckelt nichts sichtbar.
	var page by remember { mutableStateOf(target) }
	if (target == null || target in visited) page = target
	else if (visited.isEmpty() && page == target) visited += target
	LaunchedEffect(target) {
		if (target != null && target !in visited) {
			delay(FIRST_OPEN_DELAY_MILLIS)
			visited += target
			page = target
		}
	}
	LaunchedEffect(Unit) {
		delay(PREWARM_DELAY_MILLIS)
		if (MegaTab.MORE !in visited) visited.add(0, MegaTab.MORE)
	}

	// Zurück-Taste für verdeckte Seiten: läuft ins Leere
	val lifecycleOwner = LocalLifecycleOwner.current
	val inertBack = remember(lifecycleOwner) {
		object : OnBackPressedDispatcherOwner {
			override val onBackPressedDispatcher = OnBackPressedDispatcher()
			override val lifecycle get() = lifecycleOwner.lifecycle
		}
	}
	val realBack = LocalOnBackPressedDispatcherOwner.current

	Box(Modifier.fillMaxSize()) {
		visited.forEach { item ->
			key(item) {
				val shown = item == page
				val transition = updateTransition(shown, label = "megaTab-$item")
				val alpha by transition.animateFloat(
					transitionSpec = {
						if (targetState) tween(TAB_FADE_IN_MILLIS, delayMillis = 30)
						else tween(if (page == null) TAB_FADE_IN_MILLIS else TAB_FADE_OUT_MILLIS)
					},
					label = "alpha"
				) { if (it) 1f else 0f }
				val scale by transition.animateFloat(
					transitionSpec = {
						if (targetState) tween(TAB_FADE_IN_MILLIS + 60, easing = FastOutSlowInEasing)
						else tween(TAB_FADE_IN_MILLIS)
					},
					label = "scale"
				) { if (it) 1f else if (page == null) 0.98f else 0.96f }
				val active = shown || transition.currentState || transition.isRunning

				CompositionLocalProvider(
					LocalOnBackPressedDispatcherOwner provides (if (shown) realBack ?: inertBack else inertBack)
				) {
					Box(
						Modifier
							.fillMaxSize()
							.then(
								if (active) Modifier.graphicsLayer {
									this.alpha = alpha
									scaleX = scale
									scaleY = scale
								}
								// verdeckt: nicht vermessen, nicht zeichnen – kostet nichts
								else Modifier.layout { _, constraints ->
									layout(constraints.maxWidth, constraints.maxHeight) {}
								}
							)
					) {
						when (item) {
							MegaTab.HOMEWORK -> HomeworkScreen(onBackClick = onClose)
							MegaTab.EXAMS -> ExamsScreen(onBackClick = onClose)
							MegaTab.ABSENCES -> AbsencesScreen(onBackClick = onClose)
							MegaTab.MORE -> more()
							MegaTab.TIMETABLE -> Unit
						}
					}
				}
			}
		}
	}
}

/** So lange nach dem Start wird „Mehr“ still vorbereitet (der Stundenplan hat Vorrang) */
private const val PREWARM_DELAY_MILLIS = 2_500L

/** So lange darf die Linse gleiten, bevor eine Seite zum ersten Mal aufgebaut wird */
private const val FIRST_OPEN_DELAY_MILLIS = 260L

/**
 * Wechselt zu einem Knopf der schwebenden Leiste. Liegt der Stundenplan oben, wird die Seite nur als
 * Ebene darübergelegt bzw. weggenommen. Sonst geht es erst zurück zum Stundenplan.
 */
private fun NavHostController.selectMegaTab(tab: MegaTab, entry: NavBackStackEntry?, overlayTab: MutableState<MegaTab?>) {
	val page = tab.takeIf { it != MegaTab.TIMETABLE }
	if (entry?.destination?.hasRoute<TimetableRoute>() != true) {
		if (!popBackStack<TimetableRoute>(inclusive = false)) navigateToTimetable()
		overlayTab.value = page
		return
	}
	when {
		page != null -> overlayTab.value = page
		overlayTab.value != null -> overlayTab.value = null
		entry.toRoute<TimetableRoute>().id != null -> {
			// Stundenplan einer Klasse/eines Lehrers offen: zurück zum eigenen
			navigate(TimetableRoute()) {
				popUpTo<TimetableBaseRoute>()
				launchSingleTop = true
			}
		}
	}
}
