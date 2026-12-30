package com.sapuseven.untis.feature.infocenter

import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import com.sapuseven.untis.core.ui.mega.pageBackdrop
import com.sapuseven.untis.core.ui.mega.MegaFloatingButton
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import com.sapuseven.untis.core.ui.mega.MegaDecorStyle
import com.sapuseven.untis.core.ui.mega.megaSeasonTopDecor
import androidx.compose.material3.MaterialTheme
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.sapuseven.untis.feature.infocenter.pages.messages.ComposeMessageScreen
import com.sapuseven.untis.feature.infocenter.pages.messages.ReplyTarget
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationEnter
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationExit
import com.sapuseven.untis.core.ui.common.NavigationBarInset
import com.sapuseven.untis.core.ui.functional.None
import com.sapuseven.untis.feature.infocenter.navigation.InfoCenterRoute
import com.sapuseven.untis.feature.infocenter.navigation.infoCenterPages
import com.sapuseven.untis.feature.infocenter.navigation.navigateToInfoCenterAbsences
import com.sapuseven.untis.feature.infocenter.navigation.navigateToInfoCenterEvents
import com.sapuseven.untis.feature.infocenter.navigation.navigateToInfoCenterMessages
import com.sapuseven.untis.feature.infocenter.navigation.navigateToInfoCenterOfficeHours

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoCenterScreen(
	viewModel: InfoCenterViewModel = hiltViewModel(),
	bottomNavController: NavHostController = rememberNavController(),
	onBackClick: () -> Unit,
) {
	var absenceFilterDialog by rememberSaveable { mutableStateOf(false) }
	// Neue Nachricht / Antwort (MEGA Untis)
	var composeOpen by rememberSaveable { mutableStateOf(false) }
	var replyTarget by remember { mutableStateOf<ReplyTarget?>(null) }
	var composeSession by rememberSaveable { mutableStateOf(0) }

	val currentRoute by bottomNavController.currentBackStackEntryAsState()

	val showAbsences by viewModel.shouldShowAbsences.collectAsState()
	val showOfficeHours by viewModel.shouldShowOfficeHours.collectAsState()

	fun <T : Any> isCurrentRoute(route: T) =
		currentRoute?.destination?.route == route::class.qualifiedName

	val backdrop = rememberPageBackdrop()
	MegaScaffold(
		// MEGA Untis: „Glas-Optik überall“ – Farbverlauf hinter der Seite
		modifier = Modifier.megaBackdrop(),
		backdrop = backdrop,
		containerColor = megaScreenColor(),
		contentColor = MaterialTheme.colorScheme.onBackground,
		topBar = {
			CenterAlignedTopAppBar(modifier = Modifier.megaSeasonTopDecor(MegaDecorStyle.BRANCHES), colors = megaTopBarColors(androidx.compose.material3.TopAppBarDefaults.centerAlignedTopAppBarColors()), title = {
				Text(stringResource(id = when {
					isCurrentRoute(InfoCenterRoute.Absences) -> R.string.feature_infocenter_page_absences
					isCurrentRoute(InfoCenterRoute.OfficeHours) -> R.string.feature_infocenter_page_officehours
					else -> R.string.feature_infocenter_page_messagesofday
				}))
			}, navigationIcon = {
				MegaBarIconButton(onClick = { onBackClick() }) {
					Icon(
						imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
						contentDescription = stringResource(id = com.sapuseven.untis.core.ui.R.string.all_back)
					)
				}
			}, actions = {
				if (isCurrentRoute(InfoCenterRoute.Absences)) {
					MegaBarIconButton(
						onClick = { absenceFilterDialog = true }) {
						Icon(
							painter = painterResource(id = R.drawable.feature_infocenter_filter),
							contentDescription = null
						)
					}
				}
			})
		},
		bottomBar = {
			// Prüfungen und Hausaufgaben haben jetzt eigene Einträge in der Seitenleiste.
			// Ohne Abwesenheiten/Sprechstunden bleibt nur "Nachrichten" – dann keine Leiste.
			if (showAbsences || showOfficeHours) NavigationBarInset {
				NavBarItem(
					icon = R.drawable.feature_infocenter_messages,
					iconActive = R.drawable.feature_infocenter_messages_active,
					label = R.string.feature_infocenter_page_messagesofday,
					isActive = isCurrentRoute(InfoCenterRoute.Messages),
					onClick = bottomNavController::navigateToInfoCenterMessages
				)

				if (showAbsences) {
					NavBarItem(
						icon = R.drawable.feature_infocenter_absences,
						iconActive = R.drawable.feature_infocenter_absences_active,
						label = R.string.feature_infocenter_page_absences,
						isActive = isCurrentRoute(InfoCenterRoute.Absences),
						onClick = bottomNavController::navigateToInfoCenterAbsences
					)
				}

				if (showOfficeHours) {
					NavBarItem(
						icon = R.drawable.feature_infocenter_officehours,
						iconActive = R.drawable.feature_infocenter_officehours_active,
						label = R.string.feature_infocenter_page_officehours,
						isActive = isCurrentRoute(InfoCenterRoute.OfficeHours),
						onClick = bottomNavController::navigateToInfoCenterOfficeHours
					)
				}
			}
		},
		floatingActionButton = {
			if (isCurrentRoute(InfoCenterRoute.Messages)) {
				val compose = {
					replyTarget = null
					composeSession++
					composeOpen = true
				}
				MegaFloatingButton(
					backdrop = backdrop,
					onClick = compose,
					modifier = Modifier.navigationBarsPadding(),
					fallback = {
						ExtendedFloatingActionButton(
							onClick = compose,
							icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
							text = { Text(stringResource(R.string.feature_infocenter_mega_compose_new)) },
							modifier = Modifier.navigationBarsPadding()
						)
					}
				) {
					Icon(Icons.Outlined.Edit, contentDescription = null)
					Text(stringResource(R.string.feature_infocenter_mega_compose_new))
				}
			}
		},
		contentWindowInsets = WindowInsets.None
	) { innerPadding ->
		NavHost(
			navController = bottomNavController,
			startDestination = InfoCenterRoute.Messages,
			modifier = Modifier.padding(innerPadding)
		) {
			infoCenterPages(onReply = {
				replyTarget = it
				composeSession++
				composeOpen = true
			})
		}

		/*Column(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize()
		) {
			Surface(
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f)
			) {
				NavHost(
					navController = bottomNavController, startDestination = InfoCenterRoute.Messages
				) {
					infoCenterNav()
				}
			}
		}*/
	}

	AnimatedVisibility(
		visible = composeOpen,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		// Eigenes ViewModel pro Öffnen, damit ein neues Fenster leer startet
		key(composeSession) {
			ComposeMessageScreen(
				reply = replyTarget,
				onClose = { composeOpen = false },
				viewModel = hiltViewModel(key = "compose-$composeSession")
			)
		}
	}

	AnimatedVisibility(
		visible = absenceFilterDialog,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		/*AbsenceFilterDialog(viewModel.userSettingsRepository) {
			absenceFilterDialog = false
		}*/
	}
}

@Composable
private fun RowScope.NavBarItem(
	@DrawableRes icon: Int,
	@DrawableRes iconActive: Int,
	@StringRes label: Int,
	isActive: Boolean,
	onClick: () -> Unit
) {
	NavigationBarItem(
		icon = {
			Icon(
				painterResource(
					id = if (isActive) iconActive else icon
				),
				contentDescription = null
			)
		},
		label = { Text(stringResource(label)) },
		selected = isActive,
		onClick = onClick
	)
}
