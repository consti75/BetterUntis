package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.feature.settings.search.searchTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.sapuseven.untis.core.ui.report.LogExport
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.ui.update.AppUpdateCheckDialog
import com.sapuseven.untis.core.ui.update.AppUpdater
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.model.GitHubApi.URL_GITHUB_PRIVACY_POLICY
import com.sapuseven.untis.feature.settings.model.GitHubApi.URL_GITHUB_REPOSITORY
import com.sapuseven.untis.feature.settings.model.GitHubApi.URL_GITHUB_UPSTREAM_REPOSITORY
import com.sapuseven.untis.feature.settings.navigation.SettingsRoute

private const val DEBUG_TAPS = 7

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsCategoryAbout(navController: NavController, viewModel: com.sapuseven.untis.feature.settings.SettingsViewModel) {
	val uriHandler = LocalUriHandler.current

	/*Preference(
		title = { Text(stringResource(R.string.app_name)) },
		summary = {
			Text(
				stringResource(
					R.string.feature_settings_preference_info_app_version_desc,
					BuildConfig.VERSION_NAME,
					BuildConfig.VERSION_CODE
				)
			)
		},
		onClick = {
			uriHandler.openUri("$URL_GITHUB_REPOSITORY/releases")
		},
		leadingContent = {
			Icon(
				painter = painterResource(R.drawable.settings_about_app_icon),
				contentDescription = null
			)
		}
	)*/

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_info_general)) {
		val context = LocalContext.current
		val versionName = remember {
			runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
		}
		var versionTaps by remember { mutableIntStateOf(0) }

		// Verstecktes Debug-Menü: 7× auf die App-Version tippen
		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_app_version)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_app_version),
			summary = { Text(versionName) },
			onClick = {
				versionTaps++
				when {
					versionTaps >= DEBUG_TAPS -> {
						versionTaps = 0
						navController.navigate(SettingsRoute.About.ApiDebug)
					}

					versionTaps >= DEBUG_TAPS - 3 -> Toast.makeText(
						context,
						context.getString(R.string.feature_settings_preference_info_debug_taps, DEBUG_TAPS - versionTaps),
						Toast.LENGTH_SHORT
					).show()
				}
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_about_library),
					contentDescription = null
				)
			}
		)

		// MEGA Untis: kompletter Versionsverlauf („Was ist neu?“), in der App eingebaut
		var showChangelog by remember { mutableStateOf(false) }
		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_changelog)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_changelog),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_changelog_desc)) },
			onClick = { showChangelog = true },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_info_changelog),
					contentDescription = null
				)
			}
		)
		if (showChangelog) {
			com.sapuseven.untis.core.ui.changelog.WhatsNewDialog(
				entries = remember { com.sapuseven.untis.core.ui.changelog.Changelog.between(null, versionName) },
				afterUpdate = false,
				onDismiss = { showChangelog = false }
			)
		}

		// MEGA Untis: Einführung vom ersten Start noch einmal ansehen
		var showOnboarding by remember { mutableStateOf(false) }
		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_onboarding)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_onboarding),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_onboarding_desc)) },
			onClick = { showOnboarding = true },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.feature_settings_info),
					contentDescription = null
				)
			}
		)
		if (showOnboarding) {
			val onboardingScope = androidx.compose.runtime.rememberCoroutineScope()
			val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
			com.sapuseven.untis.core.ui.onboarding.OnboardingDialog(
				onDismiss = { showOnboarding = false },
				onEnableNews = {
					onboardingScope.launch {
						viewModel.updateNewContent {
							newContentMessages = true
							newContentHomework = true
							newContentExams = true
						}
					}
				},
				newsEnabled = settings?.let { it.newContentMessages && it.newContentHomework && it.newContentExams } ?: false,
			)
		}

		// MEGA Untis: Updates aus den GitHub-Releases (nur in der selbst verteilten Version)
		if (AppUpdater.enabled) {
			var showUpdateCheck by remember { mutableStateOf(false) }
			Preference(
				title = { Text(stringResource(R.string.feature_settings_preference_info_update_check)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_update_check),
				summary = { Text(stringResource(R.string.feature_settings_preference_info_update_check_desc)) },
				onClick = { showUpdateCheck = true },
				leadingContent = {
					Icon(
						painter = painterResource(R.drawable.settings_info_update),
						contentDescription = null
					)
				}
			)

			SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_preference_info_update_auto)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_update_auto),
				summary = { Text(stringResource(R.string.feature_settings_preference_info_update_auto_desc)) },
				leadingContent = {
					Icon(
						painter = painterResource(R.drawable.settings_schedule),
						contentDescription = null
					)
				},
				settingsDataSource = viewModel.globalSettingsDataSource,
				value = { it.updateCheckEnable },
				onValueChange = { updateCheckEnable = it }
			)

			// MEGA Untis: Test-Versionen nur für Tester – Freunde bekommen nur stabile Versionen angeboten
			SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_preference_info_update_test)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_update_test),
				summary = { Text(stringResource(R.string.feature_settings_preference_info_update_test_desc)) },
				leadingContent = {
					Icon(
						painter = painterResource(R.drawable.settings_info_update),
						contentDescription = null
					)
				},
				settingsDataSource = viewModel.globalSettingsDataSource,
				value = { it.updateTestVersions },
				onValueChange = {
					updateTestVersions = it
					AppUpdater.includeTestVersions = it
				}
			)

			if (showUpdateCheck) {
				val scope = rememberCoroutineScope()
				AppUpdateCheckDialog(
					onDismiss = { showUpdateCheck = false },
					onSkip = { info -> scope.launch { viewModel.globalSettingsDataSource.updateSettings { updateSkippedTag = info.tag } } }
				)
			}
		}

		val externalSourceDialog = remember { mutableStateOf(false) }

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_github)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_github),
			summary = {
				Text(URL_GITHUB_REPOSITORY.removePrefix("https://github.com/"))
			},
			onClick = {
				uriHandler.openUri(URL_GITHUB_REPOSITORY)
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_info_github),
					contentDescription = null
				)
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_based_on)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_based_on),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_based_on_desc)) },
			onClick = {
				uriHandler.openUri(URL_GITHUB_UPSTREAM_REPOSITORY)
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_info_github),
					contentDescription = null
				)
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_license)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_license),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_license_desc)) },
			onClick = {
				uriHandler.openUri("$URL_GITHUB_REPOSITORY/blob/master/LICENSE")
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_info_github),
					contentDescription = null
				)
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_contributors)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_contributors),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_contributors_desc)) },
			onClick = {
				externalSourceDialog.value = true
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_about_contributor),
					contentDescription = null
				)
			}
		)

		if (externalSourceDialog.value) {
			MegaAlertDialog(
				onDismissRequest = {
					externalSourceDialog.value = false
				},
				confirmButton = {
					FlowRow(
						horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
						verticalArrangement = Arrangement.spacedBy(8.dp),
						modifier = Modifier
							.fillMaxWidth()
					) {
						MegaTextButton(
							prominent = false,
							onClick = {
								uriHandler.openUri(URL_GITHUB_PRIVACY_POLICY)
							}
						) {
							Text(text = stringResource(id = R.string.feature_settings_preference_info_privacy_policy))
						}

						Row(
							horizontalArrangement = Arrangement.spacedBy(8.dp)
						) {
							MegaTextButton(
								prominent = false,
								onClick = {
									externalSourceDialog.value = false
								}
							) {
								Text(text = stringResource(id = com.sapuseven.untis.core.ui.R.string.all_cancel))
							}

							MegaTextButton(
								onClick = {
									externalSourceDialog.value = false
									navController.navigate(SettingsRoute.About.Contributors)
								}
							) {
								Text(text = stringResource(id = com.sapuseven.untis.core.ui.R.string.all_ok))
							}
						}
					}
				},
				title = {
					Text(text = stringResource(id = R.string.feature_settings_preference_info_privacy))
				},
				text = {
					Text(stringResource(id = R.string.feature_settings_preference_info_privacy_desc))
				}
			)
		}

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_info_libraries)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_libraries),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_libraries_desc)) },
			onClick = { navController.navigate(SettingsRoute.About.Libraries) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_about_library),
					contentDescription = null
				)
			}
		)

		var showReport by remember { mutableStateOf(false) }
		Preference(
			title = { Text(stringResource(com.sapuseven.untis.core.ui.R.string.core_ui_report_entry)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_report_now_desc)) },
			onClick = { showReport = true },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.feature_settings_general_reports_breadcrumbs),
					contentDescription = null
				)
			}
		)
		if (showReport) com.sapuseven.untis.core.ui.report.ErrorReportDialog(afterCrash = false, onDismiss = { showReport = false })

		val scope = rememberCoroutineScope()
		var exportingLogs by remember { mutableStateOf(false) }
		val logsTitle = stringResource(R.string.feature_settings_preference_info_export_logs)
		Preference(
			title = { Text(logsTitle) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_info_export_logs),
			summary = { Text(stringResource(R.string.feature_settings_preference_info_export_logs_desc)) },
			onClick = {
				if (exportingLogs) return@Preference
				exportingLogs = true
				scope.launch {
					val ok = LogExport.share(context, logsTitle)
					exportingLogs = false
					if (!ok) Toast.makeText(
						context,
						context.getString(R.string.feature_settings_preference_info_export_logs_failed),
						Toast.LENGTH_SHORT
					).show()
				}
			},
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.feature_settings_general_reports),
					contentDescription = null
				)
			}
		)
	}
}
