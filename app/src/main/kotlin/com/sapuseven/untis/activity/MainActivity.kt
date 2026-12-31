package com.sapuseven.untis.activity

import android.content.Intent
import com.sapuseven.untis.core.ui.mega.withReducedEffects
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.sapuseven.untis.core.ui.report.ErrorReport
import com.sapuseven.untis.core.ui.report.ErrorReportDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sapuseven.untis.core.ui.theme.AppTheme
import com.sapuseven.untis.feature.login.navigation.LoginRoute
import com.sapuseven.untis.feature.timetable.navigation.TimetableBaseRoute
import com.sapuseven.untis.ui.MainApp
import com.sapuseven.untis.util.isSystemInDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
	@javax.inject.Inject
	lateinit var changeWatchController: com.sapuseven.untis.core.domain.changes.ChangeWatchController

	@javax.inject.Inject
	lateinit var homeworkReminderController: com.sapuseven.untis.core.domain.homework.HomeworkReminderController

	@javax.inject.Inject
	lateinit var teacherLatenessPrompts: com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController

	@javax.inject.Inject
	lateinit var newContentController: com.sapuseven.untis.core.domain.newcontent.NewContentController

	@javax.inject.Inject
	lateinit var userSettingsDataSource: com.sapuseven.untis.core.datastore.UserSettingsDataSource

	@javax.inject.Inject
	lateinit var globalSettings: com.sapuseven.untis.core.datastore.GlobalSettingsDataSource

	@javax.inject.Inject
	lateinit var modelDownloader: com.sapuseven.untis.core.ai.ModelDownloader

	private val viewModel: MainActivityViewModel by viewModels()

	// MEGA Untis: Sprachwechsel ohne Neustart der Activity (kein schwarzer Bildschirm) –
	// die Oberfläche übernimmt die neuen Texte direkt
	override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
		super.onConfigurationChanged(newConfig)
		androidx.core.os.ConfigurationCompat.getLocales(newConfig)[0]?.let { java.util.Locale.setDefault(it) }
	}

	// MEGA Untis: gewählte App-Sprache (Android 12 und älter)
	override fun attachBaseContext(newBase: android.content.Context) {
		super.attachBaseContext(com.sapuseven.untis.core.ui.utils.AppLanguage.wrap(newBase))
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		val splashScreen = installSplashScreen()
		super.onCreate(savedInstanceState)
		// Echtzeit-Modus (Änderungs-Benachrichtigungen) wieder starten, falls das System ihn beendet hat
		changeWatchController.refresh()
		// Hausaufgaben-Erinnerungen neu planen
		homeworkReminderController.refresh()
		// Nachfragen „Ist die Lehrkraft schon da?“ neu planen
		teacherLatenessPrompts.refresh()
		// Update-Suche: nur stabile Versionen, außer „Test-Versionen anbieten“ ist eingeschaltet
		lifecycleScope.launch {
			globalSettings.getSettings().collect {
				com.sapuseven.untis.core.ui.update.AppUpdater.includeTestVersions = it.updateTestVersions
			}
		}
		// Meldungen bei neuen Nachrichten/Hausaufgaben/Prüfungen planen
		newContentController.refresh()

		// We keep this as a mutable state, so that we can track changes inside the composition.
		// This allows us to react to dark/light mode changes.
		var themeSettings by mutableStateOf(
			ThemeSettings(
				darkTheme = resources.configuration.isSystemInDarkTheme,
				darkThemeOled = MainActivityUiState.Loading.shouldUseDarkThemeOled,
				themeColor = MainActivityUiState.Loading.customThemeColor,
			),
		)

		lifecycleScope.launch {
			lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
				combine(
					isSystemInDarkTheme(),
					viewModel.uiState,
				) { systemDark, uiState ->
					ThemeSettings(
						darkTheme = uiState.shouldUseDarkTheme(systemDark),
						darkThemeOled = uiState.shouldUseDarkThemeOled,
						themeColor = uiState.customThemeColor,
					)
				}
					.onEach { themeSettings = it }
					.map { it.darkTheme }
					.distinctUntilChanged()
					.collect { darkTheme ->
						// Turn off the decor fitting system windows, which allows us to handle insets,
						// including IME animations, and go edge-to-edge.
						// This is the same parameters as the default enableEdgeToEdge call, but we manually
						// resolve whether to show dark theme using uiState, since it can be different
						// from the configuration's dark theme value based on the user preference.
						enableEdgeToEdge(
							statusBarStyle = SystemBarStyle.auto(
								lightScrim = android.graphics.Color.TRANSPARENT,
								darkScrim = android.graphics.Color.TRANSPARENT,
							) { darkTheme },
							navigationBarStyle = SystemBarStyle.auto(
								lightScrim = lightScrim,
								darkScrim = darkScrim,
							) { darkTheme },
						)
					}
			}
		}

		// Keep the splash screen on-screen until the UI state is loaded. This condition is
		// evaluated each time the app needs to be redrawn so it should be fast to avoid blocking
		// the UI.
		splashScreen.setKeepOnScreenCondition { viewModel.uiState.value.shouldKeepSplashScreen() }

		// Handle deep link (login data) BEFORE you setContent
		//handleIntent(intent)

		setContent {
			val uiState by viewModel.uiState.collectAsStateWithLifecycle()

			if (!uiState.shouldKeepSplashScreen()) {
				val startDestination = when (uiState) {
					is MainActivityUiState.Success -> TimetableBaseRoute
					else -> LoginRoute
				}

				// could wrap this in CompositionLocalProvider and provide dependencies injected at the top
				// MEGA Untis: im Energiesparmodus weniger Effekte (abschaltbar unter Glas-Optik)
				val reducedEffects = com.sapuseven.untis.core.ui.mega.rememberMegaReducedEffects(
					(uiState as? MainActivityUiState.Success)?.userSettings
				)

				val season = com.sapuseven.untis.core.ui.mega.rememberMegaSeason(
					(uiState as? MainActivityUiState.Success)?.userSettings?.megaSeasonal ?: true
				)

				AppTheme(
					darkTheme = themeSettings.darkTheme,
					darkThemeOled = themeSettings.darkThemeOled,
					themeColor = themeSettings.themeColor,
					neutralSurfaces = com.sapuseven.untis.core.ui.mega.liquidEverywhereOn((uiState as? MainActivityUiState.Success)?.userSettings),
				) {
					androidx.compose.runtime.CompositionLocalProvider(com.sapuseven.untis.core.ui.mega.LocalMegaSeason provides season) {
					MainApp(
						startDestination = startDestination,
						periodTransition = (uiState as? MainActivityUiState.Success)?.userSettings?.periodDetailsTransition
							?.takeIf { it != com.sapuseven.untis.core.datastore.model.PeriodTransition.UNRECOGNIZED }
							?: com.sapuseven.untis.core.datastore.model.PeriodTransition.TRANSITION_SHEET,
						megaDesign = com.sapuseven.untis.core.ui.mega.megaDesignOf((uiState as? MainActivityUiState.Success)?.userSettings)
							.withReducedEffects(reducedEffects),
					)
					}
					// MEGA Untis: Festtags-Optik über der ganzen App (nur an den Festtagen oder als Vorschau)
					com.sapuseven.untis.core.ui.mega.MegaSeasonOverlay(season = season, reduced = reducedEffects)

					// Nach einem Absturz: Fehlerbericht anbieten (abschaltbar in den Einstellungen)
					val reportingEnabled by remember { globalSettings.getSettings().map { it.errorReportingEnable } }
						.collectAsStateWithLifecycle(initialValue = false)
					var pendingCrash by remember { mutableStateOf(ErrorReport.pendingCrash(this@MainActivity) != null) }
					if (pendingCrash && reportingEnabled) {
						ErrorReportDialog(afterCrash = true, onDismiss = { pendingCrash = false })
					}

					// MEGA Untis: Einführung beim ersten Start (nach der Anmeldung)
					val successState = uiState as? MainActivityUiState.Success
					var onboarding by remember { mutableStateOf(com.sapuseven.untis.core.ui.onboarding.Onboarding.pending(this@MainActivity)) }
					val enableNews = {
						lifecycleScope.launch {
							userSettingsDataSource.updateSettings {
								newContentMessages = true
								newContentHomework = true
								newContentExams = true
							}
							newContentController.refresh()
						}
						Unit
					}
					val notificationPermission = androidx.activity.compose.rememberLauncherForActivityResult(
						androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
					) { granted -> if (granted) enableNews() }
					if (onboarding && successState != null) {
						androidx.compose.runtime.CompositionLocalProvider(
							com.sapuseven.untis.core.ui.mega.LocalMegaDesign provides com.sapuseven.untis.core.ui.mega.megaDesignOf(successState.userSettings).withReducedEffects(reducedEffects)
						) {
							com.sapuseven.untis.core.ui.onboarding.OnboardingDialog(
								onDismiss = {
									com.sapuseven.untis.core.ui.onboarding.Onboarding.markDone(this@MainActivity)
									onboarding = false
								},
								onEnableNews = {
									if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
										androidx.core.content.ContextCompat.checkSelfPermission(
											this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS
										) != android.content.pm.PackageManager.PERMISSION_GRANTED
									) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
									else enableNews()
								},
								newsEnabled = successState.userSettings.let { it.newContentMessages && it.newContentHomework && it.newContentExams },
							)
						}
					}
					val onboardingVisible = onboarding && successState != null

					// MEGA Untis: nach einem Update einmal je Profil: Liquid Glass testen oder altes Design behalten?
					val freshInstall = remember { com.sapuseven.untis.core.ui.design.DesignChoice.freshInstall(this@MainActivity) }
					val designSettings = successState?.userSettings
					// Wer Liquid Glass schon eingeschaltet hat, wird auch nach dem Ausschalten nicht mehr gefragt
					val alreadyLiquid = designSettings != null && designSettings.megaLiquidEverywhere && !designSettings.megaDesignAsked
					androidx.compose.runtime.LaunchedEffect(alreadyLiquid) {
						if (alreadyLiquid) userSettingsDataSource.updateSettings { megaDesignAsked = true }
					}
					// Liquid-Glass-Leiste bei allen einmal einschalten; ausschalten geht nur in den Einstellungen
					val switchOnBar = designSettings != null && com.sapuseven.untis.core.ui.design.DesignChoice.needsLiquidBar(designSettings)
					androidx.compose.runtime.LaunchedEffect(switchOnBar, designSettings?.megaDesignBefore) {
						if (switchOnBar) userSettingsDataSource.updateSettings { com.sapuseven.untis.core.ui.design.DesignChoice.switchOnLiquidBar(this) }
					}
					val designChoiceVisible = designSettings != null && !freshInstall && !onboardingVisible &&
						(!pendingCrash || !reportingEnabled) && com.sapuseven.untis.core.ui.design.DesignChoice.pending(designSettings)
					// Andere Fenster warten, damit sie nicht kurz vor der Design-Auswahl aufblitzen
					val designFirst = designChoiceVisible || switchOnBar
					if (designChoiceVisible && designSettings != null) {
						val choose: ((com.sapuseven.untis.core.datastore.model.UserSettings) -> com.sapuseven.untis.core.datastore.model.UserSettings) -> Unit = { transform ->
							lifecycleScope.launch {
								userSettingsDataSource.updateSettings {
									val chosen = transform(build())
									clear()
									mergeFrom(chosen)
								}
							}
						}
						com.sapuseven.untis.core.ui.design.DesignChoiceDialog(
							settings = designSettings,
							settingsPath = com.sapuseven.untis.feature.settings.fragments.glassSettingsPath(),
							onChoose = choose,
							// Zurück-Taste: nichts Neues aufdrängen
							onDismiss = { choose { com.sapuseven.untis.core.ui.design.DesignChoice.old(it) } },
						)
					}

					// MEGA Untis: nach einem Update einmal „Was ist neu?“ mit allen Versionen seit der zuletzt gesehenen
					var whatsNew by remember {
						mutableStateOf(com.sapuseven.untis.core.ui.changelog.Changelog.pendingAfterUpdate(this@MainActivity))
					}
					if (whatsNew.isNotEmpty() && (!pendingCrash || !reportingEnabled) && !onboardingVisible && !designFirst) {
						com.sapuseven.untis.core.ui.changelog.WhatsNewDialog(
							entries = whatsNew,
							afterUpdate = true,
							onDismiss = {
								com.sapuseven.untis.core.ui.changelog.Changelog.markSeen(this@MainActivity)
								whatsNew = emptyList()
							}
						)
					}

					// MEGA Untis: beim Start höchstens einmal am Tag nach Updates suchen (abschaltbar)
					var update by remember { mutableStateOf<com.sapuseven.untis.core.ui.update.UpdateInfo?>(null) }
					androidx.compose.runtime.LaunchedEffect(Unit) {
						update = checkForUpdateOnStart()
					}
					update?.let { info ->
						if ((!pendingCrash || !reportingEnabled) && whatsNew.isEmpty() && !onboardingVisible && !designFirst) {
							com.sapuseven.untis.core.ui.update.AppUpdateDialog(
								info = info,
								onDismiss = { update = null },
								onSkip = { skipped -> lifecycleScope.launch { globalSettings.updateSettings { updateSkippedTag = skipped.tag } } },
							)
						}
					}

					// MEGA Untis: einmaliger Hinweis auf die KI-Funktionen (nicht direkt nach der Einführung,
					// nach „Nein danke“ nie wieder; nur auf Geräten, die die KI ausführen können)
					val aiHintState by remember { globalSettings.getSettings().map { if (it.aiEnabled) 2 else it.aiHint } }
						.collectAsStateWithLifecycle(initialValue = -1)
					val onboardingThisStart = remember { com.sapuseven.untis.core.ui.onboarding.Onboarding.pending(this@MainActivity) }
					if (aiHintState == 0 && successState != null && !onboardingThisStart && !onboardingVisible && !designFirst &&
						whatsNew.isEmpty() && update == null && (!pendingCrash || !reportingEnabled) &&
						com.sapuseven.untis.core.ai.AiSupport.isSupported
					) {
						com.sapuseven.untis.core.ui.ai.AiHintDialog(
							onEnable = {
								lifecycleScope.launch {
									globalSettings.updateSettings {
										aiHint = 2
										aiEnabled = true
										aiTeams = true
									}
									modelDownloader.download(com.sapuseven.untis.core.ai.AiModel.TEAMS_EMBEDDING)
								}
							},
							onDecline = { lifecycleScope.launch { globalSettings.updateSettings { aiHint = 1 } } }
						)
					}
				}
			}

			/*// ViewModel (or other injector) that exposes current userState + settings
			val viewModel: MainActivityViewModel = hiltViewModel()
			val userState by viewModel.userState.collectAsState()
			val currentIntentData by viewModel.pendingIntentData.collectAsState()

			// If there was a “loginData” in the Intent, navigate once:
			LaunchedEffect(currentIntentData) {
				currentIntentData?.let { dataString ->
					// send this into your NavController or AppNavigator
					viewModel.consumeIntentData()
					//TODO viewModel.appNavigator.navigate(AppRoutes.LoginDataInput(autoLoginData = dataString))
				}
			}

			MainAppContent(
				userState = userState,
				globalSettings = globalSettings,
				settingsFlow = viewModel.userSettingsFlow,
				navigator = viewModel.appNavigator
			)*/
		}
	}


	private suspend fun checkForUpdateOnStart(): com.sapuseven.untis.core.ui.update.UpdateInfo? {
		val updater = com.sapuseven.untis.core.ui.update.AppUpdater
		if (!updater.enabled) return null
		val settings = runCatching { globalSettings.getSettings().first() }.getOrNull() ?: return null
		if (!settings.updateCheckEnable) return null
		val now = System.currentTimeMillis()
		if (now - settings.updateCheckLast in 0 until updater.CHECK_INTERVAL_MILLIS) return null
		return runCatching { updater.check(this) }
			.onSuccess { globalSettings.updateSettings { updateCheckLast = now } }
			.getOrNull()
			?.takeIf { it.tag != settings.updateSkippedTag }
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		handleIntent(intent)
	}

	private fun handleIntent(intent: Intent) {
		when {
			Intent.ACTION_VIEW == intent.action && intent.data?.host == "setschool" -> {
				//TODO appNavigator.navigate(AppRoutes.LoginDataInput(autoLoginData = intent.data.toString()))
			}
		}
	}
}

/**
 * The default light scrim, as defined by androidx and the platform:
 * https://cs.android.com/androidx/platform/frameworks/support/+/androidx-main:activity/activity/src/main/java/androidx/activity/EdgeToEdge.kt;l=35-38;drc=27e7d52e8604a080133e8b842db10c89b4482598
 */
private val lightScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)

/**
 * The default dark scrim, as defined by androidx and the platform:
 * https://cs.android.com/androidx/platform/frameworks/support/+/androidx-main:activity/activity/src/main/java/androidx/activity/EdgeToEdge.kt;l=40-44;drc=27e7d52e8604a080133e8b842db10c89b4482598
 */
private val darkScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * Class for the system theme settings.
 * This wrapping class allows us to combine all the changes and prevent unnecessary recompositions.
 */
data class ThemeSettings(
	val darkTheme: Boolean,
	val darkThemeOled: Boolean,
	val themeColor: Color? = null,
)
