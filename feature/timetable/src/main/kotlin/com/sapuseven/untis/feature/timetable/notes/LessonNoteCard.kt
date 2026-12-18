package com.sapuseven.untis.feature.timetable.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.notes.LessonNotes
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.notes.NoteReminder
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.feature.timetable.R
import com.sapuseven.untis.feature.timetable.details.SectionCard
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * Karte „Meine Notiz“ in den Stunden-Details (MEGA Untis): eigene Notiz zu genau dieser Stunde,
 * z. B. „Taschenrechner mitbringen“, auf Wunsch mit Erinnerung. Bleibt auf dem Handy.
 */
@Composable
internal fun LessonNoteCard(
	period: Period,
	note: LessonNote?,
	onSave: (text: String, reminder: NoteReminder) -> Unit,
	onDelete: () -> Unit,
	compactWhenEmpty: Boolean = false,
) {
	var editing by rememberSaveable { mutableStateOf(false) }

	// MEGA Untis: „leere Karten ausblenden“ – ohne Notiz nur ein kleiner Knopf statt einer ganzen Karte
	if (note == null && compactWhenEmpty) {
		androidx.compose.material3.FilledTonalButton(
			onClick = { editing = true },
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
		) {
			Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
			Text(stringResource(R.string.feature_timetable_mega_note_add), Modifier.padding(start = 6.dp))
		}
	} else Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { SectionCard(
		icon = painterResource(R.drawable.feature_timetable_mega_note),
		title = stringResource(R.string.feature_timetable_mega_note_title),
	) {
		if (note == null) {
			Text(
				stringResource(R.string.feature_timetable_mega_note_empty),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			FilledTonalButton(onClick = { editing = true }, modifier = Modifier.padding(top = 8.dp)) {
				Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
				Text(stringResource(R.string.feature_timetable_mega_note_add), Modifier.padding(start = 6.dp))
			}
		} else {
			Text(note.text, style = MaterialTheme.typography.bodyLarge)
			if (note.reminder != NoteReminder.NONE) Text(
				"🔔 " + stringResource(note.reminder.label()),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.primary,
				modifier = Modifier.padding(top = 6.dp)
			)
			Row(Modifier.padding(top = 4.dp)) {
				TextButton(onClick = { editing = true }) {
					Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
					Text(stringResource(R.string.feature_timetable_mega_note_edit), Modifier.padding(start = 6.dp))
				}
				TextButton(onClick = onDelete) { Text(stringResource(R.string.feature_timetable_mega_note_delete)) }
			}
		}
	} }

	if (editing) {
		LessonNoteDialog(
			period = period,
			note = note,
			onDismiss = { editing = false },
			onSave = { text, reminder ->
				onSave(text, reminder)
				editing = false
			}
		)
	}
}

internal fun NoteReminder.label(): Int = when (this) {
	NoteReminder.NONE -> R.string.feature_timetable_mega_note_reminder_none
	NoteReminder.EVENING_BEFORE -> R.string.feature_timetable_mega_note_reminder_evening
	NoteReminder.MORNING -> R.string.feature_timetable_mega_note_reminder_morning
	NoteReminder.BEFORE_LESSON -> R.string.feature_timetable_mega_note_reminder_before
}

@Composable
private fun LessonNoteDialog(
	period: Period,
	note: LessonNote?,
	onDismiss: () -> Unit,
	onSave: (String, NoteReminder) -> Unit,
) {
	var text by rememberSaveable { mutableStateOf(note?.text.orEmpty()) }
	val defaultReminder = if (period.isCancelled()) NoteReminder.NONE else NoteReminder.EVENING_BEFORE
	var reminder by rememberSaveable { mutableStateOf(note?.reminder ?: defaultReminder) }
	val now = remember { Clock.System.now() }
	val zone = TimeZone.currentSystemDefault()

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(if (note == null) R.string.feature_timetable_mega_note_add else R.string.feature_timetable_mega_note_edit)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				OutlinedTextField(
					value = text,
					onValueChange = { text = it.take(1000) },
					placeholder = { Text(stringResource(R.string.feature_timetable_mega_note_hint)) },
					minLines = 3,
					keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
					modifier = Modifier.fillMaxWidth()
				)
				Text(
					stringResource(R.string.feature_timetable_mega_note_reminder),
					style = MaterialTheme.typography.titleSmall,
					modifier = Modifier.padding(top = 4.dp)
				)
				NoteReminder.entries.forEach { option ->
					// Erinnerungen, die schon vorbei wären, ausgrauen
					val time = LessonNotes.reminderTime(
						LessonNote("", period.startDateTime, period.endDateTime, "", text = "", reminder = option)
					)
					val past = time != null && time.toInstant(zone) <= now
					Row(
						verticalAlignment = Alignment.CenterVertically,
						modifier = Modifier
							.fillMaxWidth()
							.selectable(
								selected = reminder == option,
								enabled = !past,
								role = Role.RadioButton,
								onClick = { reminder = option }
							)
					) {
						RadioButton(selected = reminder == option, onClick = null, enabled = !past)
						Text(
							stringResource(option.label()),
							style = MaterialTheme.typography.bodyMedium,
							color = if (past) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
							modifier = Modifier.padding(start = 8.dp)
						)
					}
				}
			}
		},
		confirmButton = {
			TextButton(onClick = { onSave(text.trim(), reminder) }, enabled = text.isNotBlank()) {
				Text(stringResource(R.string.feature_timetable_mega_note_save))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_timetable_mega_note_cancel)) }
		}
	)
}
