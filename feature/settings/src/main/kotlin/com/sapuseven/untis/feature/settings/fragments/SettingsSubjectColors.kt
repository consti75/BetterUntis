package com.sapuseven.untis.feature.settings.fragments

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel

/**
 * Liste aller Fächer der Schule; jedes Fach kann eine eigene Farbe bekommen.
 */
@Composable
fun SettingsSubjectColors(viewModel: SettingsViewModel) {
	val elements by viewModel.elements.collectAsState()
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val colors = TimetableColors.from(settings)

	val subjects = elements[ElementType.SUBJECT].orEmpty()
		.distinctBy { it.shortName }
		.sortedBy { it.longName.ifBlank { it.shortName }.lowercase() }

	var editing by remember { mutableStateOf<Pair<String, String>?>(null) }

	Text(
		stringResource(R.string.feature_settings_mega_subject_colors_hint),
		style = MaterialTheme.typography.bodyMedium,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
	)

	if (subjects.isEmpty()) {
		Text(
			stringResource(R.string.feature_settings_mega_subject_colors_empty),
			modifier = Modifier.padding(16.dp)
		)
	}

	subjects.forEach { subject ->
		val custom = colors.subjectColors[subject.shortName]
		val color = Color(colors.subjectColorFor(subject.shortName))
		ListItem(
			headlineContent = { Text(subject.longName.ifBlank { subject.shortName }) },
			supportingContent = {
				Text(
					subject.shortName + " · " + stringResource(
						if (custom != null) R.string.feature_settings_mega_subject_custom
						else R.string.feature_settings_mega_subject_auto
					)
				)
			},
			leadingContent = { SubjectBadge(subject.shortName, color) },
			modifier = Modifier.clickable {
				editing = subject.shortName to subject.longName.ifBlank { subject.shortName }
			}
		)
	}

	editing?.let { (shortName, longName) ->
		val current = colors.subjectColors[shortName]
		AlertDialog(
			onDismissRequest = { editing = null },
			title = { Text(longName) },
			text = {
				FlowRow(
					horizontalArrangement = Arrangement.spacedBy(8.dp),
					verticalArrangement = Arrangement.spacedBy(8.dp),
				) {
					TimetableColorDefaults.PICKER_COLORS.forEach { argb ->
						val selected = current == argb
						Box(
							modifier = Modifier
								.size(40.dp)
								.clip(CircleShape)
								.background(Color(argb))
								.border(
									width = if (selected) 3.dp else 1.dp,
									color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
									shape = CircleShape
								)
								.clickable {
									viewModel.setSubjectColor(shortName, argb)
									editing = null
								}
						)
					}
				}
			},
			confirmButton = {
				TextButton(onClick = {
					viewModel.setSubjectColor(shortName, null)
					editing = null
				}) { Text(stringResource(R.string.feature_settings_mega_subject_auto)) }
			},
			dismissButton = {
				TextButton(onClick = { editing = null }) {
					Text(stringResource(R.string.feature_settings_mega_cancel))
				}
			}
		)
	}
}

@Composable
private fun SubjectBadge(shortName: String, color: Color) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(width = 48.dp, height = 36.dp)
			.clip(RoundedCornerShape(8.dp))
			.background(color)
	) {
		Text(
			shortName.take(4),
			fontWeight = FontWeight.Bold,
			style = MaterialTheme.typography.labelLarge,
			color = if (color.luminance() > 0.4f) Color.Black else Color.White
		)
	}
}
