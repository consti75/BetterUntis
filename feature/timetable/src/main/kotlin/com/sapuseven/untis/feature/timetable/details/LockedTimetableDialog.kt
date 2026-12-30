package com.sapuseven.untis.feature.timetable.details

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.timetable.TimetableAccess
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.feature.timetable.R

/**
 * MEGA Untis: Nachfrage, bevor ein gesperrter (und deshalb leerer) Stundenplan einer Lehrkraft,
 * Klasse oder eines Raums geöffnet wird. Mit Zugriff öffnet er sich ohne diese Nachfrage.
 */
@Composable
internal fun LockedTimetableDialog(
	element: Element,
	access: TimetableAccess,
	onDismiss: () -> Unit,
	onOpen: () -> Unit,
) {
	val name = (if (element.type == ElementType.TEACHER) element.longName else element.shortName).ifBlank { element.shortName }
	MegaAlertDialog(
		onDismissRequest = onDismiss,
		icon = { Icon(Icons.Outlined.Lock, null, Modifier.size(24.dp)) },
		title = { Text(stringResource(R.string.feature_timetable_mega_locked_title, name)) },
		text = {
			Text(
				stringResource(
					if (access == TimetableAccess.LOCKED) R.string.feature_timetable_mega_locked_text
					else R.string.feature_timetable_mega_locked_text_empty
				)
			)
		},
		dismissButton = { MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_timetable_no)) } },
		confirmButton = { MegaTextButton(onClick = onOpen) { Text(stringResource(R.string.feature_timetable_yes)) } },
	)
}
