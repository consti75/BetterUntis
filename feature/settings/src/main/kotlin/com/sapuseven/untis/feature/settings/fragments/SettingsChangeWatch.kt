package com.sapuseven.untis.feature.settings.fragments

import androidx.compose.ui.Modifier
import com.sapuseven.untis.feature.settings.search.searchTarget
import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import kotlinx.coroutines.launch

/**
 * Einstellungen für den Echtzeit-Modus (Benachrichtigung bei Stundenplan-Änderungen).
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsChangeWatch(viewModel: SettingsViewModel) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()

	val permissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
			scope.launch { viewModel.setChangeWatch(granted) }
		}
	else null

	// Akku-Status neu lesen, wenn man aus den System-Einstellungen zurückkommt
	var batteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
	val lifecycleOwner = LocalLifecycleOwner.current
	DisposableEffect(lifecycleOwner) {
		val observer = LifecycleEventObserver { _, event ->
			if (event == Lifecycle.Event.ON_RESUME) batteryUnrestricted = isIgnoringBatteryOptimizations(context)
		}
		lifecycleOwner.lifecycle.addObserver(observer)
		onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
	}

	var lastResult by remember { mutableStateOf<String?>(null) }
	var checking by remember { mutableStateOf(false) }

	PreferenceGroup(stringResource(R.string.feature_settings_mega_changes_category)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_enable),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_enable_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.changeWatchEnable && !it.changeWatchBatterySaver },
			onValueChange = { enable ->
				if (enable && permissionState?.status?.isGranted == false) {
					permissionState.launchPermissionRequest()
				} else {
					scope.launch { viewModel.setChangeWatch(enable, batterySaver = false) }
				}
			}
		)

		// Gleicher Echtzeit-Modus, aber seltener geprüft – schont den Akku
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_saver)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_saver),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_saver_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.changeWatchEnable && it.changeWatchBatterySaver },
			onValueChange = { enable ->
				if (enable && permissionState?.status?.isGranted == false) {
					permissionState.launchPermissionRequest()
				} else {
					scope.launch { viewModel.setChangeWatch(enable, batterySaver = true) }
				}
			}
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_status)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_status),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_status_desc)) },
			enabledCondition = { it.changeWatchEnable },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.changeWatchShowStatus },
			onValueChange = { show ->
				changeWatchShowStatus = show
				scope.launch {
					kotlinx.coroutines.delay(300) // erst speichern lassen, dann umschalten
					viewModel.refreshChangeWatch()
				}
			}
		)

		// MEGA Untis: bei mobilen Daten und im Energiesparmodus seltener prüfen (Idee nach UntisPlus bbce55e3)
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_wifi_only)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_wifi_only),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_wifi_only_desc)) },
			enabledCondition = { it.changeWatchEnable },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.changeWatchWifiOnly },
			onValueChange = { wifiOnly ->
				changeWatchWifiOnly = wifiOnly
				scope.launch {
					kotlinx.coroutines.delay(300) // erst speichern lassen, dann neu planen
					viewModel.refreshChangeWatch()
				}
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_battery)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_battery),
			summary = {
				Text(
					stringResource(
						if (batteryUnrestricted) R.string.feature_settings_mega_changes_battery_ok
						else R.string.feature_settings_mega_changes_battery_desc
					)
				)
			},
			onClick = { openBatterySettings(context) }
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_autostart)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_autostart),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_autostart_desc)) },
			onClick = { openAutostartSettings(context) }
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_check_now)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_check_now),
			summary = {
				Text(
					when {
						checking -> stringResource(R.string.feature_settings_mega_changes_checking)
						lastResult != null -> lastResult!!
						else -> viewModel.changeWatchLastStatus()
							?: stringResource(R.string.feature_settings_mega_changes_check_now_desc)
					}
				)
			},
			onClick = {
				if (!checking) {
					checking = true
					scope.launch {
						lastResult = try {
							viewModel.checkChangesNow()
						} catch (e: Exception) {
							"Fehler: ${e.message}"
						}
						checking = false
					}
				}
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_changes_test)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_changes_test),
			summary = { Text(stringResource(R.string.feature_settings_mega_changes_test_desc)) },
			onClick = {
				if (permissionState?.status?.isGranted == false) {
					permissionState.launchPermissionRequest()
				} else {
					viewModel.sendTestChangeNotification()
				}
			}
		)
	}
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean =
	Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
		(context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)

@SuppressLint("BatteryLife")
private fun openBatterySettings(context: Context) {
	if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
	val intents = listOf(
		Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
		Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
		appDetailsIntent(context),
	)
	startFirst(context, intents)
}

private fun openAutostartSettings(context: Context) {
	val intents = listOf(
		// Xiaomi / Redmi / POCO (MIUI & HyperOS)
		Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
		Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
		appDetailsIntent(context),
	)
	startFirst(context, intents)
	Toast.makeText(context, R.string.feature_settings_mega_changes_autostart_toast, Toast.LENGTH_LONG).show()
}

internal fun appDetailsIntent(context: Context) =
	Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

internal fun startFirst(context: Context, intents: List<Intent>) {
	for (intent in intents) {
		try {
			context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
			return
		} catch (_: ActivityNotFoundException) {
		} catch (_: SecurityException) {
		}
	}
}
