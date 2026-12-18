package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R

/**
 * MEGA Untis: Blöcke der Stunden-Details anordnen (Pfeile) und ein-/ausblenden (Häkchen).
 * Wird aus den Einstellungen und direkt aus den Stunden-Details geöffnet.
 */
@Composable
fun DetailsLayoutDialog(
	initial: DetailsLayout,
	initialHideEmpty: Boolean,
	onDismiss: () -> Unit,
	onSave: (DetailsLayout, Boolean) -> Unit,
) {
	var layout by remember { mutableStateOf(initial) }
	var hideEmpty by remember { mutableStateOf(initialHideEmpty) }

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.core_ui_mega_details_layout_title)) },
		text = {
			Column {
				Text(
					stringResource(R.string.core_ui_mega_details_layout_hint),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(bottom = 8.dp)
				)
				LazyColumn(Modifier.heightIn(max = 380.dp)) {
					items(layout.order, key = { it.name }) { block ->
						val index = layout.order.indexOf(block)
						val shown = block !in layout.hidden
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier
								.animateItem()
								.fillMaxWidth()
						) {
							Checkbox(checked = shown, onCheckedChange = { layout = layout.toggle(block) })
							Text(
								stringResource(block.label),
								style = MaterialTheme.typography.bodyLarge,
								textDecoration = if (shown) null else TextDecoration.LineThrough,
								modifier = Modifier
									.weight(1f)
									.alpha(if (shown) 1f else 0.5f)
							)
							IconButton(onClick = { layout = layout.move(block, -1) }, enabled = index > 0) {
								Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.core_ui_mega_details_layout_up))
							}
							IconButton(onClick = { layout = layout.move(block, 1) }, enabled = index < layout.order.lastIndex) {
								Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.core_ui_mega_details_layout_down))
							}
						}
					}
				}
				HorizontalDivider(Modifier.padding(vertical = 8.dp))
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.SpaceBetween,
					modifier = Modifier
						.fillMaxWidth()
						.toggleable(value = hideEmpty, role = Role.Switch, onValueChange = { hideEmpty = it })
						.padding(vertical = 4.dp)
				) {
					Column(Modifier.weight(1f)) {
						Text(stringResource(R.string.core_ui_mega_details_layout_hide_empty), style = MaterialTheme.typography.bodyLarge)
						Text(
							stringResource(R.string.core_ui_mega_details_layout_hide_empty_desc),
							style = MaterialTheme.typography.bodySmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
					Spacer(Modifier.width(12.dp))
					Switch(checked = hideEmpty, onCheckedChange = null)
				}
				TextButton(
					onClick = {
						layout = DetailsLayout()
						hideEmpty = false
					},
					enabled = !layout.isDefault() || hideEmpty,
					modifier = Modifier.padding(top = 4.dp)
				) {
					Text(stringResource(R.string.core_ui_mega_details_layout_reset))
				}
			}
		},
		confirmButton = {
			TextButton(onClick = { onSave(layout, hideEmpty); onDismiss() }) {
				Text(stringResource(R.string.core_ui_mega_details_layout_save))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.core_ui_mega_details_layout_cancel))
			}
		}
	)
}
