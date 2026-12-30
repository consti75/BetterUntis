package com.sapuseven.untis.core.ui.update

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateState {
	data object Checking : UpdateState
	data object UpToDate : UpdateState
	data object CheckFailed : UpdateState
	data class Available(val info: UpdateInfo) : UpdateState
	data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
	data class Ready(val info: UpdateInfo, val file: File, val needsPermission: Boolean = false) : UpdateState
	data class DownloadFailed(val info: UpdateInfo) : UpdateState
}

/**
 * Fenster für ein gefundenes Update: Version, Änderungen und
 * „Jetzt aktualisieren“ / „Später“ / „Diese Version überspringen“.
 */
@Composable
fun AppUpdateDialog(
	info: UpdateInfo,
	onDismiss: () -> Unit,
	onSkip: (UpdateInfo) -> Unit,
) = UpdateDialogContent(initial = UpdateState.Available(info), onDismiss = onDismiss, onSkip = onSkip)

/** Fenster für „Nach Updates suchen“: prüft sofort und zeigt das Ergebnis */
@Composable
fun AppUpdateCheckDialog(
	onDismiss: () -> Unit,
	onSkip: (UpdateInfo) -> Unit,
) = UpdateDialogContent(initial = UpdateState.Checking, onDismiss = onDismiss, onSkip = onSkip)

@Composable
private fun UpdateDialogContent(
	initial: UpdateState,
	onDismiss: () -> Unit,
	onSkip: (UpdateInfo) -> Unit,
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var state by remember { mutableStateOf(initial) }
	var job by remember { mutableStateOf<Job?>(null) }

	if (initial is UpdateState.Checking) {
		LaunchedEffect(Unit) {
			state = runCatching { AppUpdater.check(context) }
				.fold(
					onSuccess = { it?.let { info -> UpdateState.Available(info) } ?: UpdateState.UpToDate },
					onFailure = {
						Log.w("AppUpdater", "Update-Prüfung fehlgeschlagen: ${it.javaClass.simpleName}")
						UpdateState.CheckFailed
					}
				)
		}
	}

	fun install(info: UpdateInfo, file: File) {
		if (!AppUpdater.canInstall(context)) {
			state = UpdateState.Ready(info, file, needsPermission = true)
			AppUpdater.openInstallPermissionSettings(context)
			return
		}
		state = UpdateState.Ready(info, file)
		if (!AppUpdater.install(context, file)) AppUpdater.openReleasePage(context, info)
	}

	fun download(info: UpdateInfo) {
		state = UpdateState.Downloading(info, 0f)
		job = scope.launch {
			try {
				val file = AppUpdater.download(context, info) { progress ->
					if (state is UpdateState.Downloading) state = UpdateState.Downloading(info, progress)
				}
				install(info, file)
			} catch (e: CancellationException) {
				throw e
			} catch (e: Throwable) {
				Log.w("AppUpdater", "Download fehlgeschlagen: ${e.javaClass.simpleName}")
				state = UpdateState.DownloadFailed(info)
			}
		}
	}

	fun close() {
		job?.cancel()
		onDismiss()
	}

	val current = state
	MegaAlertDialog(
		onDismissRequest = { if (current !is UpdateState.Downloading) close() },
		title = {
			Text(
				when (current) {
					UpdateState.Checking -> stringResource(R.string.core_ui_update_checking)
					UpdateState.UpToDate -> stringResource(R.string.core_ui_update_up_to_date)
					UpdateState.CheckFailed, is UpdateState.DownloadFailed -> stringResource(R.string.core_ui_update_failed_title)
					is UpdateState.Available -> stringResource(R.string.core_ui_update_available, current.info.version)
					is UpdateState.Downloading -> stringResource(R.string.core_ui_update_downloading)
					is UpdateState.Ready -> stringResource(R.string.core_ui_update_ready)
				}
			)
		},
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
				when (current) {
					UpdateState.Checking -> CircularProgressIndicator()
					UpdateState.UpToDate -> Text(
						stringResource(R.string.core_ui_update_up_to_date_desc, AppUpdater.currentVersion(context))
					)

					UpdateState.CheckFailed -> Text(stringResource(R.string.core_ui_update_check_failed))
					is UpdateState.DownloadFailed -> Text(stringResource(R.string.core_ui_update_download_failed))
					is UpdateState.Available -> {
						if (current.info.prerelease) {
							// MEGA Untis: Test-Versionen deutlich kennzeichnen
							Text(
								stringResource(R.string.core_ui_update_test_hint),
								style = MaterialTheme.typography.bodyMedium,
								color = MaterialTheme.colorScheme.tertiary
							)
						}
						Text(
							stringResource(R.string.core_ui_update_installed, AppUpdater.currentVersion(context)),
							style = MaterialTheme.typography.bodySmall
						)
						val history = current.info.history
						if (history.size > 1) {
							// MEGA Untis: Änderungen aller verpassten Versionen, neueste oben
							Text(stringResource(R.string.core_ui_update_more_versions), style = MaterialTheme.typography.titleSmall)
							Column(
								verticalArrangement = Arrangement.spacedBy(12.dp),
								modifier = Modifier
									.heightIn(max = 320.dp)
									.verticalScroll(rememberScrollState())
							) {
								history.forEach { (_, notes) ->
									Text(notes, style = MaterialTheme.typography.bodyMedium)
								}
							}
						} else if (current.info.notes.isNotBlank()) {
							Text(stringResource(R.string.core_ui_update_changes), style = MaterialTheme.typography.titleSmall)
							Text(
								current.info.notes,
								style = MaterialTheme.typography.bodyMedium,
								modifier = Modifier
									.heightIn(max = 280.dp)
									.verticalScroll(rememberScrollState())
							)
						}
						Text(stringResource(R.string.core_ui_update_after_hint), style = MaterialTheme.typography.bodySmall)
					}

					is UpdateState.Downloading -> {
						if (current.progress >= 0f) {
							LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
							Text("${(current.progress * 100).toInt()} %")
						} else {
							LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
						}
					}

					is UpdateState.Ready -> Text(
						stringResource(
							if (current.needsPermission) R.string.core_ui_update_permission
							else R.string.core_ui_update_ready_desc
						)
					)
				}
			}
		},
		confirmButton = {
			when (current) {
				is UpdateState.Available -> MegaTextButton(onClick = { download(current.info) }) {
					Text(stringResource(R.string.core_ui_update_now))
				}

				is UpdateState.DownloadFailed -> MegaTextButton(onClick = { download(current.info) }) {
					Text(stringResource(R.string.core_ui_update_retry))
				}

				is UpdateState.Ready -> MegaTextButton(onClick = { install(current.info, current.file) }) {
					Text(stringResource(R.string.core_ui_update_install))
				}

				UpdateState.Checking, is UpdateState.Downloading -> Unit
				else -> MegaTextButton(onClick = { close() }) { Text(stringResource(R.string.core_ui_button_ok)) }
			}
		},
		dismissButton = {
			when (current) {
				is UpdateState.Available -> Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
					MegaTextButton(onClick = { onSkip(current.info); close() }) {
						Text(stringResource(R.string.core_ui_update_skip))
					}
					MegaTextButton(onClick = { close() }) { Text(stringResource(R.string.core_ui_update_later)) }
				}

				is UpdateState.Downloading, UpdateState.Checking -> MegaTextButton(onClick = { close() }) {
					Text(stringResource(R.string.core_ui_button_cancel))
				}

				is UpdateState.DownloadFailed -> MegaTextButton(onClick = { AppUpdater.openReleasePage(context, current.info); close() }) {
					Text(stringResource(R.string.core_ui_update_open_page))
				}

				is UpdateState.Ready -> MegaTextButton(onClick = { close() }) { Text(stringResource(R.string.core_ui_update_later)) }
				else -> Unit
			}
		}
	)
}
