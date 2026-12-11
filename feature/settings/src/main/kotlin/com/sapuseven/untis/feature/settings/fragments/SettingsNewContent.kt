package com.sapuseven.untis.feature.settings.fragments

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.preference.ListPreference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Überblick oben auf der Seite „Benachrichtigungen“ (MEGA Untis): Sind Benachrichtigungen erlaubt,
 * was ist eingeschaltet – und ein Weg in die System-Einstellungen, um einzelne Arten stumm zu schalten.
 */
@Composable
fun SettingsNotificationsOverview(viewModel: SettingsViewModel) {
	val context = LocalContext.current
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)

	// Erlaubnis neu lesen, wenn man aus den System-Einstellungen zurückkommt
	var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
	val lifecycleOwner = LocalLifecycleOwner.current
	DisposableEffect(lifecycleOwner) {
		val observer = LifecycleEventObserver { _, event ->
			if (event == Lifecycle.Event.ON_RESUME) allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
		}
		lifecycleOwner.lifecycle.addObserver(observer)
		onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
	}

	val active = settings?.let { activeFeatures(it) }.orEmpty().map { stringResource(it) }

	PreferenceGroup(stringResource(R.string.feature_settings_mega_notif_overview_category)) {
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_notif_overview_system)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_notif_overview_system),
			summary = {
				Text(
					stringResource(
						if (allowed) R.string.feature_settings_mega_notif_overview_allowed
						else R.string.feature_settings_mega_notif_overview_denied
					)
				)
			},
			onClick = { openNotificationSettings(context) }
		)
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_notif_overview_active_title)) },
			summary = {
				Text(
					if (active.isEmpty()) stringResource(R.string.feature_settings_mega_notif_overview_none)
					else active.joinToString(" · ")
				)
			},
			onClick = {}
		)
	}
}

private fun activeFeatures(s: UserSettings): List<Int> = buildList {
	if (s.newContentMessages) add(R.string.feature_settings_mega_notif_short_messages)
	if (s.newContentHomework) add(R.string.feature_settings_mega_notif_short_new_homework)
	if (s.newContentExams) add(R.string.feature_settings_mega_notif_short_new_exams)
	if (s.changeWatchEnable) add(R.string.feature_settings_mega_notif_short_changes)
	if (s.homeworkReminderEnable) add(R.string.feature_settings_mega_notif_short_homework)
	if (s.examReminderEnable) add(R.string.feature_settings_mega_notif_short_exams)
	if (s.wakeUpAlarmEnable) add(R.string.feature_settings_mega_notif_short_wake_up)
	if (s.notificationsEnable) add(R.string.feature_settings_mega_notif_short_breaks)
}

private fun openNotificationSettings(context: Context) {
	val intents = buildList {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
			add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
		add(appDetailsIntent(context))
	}
	startFirst(context, intents)
}

/** Meldungen bei neuen Nachrichten, Hausaufgaben und Prüfungen (MEGA Untis) */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsNewContent(viewModel: SettingsViewModel) {
	val scope = rememberCoroutineScope()
	var pending by remember { mutableStateOf<(UserSettings.Builder.() -> Unit)?>(null) }

	val permissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
			val change = pending
			pending = null
			if (granted && change != null) scope.launch { viewModel.updateNewContent(change) }
		}
	else null

	fun enable(on: Boolean, change: UserSettings.Builder.() -> Unit) {
		if (on && permissionState?.status?.isGranted == false) {
			pending = change
			permissionState.launchPermissionRequest()
		} else scope.launch { viewModel.updateNewContent(change) }
	}

	var lastResult by remember { mutableStateOf<String?>(null) }
	var checking by remember { mutableStateOf(false) }
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val anyOn = settings?.let { it.newContentMessages || it.newContentHomework || it.newContentExams } ?: false

	PreferenceGroup(stringResource(R.string.feature_settings_mega_new_category)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_messages)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_messages),
			summary = { Text(stringResource(R.string.feature_settings_mega_new_messages_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.newContentMessages },
			onValueChange = { on -> enable(on) { newContentMessages = on } }
		)
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_homework)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_homework),
			summary = { Text(stringResource(R.string.feature_settings_mega_new_homework_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.newContentHomework },
			onValueChange = { on -> enable(on) { newContentHomework = on } }
		)
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_exams)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_exams),
			summary = { Text(stringResource(R.string.feature_settings_mega_new_exams_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			value = { it.newContentExams },
			onValueChange = { on -> enable(on) { newContentExams = on } }
		)
		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_interval)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_interval),
			supportingContent = { value, _ -> Text(value.second + " – " + stringResource(R.string.feature_settings_mega_new_interval_desc)) },
			settingsDataSource = viewModel.userSettingsDataSource,
			enabledCondition = { it.newContentMessages || it.newContentHomework || it.newContentExams },
			value = { (it.newContentInterval.takeIf { v -> v > 0 } ?: 60).toString() },
			entries = stringArrayResource(R.array.feature_settings_mega_new_interval_values),
			entryLabels = stringArrayResource(R.array.feature_settings_mega_new_interval_labels),
			onValueChange = { value ->
				newContentInterval = value.toIntOrNull() ?: 60
				scope.launch {
					delay(300) // erst speichern lassen, dann neu planen
					viewModel.updateNewContent {}
				}
			}
		)
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_check)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_check),
			summary = {
				Text(
					when {
						checking -> stringResource(R.string.feature_settings_mega_changes_checking)
						lastResult != null -> lastResult!!
						else -> stringResource(R.string.feature_settings_mega_new_check_desc)
					}
				)
			},
			enabledCondition = { anyOn },
			onClick = {
				if (!checking) {
					checking = true
					scope.launch {
						lastResult = runCatching { viewModel.checkNewContentNow() }.getOrElse { it.message ?: it.javaClass.simpleName }
						checking = false
					}
				}
			}
		)
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_new_test)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_new_test),
			summary = { Text(stringResource(R.string.feature_settings_mega_new_test_desc)) },
			onClick = {
				if (permissionState?.status?.isGranted == false) permissionState.launchPermissionRequest()
				else viewModel.sendTestNewContent()
			}
		)
	}
}

/** Hinweis: Erinnerungen an eigene Notizen stellt man direkt bei der Notiz ein */
@Composable
fun SettingsNoteRemindersInfo() {
	PreferenceGroup(stringResource(R.string.feature_settings_mega_notif_notes_category)) {
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_notif_notes_info)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_notif_notes_info),
			summary = { Text(stringResource(R.string.feature_settings_mega_notif_notes_info_desc)) },
			onClick = {}
		)
	}
}
