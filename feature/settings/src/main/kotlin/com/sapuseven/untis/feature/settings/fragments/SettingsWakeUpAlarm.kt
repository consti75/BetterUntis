package com.sapuseven.untis.feature.settings.fragments

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.sapuseven.compose.protostore.ui.preferences.NumericInputPreference
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch

/**
 * Wecker vor der ersten Stunde (MEGA Untis).
 * Idee nach UntisPlus (WakeUpAlarmReceiver, Commit 926bbb31).
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsWakeUpAlarm(viewModel: SettingsViewModel) {
	val scope = rememberCoroutineScope()
	val context = LocalContext.current
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val enabled = settings?.wakeUpAlarmEnable == true
	val next by viewModel.nextWakeUpAlarm.collectAsState()

	val permissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
			if (granted) scope.launch { viewModel.updateWakeUpAlarm { wakeUpAlarmEnable = true } }
		}
	else null

	if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
		ScheduleExactAlarmInfoMessage(
			primaryText = R.string.feature_settings_mega_wake_up_exact_alarms,
			secondaryText = stringResource(R.string.feature_settings_mega_wake_up_exact_alarms_desc)
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_wake_up_category)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_wake_up_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_wake_up_enable),
			summary = { Text(stringResource(R.string.feature_settings_mega_wake_up_enable_desc)) },
			leadingContent = { Icon(androidx.compose.ui.res.painterResource(R.drawable.settings_schedule), contentDescription = null) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.wakeUpAlarmEnable },
			onValueChange = { enable ->
				if (enable && permissionState?.status?.isGranted == false) permissionState.launchPermissionRequest()
				else scope.launch { viewModel.updateWakeUpAlarm { wakeUpAlarmEnable = enable } }
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_wake_up_next)) },
			summary = {
				Text(
					when {
						!enabled -> stringResource(R.string.feature_settings_mega_wake_up_next_off)
						next == null -> stringResource(R.string.feature_settings_mega_wake_up_next_none)
						else -> next!!.let { info ->
							val time = DateUtils.formatDateTime(
								context, info.alarmMillis,
								DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL
							)
							if (info.snoozed) stringResource(R.string.feature_settings_mega_wake_up_next_snoozed, time)
							else stringResource(
								R.string.feature_settings_mega_wake_up_next_value, time,
								"%02d:%02d".format(info.lessonStart.hour, info.lessonStart.minute),
								info.subject ?: "–"
							)
						}
					}
				)
			},
			enabledCondition = { enabled },
			onClick = {}
		)

		androidx.compose.foundation.layout.Box(Modifier.searchTarget(R.string.feature_settings_mega_wake_up_minutes)) {
			NumericInputPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_wake_up_minutes)) },
				unit = stringResource(R.string.feature_settings_preference_notifications_first_lesson_time_unit),
				enabledCondition = { it.wakeUpAlarmEnable },
				settingsDataSource = viewModel.userSettingsDataSource,
				value = { it.wakeUpAlarmMinutes },
				onValueChange = {
					wakeUpAlarmMinutes = it.coerceIn(0, 6 * 60)
					viewModel.refreshWakeUpAlarm()
				}
			)
		}

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_wake_up_sound)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_wake_up_sound),
			summary = { Text(stringResource(R.string.feature_settings_mega_wake_up_sound_desc)) },
			enabledCondition = { it.wakeUpAlarmEnable },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.wakeUpAlarmSound },
			onValueChange = { wakeUpAlarmSound = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_wake_up_vibrate)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_wake_up_vibrate),
			enabledCondition = { it.wakeUpAlarmEnable },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.wakeUpAlarmVibrate },
			onValueChange = { wakeUpAlarmVibrate = it }
		)

		androidx.compose.foundation.layout.Box(Modifier.searchTarget(R.string.feature_settings_mega_wake_up_snooze)) {
			NumericInputPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_wake_up_snooze)) },
				unit = stringResource(R.string.feature_settings_preference_notifications_first_lesson_time_unit),
				enabledCondition = { it.wakeUpAlarmEnable },
				settingsDataSource = viewModel.userSettingsDataSource,
				value = { it.wakeUpAlarmSnoozeMinutes },
				onValueChange = { wakeUpAlarmSnoozeMinutes = it.coerceIn(1, 60) }
			)
		}

		if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
			context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == false
		) {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_wake_up_fullscreen)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_wake_up_fullscreen_desc)) },
				leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null) },
				onClick = { openFullScreenSettings(context) }
			)
		}

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_wake_up_test)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_wake_up_test),
			summary = { Text(stringResource(R.string.feature_settings_mega_wake_up_test_desc)) },
			onClick = {
				if (permissionState?.status?.isGranted == false) permissionState.launchPermissionRequest()
				else viewModel.testWakeUpAlarm()
			}
		)
	}
}

private fun openFullScreenSettings(context: Context) {
	if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
	runCatching {
		context.startActivity(
			Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		)
	}
}
