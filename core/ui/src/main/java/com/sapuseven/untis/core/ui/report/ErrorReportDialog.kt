package com.sapuseven.untis.core.ui.report

import com.sapuseven.untis.core.ui.mega.MegaFilterChip
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaTextField
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import kotlinx.coroutines.launch

/**
 * Fenster zum Senden eines Fehlerberichts oder einer Idee an den Entwickler.
 * @param afterCrash `true`, wenn die App beim letzten Mal abgestürzt ist (anderer Titel/Text)
 */
@Composable
fun ErrorReportDialog(
	afterCrash: Boolean,
	onDismiss: () -> Unit,
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var idea by rememberSaveable { mutableStateOf(false) }
	var description by rememberSaveable { mutableStateOf("") }
	var includeTechnical by rememberSaveable { mutableStateOf(true) }
	var sending by rememberSaveable { mutableStateOf(false) }
	var showReport by rememberSaveable { mutableStateOf(false) }
	var attachment by rememberSaveable { mutableStateOf<String?>(null) }
	val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
		if (uri != null) attachment = uri.toString()
	}

	fun send(viaEmail: Boolean) {
		if (sending) return
		sending = true
		scope.launch {
			val report = ErrorReport.build(context, description, includeTechnical && !idea, idea)
			ErrorReport.markCrashSeen(context)
			runCatching { ErrorReport.send(context, report, viaEmail, attachment?.toUri(), idea) }
			sending = false
			onDismiss()
		}
	}

	// Vorschau: genau der Text, der verschickt wird
	var preview by remember { mutableStateOf("") }
	LaunchedEffect(showReport, description, includeTechnical, idea) {
		if (showReport) preview = ErrorReport.build(context, description, includeTechnical && !idea, idea)
	}

	MegaAlertDialog(
		onDismissRequest = {
			if (afterCrash) ErrorReport.markCrashSeen(context)
			onDismiss()
		},
		title = {
			Text(stringResource(if (afterCrash) R.string.core_ui_report_crash_title else R.string.core_ui_report_title))
		},
		text = {
			Column(
				modifier = Modifier.verticalScroll(rememberScrollState()),
				verticalArrangement = Arrangement.spacedBy(12.dp)
			) {
				Text(stringResource(if (afterCrash) R.string.core_ui_report_crash_text else R.string.core_ui_report_text_dev))
				if (!afterCrash) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					MegaFilterChip(selected = !idea, onClick = { idea = false }, label = { Text(stringResource(R.string.core_ui_report_kind_bug)) })
					MegaFilterChip(selected = idea, onClick = { idea = true }, label = { Text(stringResource(R.string.core_ui_report_kind_idea)) })
				}
				MegaTextField(
					value = description,
					onValueChange = { description = it },
					label = { Text(stringResource(if (idea) R.string.core_ui_report_description_idea else R.string.core_ui_report_description)) },
					placeholder = { if (!idea) Text(stringResource(R.string.core_ui_report_description_hint)) },
					minLines = 3,
					modifier = Modifier
						.fillMaxWidth()
						.heightIn(max = 220.dp)
				)
				if (!idea) Row(
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.fillMaxWidth()
						.clickable { includeTechnical = !includeTechnical }
				) {
					Checkbox(checked = includeTechnical, onCheckedChange = { includeTechnical = it })
					Text(stringResource(R.string.core_ui_report_include_technical), style = MaterialTheme.typography.bodyMedium)
				}
				Row(verticalAlignment = Alignment.CenterVertically) {
					MegaTextButton(onClick = { picker.launch("image/*") }) {
						Text(stringResource(if (attachment == null) R.string.core_ui_report_attach else R.string.core_ui_report_attached))
					}
					if (attachment != null) MegaTextButton(onClick = { attachment = null }) {
						Text(stringResource(R.string.core_ui_report_attach_remove))
					}
				}
				MegaTextButton(onClick = { showReport = !showReport }) {
					Text(stringResource(if (showReport) R.string.core_ui_report_hide else R.string.core_ui_report_show))
				}
				if (showReport) Text(
					preview,
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())
				)
				Text(
					stringResource(R.string.core_ui_report_privacy),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
				MegaTextButton(onClick = { send(viaEmail = false) }, enabled = !sending) {
					Text(stringResource(R.string.core_ui_report_share_other))
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = { send(viaEmail = true) }, enabled = !sending) {
				Text(stringResource(R.string.core_ui_report_send_developer))
			}
		},
		dismissButton = {
			MegaTextButton(onClick = {
				if (afterCrash) ErrorReport.markCrashSeen(context)
				onDismiss()
			}) {
				Text(stringResource(if (afterCrash) R.string.core_ui_report_not_now else R.string.core_ui_report_cancel))
			}
		}
	)
}
