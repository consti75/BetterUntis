package com.sapuseven.untis.core.ui.report

import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * Fenster zum Senden eines Fehlerberichts.
 * @param afterCrash `true`, wenn die App beim letzten Mal abgestürzt ist (anderer Titel/Text)
 */
@Composable
fun ErrorReportDialog(
	afterCrash: Boolean,
	onDismiss: () -> Unit,
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var description by rememberSaveable { mutableStateOf("") }
	var includeTechnical by rememberSaveable { mutableStateOf(true) }
	var sending by rememberSaveable { mutableStateOf(false) }

	fun send(viaEmail: Boolean) {
		if (sending) return
		sending = true
		scope.launch {
			val report = ErrorReport.build(context, description, includeTechnical)
			ErrorReport.markCrashSeen(context)
			runCatching { ErrorReport.send(context, report, viaEmail) }
			sending = false
			onDismiss()
		}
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
				Text(stringResource(if (afterCrash) R.string.core_ui_report_crash_text else R.string.core_ui_report_text))
				OutlinedTextField(
					value = description,
					onValueChange = { description = it },
					label = { Text(stringResource(R.string.core_ui_report_description)) },
					placeholder = { Text(stringResource(R.string.core_ui_report_description_hint)) },
					minLines = 3,
					modifier = Modifier
						.fillMaxWidth()
						.heightIn(max = 220.dp)
				)
				Row(
					verticalAlignment = Alignment.CenterVertically,
					modifier = Modifier
						.fillMaxWidth()
						.clickable { includeTechnical = !includeTechnical }
				) {
					Checkbox(checked = includeTechnical, onCheckedChange = { includeTechnical = it })
					Text(stringResource(R.string.core_ui_report_include_technical), style = MaterialTheme.typography.bodyMedium)
				}
				Text(
					stringResource(R.string.core_ui_report_privacy),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		},
		confirmButton = {
			Row {
				if (ErrorReport.developerEmail.isNotBlank())
					TextButton(onClick = { send(viaEmail = true) }, enabled = !sending) {
						Text(stringResource(R.string.core_ui_report_send_email))
					}
				TextButton(onClick = { send(viaEmail = false) }, enabled = !sending) {
					Text(stringResource(R.string.core_ui_report_send))
				}
			}
		},
		dismissButton = {
			TextButton(onClick = {
				if (afterCrash) ErrorReport.markCrashSeen(context)
				onDismiss()
			}) {
				Text(stringResource(if (afterCrash) R.string.core_ui_report_not_now else R.string.core_ui_report_cancel))
			}
		}
	)
}
