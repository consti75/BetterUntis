package com.sapuseven.untis.feature.settings.fragments

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.core.ai.AiLicense
import com.sapuseven.untis.core.ai.assistant.AssistantEngine
import com.sapuseven.untis.core.ai.AiModel
import com.sapuseven.untis.core.ai.AiSupport
import com.sapuseven.untis.core.ai.DownloadError
import com.sapuseven.untis.core.ai.ModelState
import com.sapuseven.untis.core.ai.TeamsChannels
import com.sapuseven.untis.core.datastore.model.GlobalSettings
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.core.ui.mega.MegaIcons
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.untis.feature.settings.search.searchTarget
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * MEGA Untis: lokale KI-Funktionen. Alles läuft auf dem Gerät; Modelle werden erst geladen,
 * wenn man eine Funktion einschaltet, und lassen sich hier wieder löschen.
 */
@Composable
fun SettingsCategoryAi(viewModel: SettingsViewModel) {
	val scope = rememberCoroutineScope()
	val global by viewModel.globalSettingsDataSource.getSettings().collectAsState(initial = GlobalSettings.getDefaultInstance())
	val user by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val states by viewModel.modelDownloader.states.collectAsState()
	val supported = AiSupport.isSupported

	Text(
		stringResource(R.string.feature_settings_mega_ai_intro),
		style = MaterialTheme.typography.bodyMedium,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
	)

	if (!supported) {
		Text(
			stringResource(
				if (AiSupport.reason == AiSupport.Reason.ANDROID_TOO_OLD) R.string.feature_settings_mega_ai_unsupported_old
				else R.string.feature_settings_mega_ai_unsupported_32
			),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.error,
			modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
		)
	}

	PreferenceGroup("") {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_ai_enable)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_ai_enable),
			summary = { Text(stringResource(R.string.feature_settings_mega_ai_enable_desc)) },
			leadingContent = { Icon(MegaIcons.AiSparkle, contentDescription = null) },
			enabledCondition = { supported },
			settingsDataSource = viewModel.globalSettingsDataSource,
			value = { it.aiEnabled && supported },
			onValueChange = {
				aiEnabled = it
				if (it) aiHint = 2
			}
		)
	}

	val aiOn = global.aiEnabled && supported

	PreferenceGroup(stringResource(R.string.feature_settings_mega_ai_category_teams)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_ai_teams)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_ai_teams),
			summary = { Text(stringResource(R.string.feature_settings_mega_ai_teams_desc)) },
			leadingContent = { Icon(MegaIcons.Group, contentDescription = null) },
			enabledCondition = { it.aiEnabled && supported },
			settingsDataSource = viewModel.globalSettingsDataSource,
			value = { it.aiTeams },
			onValueChange = {
				aiTeams = it
				// Das Modell wird erst jetzt geladen – vorher steckt nichts davon auf dem Handy
				if (it) viewModel.modelDownloader.download(AiModel.TEAMS_EMBEDDING)
			}
		)

		if (aiOn && global.aiTeams) {
			ModelCard(
				title = stringResource(R.string.feature_settings_mega_ai_model_teams, "Apache 2.0"),
				model = AiModel.TEAMS_EMBEDDING,
				state = states[AiModel.TEAMS_EMBEDDING] ?: ModelState.Missing(),
				onDownload = { viewModel.modelDownloader.download(AiModel.TEAMS_EMBEDDING) },
				onCancel = { viewModel.modelDownloader.cancel(AiModel.TEAMS_EMBEDDING) },
				onDelete = {
					viewModel.modelDownloader.delete(AiModel.TEAMS_EMBEDDING)
					viewModel.teamsDetector.clearCache()
				}
			)

			ThresholdSlider(
				value = global.aiTeamsThreshold,
				onChange = { v -> scope.launch { viewModel.globalSettingsDataSource.updateSettings { aiTeamsThreshold = v } } }
			)

			var testing by remember { mutableStateOf(false) }
			ListItem(
				headlineContent = { Text(stringResource(R.string.feature_settings_mega_ai_test)) },
				supportingContent = { Text(stringResource(R.string.feature_settings_mega_ai_test_desc)) },
				colors = ListItemDefaults.colors(containerColor = Color.Transparent),
				modifier = Modifier
					.searchTarget(R.string.feature_settings_mega_ai_test)
					.clickable { testing = true }
			)
			if (testing) TeamsTestDialog(viewModel, global.aiTeamsThreshold) { testing = false }
		}
	}

	if (aiOn && global.aiTeams) {
		TeamsChannelsGroup(viewModel, TeamsChannels.parse(user?.teamsChannels))
	}

	AssistantGroup(viewModel, global, aiOn, states)

	// Speicher aller Modelle
	val total = remember(states) { viewModel.modelDownloader.totalBytes() }
	if (total > 0) {
		val context = LocalContext.current
		PreferenceGroup("") {
			ListItem(
				headlineContent = { Text(stringResource(R.string.feature_settings_mega_ai_delete_all)) },
				supportingContent = { Text(stringResource(R.string.feature_settings_mega_ai_storage, Formatter.formatShortFileSize(context, total))) },
				colors = ListItemDefaults.colors(containerColor = Color.Transparent),
				modifier = Modifier
					.searchTarget(R.string.feature_settings_mega_ai_delete_all)
					.clickable {
						viewModel.assistantEngine.close()
						AiModel.entries.forEach { viewModel.modelDownloader.delete(it) }
						viewModel.teamsDetector.clearCache()
					}
			)
		}
	}
	Spacer(Modifier.padding(bottom = 24.dp))
}

/** KI-Assistent: Knopf in der Leiste, Wahl des Sprachmodells und Download (mit Gemma-Hinweis) */
@Composable
private fun AssistantGroup(
	viewModel: SettingsViewModel,
	global: GlobalSettings,
	aiOn: Boolean,
	states: Map<AiModel, ModelState>,
) {
	val scope = rememberCoroutineScope()
	val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
	val selected = AiModel.byId(global.aiAssistantModel)
		?.takeIf { it.available && (it == AiModel.ASSISTANT_MEGA_UNTIS || it == AiModel.ASSISTANT_QWEN3) }
		?: AssistantEngine.defaultModel()

	PreferenceGroup(stringResource(R.string.feature_settings_mega_ai_category_assistant)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_ai_assistant)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_ai_assistant),
			summary = { Text(stringResource(R.string.feature_settings_mega_ai_assistant_desc)) },
			leadingContent = { Icon(MegaIcons.AiSparkle, contentDescription = null) },
			enabledCondition = { it.aiEnabled && AiSupport.isSupported },
			settingsDataSource = viewModel.globalSettingsDataSource,
			value = { it.aiAssistant },
			onValueChange = {
				aiAssistant = it
				// Gemma-Modelle erst nach dem sichtbaren Hinweis laden (Knopf unten), andere sofort
				if (it && selected.license != AiLicense.GEMMA) viewModel.modelDownloader.download(selected)
			}
		)

		if (aiOn && global.aiAssistant) {
			Text(
				stringResource(R.string.feature_settings_mega_ai_assistant_model),
				style = MaterialTheme.typography.titleSmall,
				modifier = Modifier
					.padding(start = 16.dp, end = 16.dp, top = 8.dp)
					.searchTarget(R.string.feature_settings_mega_ai_assistant_model)
			)
			listOf(AiModel.ASSISTANT_MEGA_UNTIS, AiModel.ASSISTANT_QWEN3).forEach { model ->
				ListItem(
					headlineContent = {
						Text(
							stringResource(
								if (model == AiModel.ASSISTANT_MEGA_UNTIS) R.string.feature_settings_mega_ai_assistant_megauntis
								else R.string.feature_settings_mega_ai_assistant_qwen
							)
						)
					},
					supportingContent = {
						Text(
							if (model.available) Formatter.formatShortFileSize(LocalContext.current, model.sizeBytes)
							else stringResource(R.string.feature_settings_mega_ai_assistant_unpublished)
						)
					},
					leadingContent = {
						androidx.compose.material3.RadioButton(selected = model == selected, onClick = null, enabled = model.available)
					},
					colors = ListItemDefaults.colors(containerColor = Color.Transparent),
					modifier = Modifier.clickable(enabled = model.available) {
						scope.launch { viewModel.globalSettingsDataSource.updateSettings { aiAssistantModel = model.id } }
						viewModel.assistantEngine.close()
					}
				)
			}

			if (selected.license == AiLicense.GEMMA) {
				Text(
					stringResource(R.string.feature_settings_mega_ai_gemma_notice),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(horizontal = 16.dp)
				)
				TextButton(
					onClick = { uriHandler.openUri(AiLicense.GEMMA.url) },
					modifier = Modifier.padding(horizontal = 4.dp)
				) { Text(stringResource(R.string.feature_settings_mega_ai_gemma_terms)) }
			}

			ModelCard(
				title = stringResource(
					R.string.feature_settings_mega_ai_model_assistant,
					if (selected.license == AiLicense.GEMMA) "Gemma" else "Apache 2.0"
				),
				model = selected,
				state = states[selected] ?: ModelState.Missing(),
				onDownload = { viewModel.modelDownloader.download(selected) },
				onCancel = { viewModel.modelDownloader.cancel(selected) },
				onDelete = {
					viewModel.assistantEngine.close()
					viewModel.modelDownloader.delete(selected)
				}
			)
		}
	}
}

/** Ein Modell: Größe, Lizenz, Fortschritt und Knöpfe zum Laden/Anhalten/Löschen */
@Composable
internal fun ModelCard(
	title: String,
	model: AiModel,
	state: ModelState,
	onDownload: () -> Unit,
	onCancel: () -> Unit,
	onDelete: () -> Unit,
) {
	val context = LocalContext.current
	fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)

	Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
		Text(title, style = MaterialTheme.typography.titleSmall)
		val status = when (state) {
			is ModelState.Missing -> if (state.partialBytes > 0)
				stringResource(R.string.feature_settings_mega_ai_model_partial, size(state.partialBytes), size(model.sizeBytes))
			else stringResource(R.string.feature_settings_mega_ai_model_missing) + " · " + size(model.sizeBytes)

			is ModelState.Downloading -> stringResource(R.string.feature_settings_mega_ai_model_downloading, size(state.doneBytes), size(state.totalBytes))
			ModelState.Verifying -> stringResource(R.string.feature_settings_mega_ai_model_verifying)
			is ModelState.Ready -> stringResource(R.string.feature_settings_mega_ai_model_ready, size(state.bytes))
			is ModelState.Failed -> stringResource(
				when (state.error) {
					DownloadError.NETWORK -> R.string.feature_settings_mega_ai_model_error_network
					DownloadError.CHECKSUM -> R.string.feature_settings_mega_ai_model_error_checksum
					DownloadError.STORAGE -> R.string.feature_settings_mega_ai_model_error_storage
					DownloadError.NOT_AVAILABLE -> R.string.feature_settings_mega_ai_model_error_unavailable
				}
			)
		}
		Text(
			status,
			style = MaterialTheme.typography.bodyMedium,
			color = if (state is ModelState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(top = 2.dp)
		)
		when (state) {
			is ModelState.Downloading -> LinearProgressIndicator(
				progress = { state.progress },
				modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
			)

			ModelState.Verifying -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
			else -> {}
		}
		if (state !is ModelState.Ready) {
			Text(
				stringResource(R.string.feature_settings_mega_ai_wifi_hint),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(top = 2.dp)
			)
		}
		Row(
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.padding(top = 8.dp)
		) {
			when (state) {
				is ModelState.Downloading, ModelState.Verifying ->
					OutlinedButton(onClick = onCancel, enabled = state is ModelState.Downloading) {
						Text(stringResource(R.string.feature_settings_mega_ai_cancel))
					}

				is ModelState.Ready -> OutlinedButton(onClick = onDelete) {
					Text(stringResource(R.string.feature_settings_mega_ai_delete, size(state.bytes)))
				}

				is ModelState.Missing, is ModelState.Failed -> {
					val partial = (state as? ModelState.Missing)?.partialBytes ?: (state as? ModelState.Failed)?.partialBytes ?: 0L
					Button(onClick = onDownload, enabled = model.available) {
						Text(stringResource(if (partial > 0) R.string.feature_settings_mega_ai_resume else R.string.feature_settings_mega_ai_download))
					}
					if (partial > 0) TextButton(onClick = onDelete) {
						Text(stringResource(R.string.feature_settings_mega_ai_channel_remove))
					}
				}
			}
		}
	}
}

@Composable
private fun ThresholdSlider(value: Float, onChange: (Float) -> Unit) {
	var current by remember(value) { mutableFloatStateOf(value) }
	Column(
		Modifier
			.fillMaxWidth()
			.searchTarget(R.string.feature_settings_mega_ai_threshold)
			.padding(horizontal = 16.dp, vertical = 8.dp)
	) {
		Text(stringResource(R.string.feature_settings_mega_ai_threshold), style = MaterialTheme.typography.bodyLarge)
		Text(
			stringResource(R.string.feature_settings_mega_ai_threshold_desc, String.format(Locale.getDefault(), "%.2f", current)),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
		Slider(
			value = current,
			onValueChange = { current = (it * 20).let(Math::round) / 20f },
			onValueChangeFinished = { onChange(current) },
			valueRange = 0.4f..0.85f,
			steps = 8
		)
	}
}

/** Testansicht: Text eingeben, Ähnlichkeit je Satz sehen */
@Composable
private fun TeamsTestDialog(viewModel: SettingsViewModel, threshold: Float, onDismiss: () -> Unit) {
	val scope = rememberCoroutineScope()
	var text by remember { mutableStateOf("") }
	var working by remember { mutableStateOf(false) }
	var result by remember { mutableStateOf<List<Pair<String, Float>>?>(null) }
	var missingModel by remember { mutableStateOf(false) }

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_settings_mega_ai_test)) },
		text = {
			Column(Modifier.verticalScroll(rememberScrollState())) {
				OutlinedTextField(
					value = text,
					onValueChange = { text = it },
					placeholder = { Text(stringResource(R.string.feature_settings_mega_ai_test_input)) },
					modifier = Modifier.fillMaxWidth(),
					minLines = 2
				)
				if (working) {
					Text(stringResource(R.string.feature_settings_mega_ai_test_working), modifier = Modifier.padding(top = 12.dp))
					LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
				}
				if (missingModel) Text(
					stringResource(R.string.feature_settings_mega_ai_test_needs_model),
					color = MaterialTheme.colorScheme.error,
					modifier = Modifier.padding(top = 12.dp)
				)
				result?.forEach { (sentence, score) ->
					val hit = score >= threshold
					Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
						Text(
							String.format(Locale.getDefault(), "%.2f", score),
							style = MaterialTheme.typography.titleMedium,
							color = if (hit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
						)
						Spacer(Modifier.width(12.dp))
						Column {
							Text(sentence, style = MaterialTheme.typography.bodyMedium)
							Text(
								stringResource(if (hit) R.string.feature_settings_mega_ai_test_hit else R.string.feature_settings_mega_ai_test_no_hit),
								style = MaterialTheme.typography.labelSmall,
								color = if (hit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					}
				}
			}
		},
		confirmButton = {
			TextButton(
				enabled = text.isNotBlank() && !working,
				onClick = {
					working = true
					missingModel = false
					scope.launch {
						val scores = runCatching { viewModel.teamsDetector.debugScores(text) }.getOrNull()
						missingModel = scores == null
						result = scores
						working = false
					}
				}
			) { Text(stringResource(R.string.feature_settings_mega_ai_test_run)) }
		},
		dismissButton = {
			TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
		}
	)
}

/** Teams-Kanal je Fach hinterlegen */
@Composable
private fun TeamsChannelsGroup(viewModel: SettingsViewModel, channels: Map<String, String>) {
	val scope = rememberCoroutineScope()
	val context = LocalContext.current
	val elements by viewModel.elements.collectAsState()
	val mySubjects by viewModel.mySubjects.collectAsState()
	LaunchedEffect(Unit) { viewModel.loadMySubjects() }
	val schoolByShort = elements[com.sapuseven.untis.core.model.timetable.ElementType.SUBJECT].orEmpty().associateBy { it.shortName }
	val subjects = mySubjects.orEmpty()
		.map { mine -> schoolByShort[mine.shortName]?.takeIf { it.longName.isNotBlank() } ?: mine }
		.distinctBy { it.shortName }
		.sortedBy { it.longName.ifBlank { it.shortName }.lowercase() }
	var editing by remember { mutableStateOf<Pair<String, String>?>(null) }

	PreferenceGroup(stringResource(R.string.feature_settings_mega_ai_category_channels), Modifier.searchTarget(R.string.feature_settings_mega_ai_category_channels)) {
		Text(
			stringResource(R.string.feature_settings_mega_ai_channels_hint),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
		)
		if (mySubjects == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
		else if (subjects.isEmpty()) Text(
			stringResource(R.string.feature_settings_mega_ai_channels_empty),
			modifier = Modifier.padding(16.dp)
		)
		subjects.forEach { subject ->
			val link = channels[subject.shortName]
			val name = subject.longName.ifBlank { subject.shortName }
			ListItem(
				headlineContent = { Text(name) },
				supportingContent = {
					Text(stringResource(if (link != null) R.string.feature_settings_mega_ai_channel_set else R.string.feature_settings_mega_ai_channel_none))
				},
				leadingContent = {
					Icon(
						MegaIcons.Group,
						contentDescription = null,
						tint = if (link != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
					)
				},
				colors = ListItemDefaults.colors(containerColor = Color.Transparent),
				modifier = Modifier.clickable { editing = subject.shortName to name }
			)
		}
	}

	editing?.let { (short, name) ->
		val clipboard = LocalClipboardManager.current
		var input by remember(short) { mutableStateOf(channels[short].orEmpty()) }
		val normalized = TeamsChannels.normalizeLink(input)
		MegaAlertDialog(
			onDismissRequest = { editing = null },
			title = { Text(stringResource(R.string.feature_settings_mega_ai_channel_title, name)) },
			text = {
				Column {
					OutlinedTextField(
						value = input,
						onValueChange = { input = it },
						label = { Text(stringResource(R.string.feature_settings_mega_ai_channel_input)) },
						isError = input.isNotBlank() && normalized == null,
						supportingText = {
							if (input.isNotBlank() && normalized == null) Text(stringResource(R.string.feature_settings_mega_ai_channel_invalid))
						},
						modifier = Modifier.fillMaxWidth(),
						maxLines = 3
					)
					Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						TextButton(onClick = { clipboard.getText()?.text?.let { input = it } }) {
							Text(stringResource(R.string.feature_settings_mega_ai_channel_paste))
						}
						if (normalized != null) TextButton(onClick = { TeamsChannels.open(context, normalized) }) {
							Text(stringResource(R.string.feature_settings_mega_ai_channel_open))
						}
						if (channels[short] != null) TextButton(onClick = {
							scope.launch { viewModel.setTeamsChannel(short, null) }
							editing = null
						}) {
							Text(stringResource(R.string.feature_settings_mega_ai_channel_remove))
						}
					}
				}
			},
			confirmButton = {
				TextButton(
					enabled = normalized != null,
					onClick = {
						scope.launch { viewModel.setTeamsChannel(short, normalized) }
						editing = null
					}
				) { Text(stringResource(R.string.feature_settings_mega_ai_save)) }
			},
			dismissButton = {
				TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) }
			}
		)
	}
}
