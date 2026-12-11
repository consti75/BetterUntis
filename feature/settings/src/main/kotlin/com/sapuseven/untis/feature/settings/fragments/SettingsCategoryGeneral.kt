package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.feature.settings.search.searchTarget
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.utils.AppLanguage
import com.sapuseven.untis.core.ui.report.ErrorReportDialog
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.jvm.java

@SuppressLint("InlinedApi")
@Composable
fun SettingsCategoryGeneral(viewModel: SettingsViewModel) {
	/* PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_general_behaviour)) {
	// Not supported, not planned. May be reconsidered if there is demand for this feature.
	SwitchPreference(
		title = { Text(stringResource(R.string.feature_settings_preference_double_tap_to_exit)) },
		settingsDataSource = viewModel.repository,
		value = { it.exitConfirmation },
		onValueChange = { exitConfirmation = it }
	)

	// Not supported. May be reconsidered if there is demand for this feature.
	// Could be implemented by setting flingBehavior on the WeekView HorizontalPager
	SwitchPreference(
		title = { Text(stringResource(R.string.feature_settings_preference_flinging_enable)) },
		settingsDataSource = viewModel.repository,
		value = { it.flingEnable },
		onValueChange = { flingEnable = it }
	)*/

	/* Not supported yet
	PreferenceGroup(stringResource(R.string.feature_settings_preference_category_general_week_display)) {
		WeekRangePreference(
			title = { Text(stringResource(R.string.feature_settings_preference_week_custom_range)) },
			settingsDataSource = viewModel.repository,
			value = { it.weekCustomRangeList.toSet() },
			onValueChange = {
				clearWeekCustomRange()
				addAllWeekCustomRange(it)
			}
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_week_snap_to_days)) },
			summary = { Text(stringResource(R.string.feature_settings_preference_week_snap_to_days_summary)) },
			settingsDataSource = viewModel.repository,
			value = { it.weekSnapToDays },
			onValueChange = { weekSnapToDays = it }
		)

		SliderPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_week_display_length)) },
			summary = { Text(stringResource(R.string.feature_settings_preference_week_display_length_summary)) },
			valueRange = 0f..7f,
			steps = 6,
			enabledCondition = { it.weekSnapToDays },
			showSeekBarValue = true,
			settingsDataSource = viewModel.repository,
			value = { it.weekCustomLength },
			onValueChange = { weekCustomLength = it }
		)
	}*/

	AppLanguagePreference()

	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
		val visible by viewModel.userSettingsDataSource.getSettings().map { it.automuteEnable }
			.collectAsState(initial = false)
		ScheduleExactAlarmInfoMessage(
			visible = visible,
			primaryText = R.string.feature_settings_preference_automute_exact_alarms_unavailable,
			secondaryText = stringResource(
				R.string.feature_settings_preference_automute_exact_alarms_unavailable_desc,
				stringResource(R.string.feature_settings_app_name)
			)
		)
	}

	PreferenceGroup(stringResource(id = R.string.feature_settings_preference_category_general_automute)) {
		val context = LocalContext.current
		val scope = rememberCoroutineScope()
		val permissionLauncher =
			rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
				if (viewModel.autoMuteService.isPermissionGranted()) {
					scope.launch {
						viewModel.userSettingsDataSource.updateSettings {
							automuteEnable = true
						}
						viewModel.autoMuteService.autoMuteEnable()
					}
				}
			}

		LaunchedEffect(Unit) {
			viewModel.userSettingsDataSource.updateSettings {
				automuteEnable = viewModel.autoMuteService.isAutoMuteEnabled()
			}
		}

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_automute_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_automute_enable),
			summary = { Text(stringResource(R.string.feature_settings_preference_automute_enable_summary)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.automuteEnable },
			onValueChange = {
				if (it) {
					if (viewModel.autoMuteService.isPermissionGranted()) {
						viewModel.autoMuteService.autoMuteEnable()
						automuteEnable = true
					} else {
						permissionLauncher.launch(Intent(ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
						automuteEnable = false
					}
				} else {
					viewModel.autoMuteService.autoMuteDisable()
					automuteEnable = false
				}
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_automute_preferences)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_automute_preferences),
			trailingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_external),
					contentDescription = null
				)
			},
			onClick = {
				val uri = "betteruntis://automute/configure".toUri()
					.buildUpon()
					//.appendQueryParameter("userId", viewModel.currentUserId().toString())
					.build()

				context.startActivity(Intent(Intent.ACTION_VIEW, uri))
			}
		)
	}

	// MEGA Untis: Nachrichten-Anhänge
	PreferenceGroup(stringResource(R.string.feature_settings_mega_category_messages)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_attachments_autosave)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_attachments_autosave),
			summary = { Text(stringResource(R.string.feature_settings_mega_attachments_autosave_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.messageAttachmentsAutoSave },
			onValueChange = { messageAttachmentsAutoSave = it }
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_preference_category_reports)) {
		Preference(
			title = { Text(stringResource(R.string.feature_settings_preference_reports_info)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_reports_info),
			summary = { Text(stringResource(R.string.feature_settings_preference_reports_info_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.feature_settings_info), null) }
		)

		var showReportDialog by remember { mutableStateOf(false) }
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_report_now)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_report_now),
			summary = { Text(stringResource(R.string.feature_settings_mega_report_now_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.feature_settings_general_reports_breadcrumbs), null) },
			onClick = { showReportDialog = true }
		)
		if (showReportDialog) ErrorReportDialog(afterCrash = false, onDismiss = { showReportDialog = false })

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_preference_reports_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_preference_reports_enable),
			summary = { Text(stringResource(R.string.feature_settings_mega_reports_enable_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.feature_settings_general_reports), null) },
			settingsDataSource = viewModel.globalSettingsDataSource,
			value = { it.errorReportingEnable },
			onValueChange = { errorReportingEnable = it }
		)

		/*if (BuildConfig.DEBUG) {
			val context = LocalContext.current
			Preference(
				title = { Text("Send test report") },
				summary = { Text("Sends a report to Sentry to test error reporting") },
				onClick = {
					Sentry.captureException(Exception("Test report"))
					Toast.makeText(
						context,
						"Report has been sent",
						Toast.LENGTH_SHORT
					).show()
				}
			)
		}*/
	}

}

/** MEGA Untis: App-Sprache – „Automatisch“ folgt der Sprache des Handys */
@Composable
private fun AppLanguagePreference() {
	val context = LocalContext.current
	var showDialog by remember { mutableStateOf(false) }
	val current = remember(showDialog) { AppLanguage.current(context) }
	val automatic = stringResource(R.string.feature_settings_mega_app_language_system)
	val currentName = AppLanguage.available.firstOrNull { it.first == current }?.second
		?: if (current == AppLanguage.SYSTEM) automatic else current

	Preference(
		title = { Text(text = stringResource(id = R.string.feature_settings_preference_app_language)) },
		modifier = Modifier.searchTarget(R.string.feature_settings_preference_app_language),
		summary = { Text(currentName) },
		leadingContent = { Icon(painterResource(R.drawable.feature_settings_general_language), null) },
		onClick = { showDialog = true }
	)

	if (showDialog) {
		MegaAlertDialog(
			onDismissRequest = { showDialog = false },
			title = { Text(stringResource(R.string.feature_settings_preference_app_language)) },
			text = {
				Column(Modifier.verticalScroll(rememberScrollState())) {
					(listOf(AppLanguage.SYSTEM to automatic) + AppLanguage.available).forEach { (tag, name) ->
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier
								.fillMaxWidth()
								.selectable(selected = tag == current, role = Role.RadioButton) {
									showDialog = false
									if (tag != current) context.findActivity()?.let { AppLanguage.set(it, tag) }
								}
								.padding(vertical = 10.dp)
						) {
							RadioButton(selected = tag == current, onClick = null)
							Text(name, modifier = Modifier.padding(start = 12.dp))
						}
					}
				}
			},
			confirmButton = {
				TextButton(onClick = { showDialog = false }) {
					Text(stringResource(android.R.string.cancel))
				}
			}
		)
	}
}

private fun Context.findActivity(): Activity? {
	var ctx: Context? = this
	while (ctx is ContextWrapper) {
		if (ctx is Activity) return ctx
		ctx = ctx.baseContext
	}
	return null
}
