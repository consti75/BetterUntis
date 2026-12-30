package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.datastore.model.GlobalSettings
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.backup.AutoBackupWorker
import com.sapuseven.untis.feature.settings.backup.BackupException
import com.sapuseven.untis.feature.settings.backup.BackupManager
import com.sapuseven.untis.feature.settings.backup.BackupPreview
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** MEGA Untis: Sicherung der eigenen Daten (ohne Server) */
@Composable
fun SettingsCategoryBackup(viewModel: SettingsViewModel) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val backup = viewModel.backupManager
	var working by remember { mutableStateOf(false) }
	var preview by remember { mutableStateOf<Pair<Uri, BackupPreview>?>(null) }
	val global by viewModel.globalSettingsDataSource.getSettings().collectAsState(initial = GlobalSettings.getDefaultInstance())

	fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
	fun errorText(e: Throwable) = context.getString(
		when ((e as? BackupException)?.reason) {
			BackupException.Reason.NOT_A_BACKUP -> R.string.feature_settings_mega_backup_error_not_backup
			BackupException.Reason.TOO_NEW -> R.string.feature_settings_mega_backup_error_too_new
			BackupException.Reason.UNREADABLE -> R.string.feature_settings_mega_backup_error_unreadable
			null -> R.string.feature_settings_mega_backup_failed
		}
	)

	val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupManager.MIME_TYPE)) { uri ->
		if (uri == null) return@rememberLauncherForActivityResult
		working = true
		scope.launch {
			runCatching {
				context.contentResolver.openOutputStream(uri)?.use { backup.export(it) } ?: error("no stream")
			}.onSuccess { toast(context.getString(R.string.feature_settings_mega_backup_exported, it)) }
				.onFailure { toast(errorText(it)) }
			working = false
		}
	}

	val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
		if (uri == null) return@rememberLauncherForActivityResult
		working = true
		scope.launch {
			runCatching { backup.preview(uri) }
				.onSuccess { preview = uri to it }
				.onFailure { toast(errorText(it)) }
			working = false
		}
	}

	val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
		if (uri == null) return@rememberLauncherForActivityResult
		runCatching {
			context.contentResolver.takePersistableUriPermission(
				uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
			)
		}
		scope.launch {
			viewModel.globalSettingsDataSource.updateSettings {
				autoBackupFolder = uri.toString()
				autoBackupEnable = true
			}
			AutoBackupWorker.schedule(context, true)
		}
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_backup_category_manual)) {
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_backup_export)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_backup_export),
			summary = { Text(stringResource(R.string.feature_settings_mega_backup_export_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.settings_backup_export), null) },
			onClick = {
				if (!working) exportLauncher.launch(context.getString(R.string.feature_settings_mega_backup_file_name, BackupManager.today()))
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_backup_import)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_backup_import),
			summary = { Text(stringResource(R.string.feature_settings_mega_backup_import_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.settings_backup_import), null) },
			onClick = {
				if (!working) importLauncher.launch(arrayOf(BackupManager.MIME_TYPE, "application/x-zip-compressed", "application/octet-stream"))
			}
		)
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_backup_category_auto)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_backup_auto)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_backup_auto),
			summary = { Text(stringResource(R.string.feature_settings_mega_backup_auto_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.settings_schedule), null) },
			settingsDataSource = viewModel.globalSettingsDataSource,
			value = { it.autoBackupEnable },
			onValueChange = { enable ->
				if (enable && autoBackupFolder.isBlank()) {
					// Erst einen Ordner wählen lassen; eingeschaltet wird danach
					folderLauncher.launch(null)
				} else {
					autoBackupEnable = enable
					AutoBackupWorker.schedule(context, enable)
				}
			}
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_backup_folder)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_backup_folder),
			summary = {
				Column {
					Text(folderName(global.autoBackupFolder) ?: stringResource(R.string.feature_settings_mega_backup_folder_none))
					Text(
						if (global.autoBackupLast > 0)
							stringResource(
								R.string.feature_settings_mega_backup_last,
								DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(global.autoBackupLast))
							)
						else stringResource(R.string.feature_settings_mega_backup_last_never)
					)
				}
			},
			leadingContent = { Icon(painterResource(R.drawable.settings_folder), null) },
			onClick = { folderLauncher.launch(global.autoBackupFolder.takeIf { it.isNotBlank() }?.toUri()) }
		)

		if (global.autoBackupFolder.isNotBlank()) {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_backup_now)) },
				leadingContent = { Icon(painterResource(R.drawable.settings_backup), null) },
				onClick = {
					if (working) return@Preference
					working = true
					scope.launch {
						runCatching { backup.autoBackup(global.autoBackupFolder.toUri()) }
							.onSuccess {
								viewModel.globalSettingsDataSource.updateSettings { autoBackupLast = System.currentTimeMillis() }
								toast(context.getString(R.string.feature_settings_mega_backup_exported, viewModel.profileCount()))
							}
							.onFailure { toast(errorText(it)) }
						working = false
					}
				}
			)
		}
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_backup_category_android)) {
		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_backup_android_info)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_backup_android_info),
			summary = { Text(stringResource(R.string.feature_settings_mega_backup_android_info_desc)) },
			leadingContent = { Icon(painterResource(R.drawable.feature_settings_info), null) }
		)
	}

	if (working) {
		MegaAlertDialog(
			onDismissRequest = {},
			text = { Text(stringResource(R.string.feature_settings_mega_backup_working)) },
			confirmButton = {}
		)
	}

	preview?.let { (uri, data) ->
		BackupPreviewDialog(
			preview = data,
			onDismiss = { preview = null },
			onImport = { replace ->
				preview = null
				working = true
				scope.launch {
					runCatching { backup.import(uri, replace) }
						.onSuccess { toast(context.getString(R.string.feature_settings_mega_backup_imported, it)) }
						.onFailure { toast(errorText(it)) }
					working = false
				}
			}
		)
	}
}

@Composable
private fun BackupPreviewDialog(preview: BackupPreview, onDismiss: () -> Unit, onImport: (replace: Boolean) -> Unit) {
	val created = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(preview.manifest.created))
	val canImport = preview.matchedCount > 0

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_settings_mega_backup_preview_title)) },
		text = {
			Column(Modifier.verticalScroll(rememberScrollState())) {
				Text(
					stringResource(R.string.feature_settings_mega_backup_preview_created, created, preview.manifest.appVersion.ifBlank { "?" }),
					style = MaterialTheme.typography.bodySmall
				)
				preview.entries.forEach { entry ->
					val p = entry.profile
					Spacer(Modifier.height(12.dp))
					Text(
						listOf(p.displayName, p.schoolDisplayName.ifBlank { p.school }).filter { it.isNotBlank() }.joinToString(" · "),
						fontWeight = FontWeight.Bold
					)
					Text(
						stringResource(R.string.feature_settings_mega_backup_preview_contents, p.grades, p.ownExams, p.homeworkDone, p.subjectImages, p.subjectColors),
						style = MaterialTheme.typography.bodyMedium
					)
					Text(
						entry.target?.let {
							stringResource(R.string.feature_settings_mega_backup_preview_target, it.displayName.ifBlank { it.name })
						} ?: stringResource(R.string.feature_settings_mega_backup_preview_no_target),
						style = MaterialTheme.typography.bodyMedium,
						color = if (entry.target != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
					)
				}
				Spacer(Modifier.height(16.dp))
				Text(
					stringResource(
						if (canImport) R.string.feature_settings_mega_backup_preview_hint
						else R.string.feature_settings_mega_backup_error_no_profiles
					),
					style = MaterialTheme.typography.bodySmall,
					modifier = Modifier.padding(top = 4.dp)
				)
			}
		},
		confirmButton = {
			if (canImport) {
				MegaTextButton(onClick = { onImport(true) }, prominent = false) { Text(stringResource(R.string.feature_settings_mega_backup_replace)) }
				MegaTextButton(onClick = { onImport(false) }) { Text(stringResource(R.string.feature_settings_mega_backup_merge)) }
			}
		},
		dismissButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
		}
	)
}

/** Lesbarer Name eines per Ordner-Auswahl gewählten Ordners, z. B. „Download/MEGA Untis“ */
private fun folderName(uri: String): String? {
	if (uri.isBlank()) return null
	return runCatching {
		val id = DocumentsContract.getTreeDocumentId(uri.toUri())
		Uri.decode(id).substringAfter(':').ifBlank { Uri.decode(id) }
	}.getOrNull()
}
