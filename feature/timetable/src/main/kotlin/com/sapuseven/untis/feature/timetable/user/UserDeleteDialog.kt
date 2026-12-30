package com.sapuseven.untis.feature.timetable.user

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sapuseven.untis.feature.timetable.R

@Composable
fun UserDeleteDialog(
	onConfirm: () -> Unit,
	onDismiss: () -> Unit
) {
	MegaAlertDialog(
		onDismissRequest = onDismiss,
		confirmButton = {
			MegaTextButton(onClick = onConfirm) {
				Text(stringResource(com.sapuseven.untis.core.ui.R.string.all_delete))
			}
		},
		dismissButton = {
			MegaTextButton(onClick = onDismiss) {
				Text(stringResource(com.sapuseven.untis.core.ui.R.string.all_cancel))
			}
		},
		title = { Text(stringResource(R.string.feature_timetable_dialog_user_delete_title)) },
		text = { Text(stringResource(R.string.feature_timetable_dialog_user_delete_message)) }
	)
}
