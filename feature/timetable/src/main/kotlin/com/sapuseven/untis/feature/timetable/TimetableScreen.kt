package com.sapuseven.untis.feature.timetable

import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalContext
import com.sapuseven.untis.feature.timetable.mega.chooseGlance
import com.sapuseven.untis.feature.timetable.mega.GLANCE_WEEKS
import com.sapuseven.untis.feature.timetable.mega.GlanceMemory
import com.sapuseven.untis.core.ui.mega.liquidTouch
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.megaSeasonHat
import com.sapuseven.untis.core.ui.mega.megaSeasonGarland
import com.sapuseven.untis.core.ui.mega.MegaGlassDefaults
import com.sapuseven.untis.core.ui.mega.megaGlassEverywhere
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import com.sapuseven.untis.core.ui.mega.megaGlassBar
import com.sapuseven.untis.feature.timetable.weekview.demoHighlightTime
import com.sapuseven.untis.feature.timetable.weekview.LocalHighlightBadges
import com.sapuseven.untis.feature.timetable.mega.nextHolidays
import com.sapuseven.untis.feature.timetable.mega.holidayCountdownText
import com.sapuseven.untis.feature.timetable.mega.seasonGreeting
import com.sapuseven.untis.feature.timetable.mega.schoolOverToday
import com.sapuseven.untis.feature.timetable.mega.computeLessonGlance
import com.sapuseven.untis.feature.timetable.mega.MegaLessonGlance
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.animateContentSize
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.pressScale
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import com.sapuseven.untis.core.ui.mega.LocalMegaBarState
import com.sapuseven.untis.feature.timetable.details.PeriodDetailsOverlay
import com.sapuseven.untis.feature.timetable.details.PeriodDetailsRequest
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.navigation.FeatureRoute
import com.sapuseven.untis.core.domain.navigation.FeatureRouteItem
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.common.UserSelectorAction
import com.sapuseven.untis.core.ui.functional.None
import com.sapuseven.untis.core.ui.functional.bottomInsets
import com.sapuseven.untis.core.ui.functional.insetsPaddingValues
import com.sapuseven.untis.feature.timetable.weekview.WeekView
import com.sapuseven.untis.feature.timetable.weekview.LessonHighlightMode
import com.sapuseven.untis.feature.timetable.weekview.WeekViewStyle
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun TimetableScreen(
	viewModel: TimetableViewModel = hiltViewModel(),
	featureRoutes: @Composable FeatureRoute.() -> List<FeatureRouteItem>,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	onNavigate: (Any) -> Unit,
	onUserListClick: () -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	onPeriodDetails: (id: Long, type: ElementType, timetablePage: Int, periodIds: List<Long>, initialPeriod: Int) -> Unit,
	tabOverlay: @Composable () -> Unit = {},
) {
	val scope = rememberCoroutineScope()
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val megaDesign = LocalMegaDesign.current
	var todayRequest by remember { mutableIntStateOf(0) }
	val context = LocalContext.current
	val ownTimetable = viewModel.elementId == null
	val rememberedGlance = remember(ownTimetable) { if (ownTimetable) GlanceMemory.read(context) else null }

	// Stunden-Details als Ebene über dem Stundenplan (der Plan bleibt darunter bestehen)
	var detailsRequest by remember { mutableStateOf<PeriodDetailsRequest?>(null) }
	val megaBarState = LocalMegaBarState.current
	val detailsOpen = detailsRequest != null
	LaunchedEffect(detailsOpen) { megaBarState.overlayOpen = detailsOpen }

	// Unten erneut auf „Stundenplan“ getippt: zur aktuellen Woche (nicht beim bloßen Zurückkommen auf diese Seite)
	val reselected = megaBarState.timetableReselected
	var handledReselect by remember { mutableIntStateOf(reselected) }
	LaunchedEffect(reselected) {
		if (reselected != handledReselect) {
			handledReselect = reselected
			todayRequest++
		}
	}
	DisposableEffect(Unit) { onDispose { megaBarState.overlayOpen = false } }

	Box(Modifier.fillMaxSize()) {
		Scaffold(
			// MEGA Untis: „Glas-Optik überall“ – Farbverlauf hinter dem Stundenplan
			modifier = Modifier.megaBackdrop(),
			containerColor = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
			topBar = {
				run {
					val zone = TimeZone.currentSystemDefault()
					val nowLocal = uiState.currentTime.toLocalDateTime(zone)
					// Kästchen „Jetzt“/„Nächste“ (im Testmodus mit der simulierten Uhrzeit)
					val showGlance = uiState.highlightCurrent && uiState.highlightStyle != 2
					val events = uiState.pagerState.events
					val glance = remember(events, nowLocal, showGlance, uiState.highlightDemo, uiState.user?.id) {
						if (!showGlance) null
						else {
							val glanceNow = if (uiState.highlightDemo)
								demoHighlightTime(events.values.flatten(), nowLocal) ?: nowLocal else nowLocal
							val live = computeLessonGlance(events, glanceNow)
							// Beim Öffnen der App: gemerkte Stunden zeigen, bis der Plan geladen ist
							val remembered = rememberedGlance
								?.takeIf { !uiState.highlightDemo && (uiState.user == null || uiState.user?.id == it.userId) }
								?.glanceAt(glanceNow)
							chooseGlance(live, events.keys, remembered)?.let { it to glanceNow }
						}
					}
					// Nächste Stunden für das nächste Öffnen merken, wenn alles geladen ist
					val scheme = MaterialTheme.colorScheme
					LaunchedEffect(events, uiState.user?.id, showGlance, scheme) {
						val userId = uiState.user?.id ?: return@LaunchedEffect
						if (!ownTimetable) return@LaunchedEffect
						delay(1500)
						if (showGlance && !(0..GLANCE_WEEKS).all { it in events.keys }) return@LaunchedEffect
						withContext(Dispatchers.IO) {
							GlanceMemory.write(
								context,
								if (showGlance) GlanceMemory.of(userId, events.filterKeys { it in 0..GLANCE_WEEKS }, nowLocal, scheme) else null
							)
						}
					}
					val holiday = remember(uiState.holidays, nowLocal.date, uiState.holidayCountdown) {
						if (uiState.holidayCountdown) nextHolidays(uiState.holidays, nowLocal.date) else null
					}
					MegaTimetableTopBar(
						// Ist der Unterricht heute vorbei, zählt der heutige Tag nicht mehr mit (echte Uhrzeit, nicht Testmodus)
						// MEGA Untis: an den Festtagen ein Gruß statt des Ferien-Countdowns
						holidayText = seasonGreeting(com.sapuseven.untis.core.ui.mega.LocalMegaSeason.current, nowLocal)
							?: holiday?.let {
								holidayCountdownText(it, nowLocal.date, uiState.holidays, todayOver = schoolOverToday(events, nowLocal))
							},
						glance = glance?.let { (g, glanceNow) ->
							{
								MegaLessonGlance(
									glance = g,
									now = glanceNow,
									onClick = { item ->
										item.event.data?.let { period ->
											com.sapuseven.untis.feature.timetable.details.PeriodDetailsSeed.putPeriods(listOf(period))
											uiState.currentElement?.let { element ->
												detailsRequest = PeriodDetailsRequest(
													id = element.id,
													type = element.type,
													page = item.page,
													periodIds = listOf(period.id),
													initialPeriod = 0
												)
											}
										}
									}
								)
							}
						},
						name = uiState.title,
						weekStart = remember(uiState.currentPage) {
							viewModel.weekLogicService.currentWeekStartDate().plusWeeks(uiState.currentPage.toLong())
						},
						refreshed = formatTimeDiff(uiState.pagerState.lastRefresh[uiState.currentPage]?.let {
							uiState.currentTime.epochSeconds - it.epochSeconds
						}),
						showToday = uiState.currentPage != 0,
						onToday = { todayRequest++ },
					) {
						Box(Modifier.megaSeasonHat()) {
						UserSelectorAction(
							users = uiState.userList,
							currentSelection = uiState.user,
							showProfileActions = true,
							onSelectionChange = {
								viewModel.switchUser(it)
							},
							onActionEdit = {
								viewModel.editUsers()
								onUserListClick()
							}
						)
						}
					}
				}
			},
			contentWindowInsets = WindowInsets.None
		) { innerPadding ->
			/*AnimatedVisibility(ready,
				enter = fadeIn(tween()),
				exit = fadeOut(tween())
			) {*/
			Box(
				modifier = Modifier
					.fillMaxSize()
					.padding(innerPadding)
			) {
				val insets = insetsPaddingValues()
				// Platz unten: im neuen Design für die schwebende Leiste, sonst für „Zuletzt aktualisiert“
				val navBarHeight = remember(megaDesign) {
					insets.calculateBottomPadding() + megaDesign.bottomBarSpace + 8.dp
				}

				/*FeedbackDialog(
					visible = viewModel.feedbackDialog,
					onDismiss = { viewModel.feedbackDialog = false }
				)*/

				val latestUiState by rememberUpdatedState(uiState)
				val onItemClick: (List<Period>, Int) -> Unit = remember {
					{ periods, initialPeriod ->
						// Stunden direkt an die Detailansicht übergeben (kein Nachladen beim Öffnen)
						com.sapuseven.untis.feature.timetable.details.PeriodDetailsSeed.putPeriods(periods)
						latestUiState.currentElement?.let { element ->
							detailsRequest = PeriodDetailsRequest(
								id = element.id,
								type = element.type,
								page = latestUiState.currentPage,
								periodIds = periods.map(Period::id),
								initialPeriod = initialPeriod
							)
						}
					}
				}

				WeekViewStyle(uiState.eventStyle) {
				// Schild „JETZT“ in der Stunde nur ohne Kästchen oben
				CompositionLocalProvider(
					LocalHighlightBadges provides (uiState.highlightStyle == 2)
				) {
					WeekView(
						events = uiState.pagerState.events,
						holidays = uiState.holidays,
						absences = uiState.absences,
						loading = if (uiState.pagerState.isLoading) true else null,
						weekLogicService = viewModel.weekLogicService,
						onPageChange = { pageOffset ->
							viewModel.onPageChanged(pageOffset)
						},
						onReload = { pageOffset ->
							viewModel.onPageReload(pageOffset)
						},
						// stabiler Klick-Handler: sonst würde jede Statusänderung alle Stunden neu aufbauen
						onItemClick = onItemClick,
						onZoom = { zoomLevel ->
							viewModel.onZoom(zoomLevel)
						},
						currentTime = uiState.currentTime.toLocalDateTime(TimeZone.currentSystemDefault()),
						highlightMode = when {
							!uiState.highlightCurrent -> LessonHighlightMode.OFF
							// „nur Kästchen oben“: im Plan nichts markieren
							uiState.highlightStyle == 1 -> LessonHighlightMode.OFF
							uiState.highlightDemo -> LessonHighlightMode.DEMO
							else -> LessonHighlightMode.ON
						},
						startTime = uiState.hourList.firstOrNull()?.startTime ?: LocalTime.fromSecondOfDay(0),
						endTime = uiState.hourList.lastOrNull()?.endTime ?: LocalTime.fromSecondOfDay(0),
						endTimeOffset = navBarHeight,
						modernStyle = true,
						scrollToTodayRequest = todayRequest,
						initialScale = uiState.zoomLevel,
						enableZoomGesture = uiState.zoomEnabled,
						fitToScreen = uiState.fitToScreen,
						autoTrimHours = uiState.autoTrimHours,
						hourHeight = /*state.weekViewPreferences.hourHeight ?:*/ 72.dp,
						hourList = uiState.hourList,
						dividerWidth = 4f,
						colorScheme = uiState.colorScheme,
						sharedTransitionScope = sharedTransitionScope,
						animatedVisibilityScope = animatedVisibilityScope,
						modifier = Modifier
							.fillMaxSize()
						//.disabled(disabled = needsPersonalTimetable)
					) { startPadding ->
						// MEGA Untis: Festtags-Girlande oben am Stundenplan, an jedem Tag befestigt
						Box(
							Modifier
								.fillMaxWidth()
								.height(0.dp)
								.megaSeasonGarland(lift = 6.dp) { width, dp ->
									val side = startPadding.value * dp
									val col = (width - side) / MEGA_WEEK_DAYS
									FloatArray(MEGA_WEEK_DAYS + 2) { i ->
										when (i) {
											0 -> 0f
											MEGA_WEEK_DAYS + 1 -> width
											else -> side + col * (i - 0.5f)
										}
									}
								}
						)
						// Feedback button
						IconButton(
							modifier = Modifier
								.align(Alignment.BottomEnd)
								.padding(end = 8.dp)
								.bottomInsets(),
							onClick = {
								//viewModel.showFeedback()
							}
						) {
							/*Icon(
								painter = painterResource(R.drawable.all_feedback),
								contentDescription = "Give feedback"
							)*/
						}

						// Custom personal timetable hint
						/*if (needsPersonalTimetable) {
							Column(
								verticalArrangement = Arrangement.Center,
								horizontalAlignment = Alignment.CenterHorizontally,
								modifier = Modifier
									.fillMaxSize()
							) {
								Text(
									text = stringResource(id = R.string.main_anonymous_login_info_text),
									textAlign = TextAlign.Center,
									modifier = Modifier
										.padding(horizontal = 32.dp)
								)

								MegaButton(
									onClick = viewModel.onAnonymousSettingsClick,
									modifier = Modifier
										.padding(top = 16.dp)
								) {
									Text(text = stringResource(id = R.string.main_go_to_settings))
								}
							}
						} else {*/
						//}
					}
				}
				}
			}
			//}
		}

	// Hausaufgaben, Prüfungen, Fehlzeiten und „Mehr“ liegen als Ebene über dem Plan,
	// damit der Plan beim Zurückwechseln nicht neu aufgebaut werden muss
	tabOverlay()

	PeriodDetailsOverlay(
		request = detailsRequest,
		sharedTransitionScope = sharedTransitionScope,
		onClose = { detailsRequest = null },
		onElementClick = onElementClick,
	)
	}

	// TODO: Implement a nicer animation (see https://m3.material.io/components/dialogs/guidelines#007536b9-76b1-474a-a152-2f340caaff6f)
	/*
	AnimatedVisibility(
		visible = viewModel.profileManagementDialog,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ProfileManagementDialog(
			userRepository = viewModel.userRepository,
			onEdit = {
				viewModel.editUser(it)
			},
			onDismiss = {
				viewModel.profileManagementDialog = false
			}
		)
	}*/
}

@Composable
private fun formatTimeDiff(s: Long?): String {
	val MINUTE = 60
	val HOUR = 60 * MINUTE
	val DAY = 24 * HOUR

	if (s == null) return stringResource(R.string.feature_timetable_last_refreshed_never)

	return when {
		s < MINUTE -> stringResource(R.string.feature_timetable_time_diff_just_now)
		s < HOUR -> pluralStringResource(
			R.plurals.feature_timetable_time_diff_minutes, (s / MINUTE).toInt(), s / MINUTE
		)

		s < DAY -> pluralStringResource(
			R.plurals.feature_timetable_time_diff_hours, (s / HOUR).toInt(), s / HOUR
		)

		else -> pluralStringResource(
			R.plurals.feature_timetable_time_diff_days, (s / DAY).toInt(), s / DAY
		)
	}
}

/**
 * Kompakte Kopfzeile im neuen Design (MEGA Untis): Name klein, darunter die angezeigte Woche,
 * Kalenderwoche und wann zuletzt aktualisiert wurde. Rechts „Heute“ (wenn eine andere Woche
 * offen ist) und das Profil.
 */
@Composable
private fun MegaTimetableTopBar(
	name: String,
	weekStart: java.time.LocalDate,
	refreshed: String,
	showToday: Boolean,
	onToday: () -> Unit,
	holidayText: String? = null,
	glance: (@Composable () -> Unit)? = null,
	userAction: @Composable () -> Unit,
) {
	val locale = (androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.getDefault())
	val dateFormat = remember(locale) {
		DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
	}
	val weekEnd = weekStart.plusDays(MEGA_WEEK_DAYS - 1L)
	val weekNumber = weekStart.get(WeekFields.of(locale).weekOfWeekBasedYear())

	Column(
		modifier = Modifier
			.fillMaxWidth()
			// mit „Glas-Optik überall“ Milchglas mit heller Unterkante über dem Farbverlauf
			.megaGlassBar(MaterialTheme.colorScheme.surfaceContainer)
			.statusBarsPadding()
			.animateContentSize()
	) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
	) {
		Column(Modifier.weight(1f)) {
			Text(
				text = name + " · " + stringResource(R.string.feature_timetable_mega_refreshed_short, refreshed),
				style = MaterialTheme.typography.labelMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			Text(
				text = "${dateFormat.format(weekStart)} – ${dateFormat.format(weekEnd)}",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			// Kalenderwoche und wie lange es noch bis zu den Ferien ist
			Text(
				text = stringResource(R.string.feature_timetable_mega_week_short, weekNumber) +
						(holidayText?.let { " · $it" } ?: ""),
				style = MaterialTheme.typography.labelSmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
		}

		AnimatedVisibility(
			visible = showToday,
			enter = fadeIn() + scaleIn(initialScale = 0.8f),
			exit = fadeOut() + scaleOut(targetScale = 0.8f)
		) {
			val interaction = remember { MutableInteractionSource() }
			Text(
				text = stringResource(R.string.feature_timetable_mega_today),
				style = MaterialTheme.typography.labelLarge,
				fontWeight = FontWeight.SemiBold,
				color = MaterialTheme.colorScheme.onPrimaryContainer,
				modifier = Modifier
					.padding(horizontal = 4.dp)
					.pressScale(interaction)
					.liquidTouch(CircleShape)
					.glassCard(CircleShape, selected = true, panel = true, flat = true)
					.clickable(interaction, ripple(), onClick = onToday)
					.padding(horizontal = 16.dp, vertical = 8.dp)
			)
		}

		userAction()
	}
	glance?.let {
		Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) { it() }
	}
	}
}

/** Angezeigte Tage pro Woche (wie im Stundenplan) */
private const val MEGA_WEEK_DAYS = 5
