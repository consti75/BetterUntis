package com.sapuseven.untis.core.ui.changelog

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

/**
 * Zeigt Versionen aus dem eingebauten Versionsverlauf (neueste oben).
 * [afterUpdate] = true: Fenster nach einem Update („Was ist neu?“), sonst der komplette Verlauf.
 */
@Composable
fun WhatsNewDialog(
	entries: List<ChangelogEntry>,
	afterUpdate: Boolean,
	onDismiss: () -> Unit,
) {
	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = {
			Text(stringResource(if (afterUpdate) R.string.core_ui_whats_new_title else R.string.core_ui_whats_new_history))
		},
		text = {
			Column(
				verticalArrangement = Arrangement.spacedBy(16.dp),
				modifier = Modifier
					.heightIn(max = 440.dp)
					.verticalScroll(rememberScrollState())
			) {
				if (afterUpdate && entries.size > 1) {
					Text(
						stringResource(R.string.core_ui_whats_new_since, entries.size),
						style = MaterialTheme.typography.bodySmall
					)
				}
				entries.forEach { ChangelogVersion(it) }
			}
		},
		confirmButton = {
			MegaTextButton(onClick = onDismiss) {
				Text(stringResource(if (afterUpdate) R.string.core_ui_whats_new_ok else R.string.core_ui_button_ok))
			}
		}
	)
}

@Composable
fun ChangelogVersion(entry: ChangelogEntry, modifier: Modifier = Modifier) {
	Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Text(
			stringResource(R.string.core_ui_whats_new_version, entry.version),
			style = MaterialTheme.typography.titleSmall,
			fontWeight = FontWeight.SemiBold,
			color = MaterialTheme.colorScheme.primary
		)
		stringArrayResource(entry.items).forEach { item ->
			Row {
				Text("•", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
				Text(item, style = MaterialTheme.typography.bodyMedium)
			}
		}
	}
}
