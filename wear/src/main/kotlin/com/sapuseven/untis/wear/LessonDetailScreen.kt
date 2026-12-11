package com.sapuseven.untis.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.CheckboxButton
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearHomework
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearPayload
import com.sapuseven.untis.wear.Schedule.localDate

/**
 * Detailseite einer Stunde auf der Uhr (MEGA Untis): voller Text, Lehrkraft, Raum,
 * Lehrstoff und Hausaufgaben – wie die Stunden-Details am Handy.
 */
@Composable
fun LessonDetailScreen(payload: WearPayload, day: WearDay, lesson: WearLesson) {
	val context = LocalContext.current
	val allDetails by WatchStore.details.collectAsState()
	val state = allDetails[WatchStore.detailKey(day.date, lesson.id)]
	val listState = rememberScalingLazyListState()

	LaunchedEffect(day.date, lesson.id) {
		WatchStore.requestDetails(context, day.date, lesson.id)
	}

	val background = lesson.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primaryContainer
	val content = lesson.color?.let { Color(Schedule.onColor(it)) } ?: MaterialTheme.colorScheme.onPrimaryContainer

	ScreenScaffold(scrollState = listState) { padding ->
		ScalingLazyColumn(
			state = listState,
			contentPadding = padding,
			verticalArrangement = Arrangement.spacedBy(6.dp),
			modifier = Modifier.fillMaxSize()
		) {
			// Kopf: Fach in seiner Farbe
			item {
				Column(
					horizontalAlignment = Alignment.CenterHorizontally,
					modifier = Modifier
						.fillMaxWidth()
						.background(background, RoundedCornerShape(20.dp))
						.padding(horizontal = 12.dp, vertical = 10.dp)
				) {
					Text(
						text = lesson.subjectLong.ifBlank { lesson.title },
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						color = content,
						textAlign = TextAlign.Center,
					)
					Text(
						text = (day.localDate()?.let { Schedule.shortDate(it) + " · " } ?: "") + "${lesson.start}–${lesson.end}",
						style = MaterialTheme.typography.labelSmall,
						color = content.copy(alpha = 0.85f),
					)
					Schedule.stateLabel(LocalContext.current, lesson.state)?.let {
						Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = content)
					}
				}
			}

			lesson.teachersLong.ifBlank { lesson.teachers }.takeIf { it.isNotBlank() }?.let {
				item { DetailRow(stringResource(R.string.wear_teacher), it) }
			}
			lesson.roomsLong.ifBlank { lesson.rooms }.takeIf { it.isNotBlank() }?.let {
				item { DetailRow(stringResource(R.string.wear_room), it) }
			}

			// Infotexte vollständig (z. B. Vertretungstext)
			lesson.infoTexts.ifEmpty { listOfNotNull(lesson.info) }.forEach { info ->
				item { DetailBlock(title = stringResource(R.string.wear_info), text = info) }
			}

			item { ListHeader { Text(stringResource(R.string.wear_topic), style = MaterialTheme.typography.labelMedium) } }
			when (state) {
				null, WatchStore.DetailState.Loading -> item {
					Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
						CircularProgressIndicator(modifier = Modifier.size(20.dp))
						Spacer(Modifier.width(8.dp))
						Text(stringResource(R.string.wear_loading_from_phone), style = MaterialTheme.typography.bodySmall)
					}
				}

				WatchStore.DetailState.Failed -> {
					item {
						Text(
							stringResource(R.string.wear_phone_unreachable),
							style = MaterialTheme.typography.bodySmall,
							textAlign = TextAlign.Center,
							modifier = Modifier.fillMaxWidth()
						)
					}
					item {
						Button(onClick = { WatchStore.requestDetails(context, day.date, lesson.id, force = true) }) {
							Text(stringResource(R.string.wear_retry))
						}
					}
				}

				is WatchStore.DetailState.Loaded -> {
					val details = state.details
					item {
						DetailBlock(
							title = null,
							text = details.topic ?: stringResource(R.string.wear_no_topic),
							muted = details.topic == null,
						)
					}
					details.notes?.let { notes ->
						item { DetailBlock(title = stringResource(R.string.wear_teacher_note), text = notes) }
					}
					if (details.homeworks.isNotEmpty()) {
						item { ListHeader { Text(stringResource(R.string.wear_homework), style = MaterialTheme.typography.labelMedium) } }
						details.homeworks.forEach { hw ->
							item { DetailHomework(hw) { done -> WatchStore.setHomeworkDone(context, hw.id, done) } }
						}
					}
				}
			}
		}
	}
}

@Composable
private fun DetailRow(label: String, value: String) {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
			.padding(horizontal = 12.dp, vertical = 6.dp)
	) {
		Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		Text(value, style = MaterialTheme.typography.bodyMedium)
	}
}

@Composable
private fun DetailBlock(title: String?, text: String, muted: Boolean = false) {
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
			.padding(horizontal = 12.dp, vertical = 8.dp)
	) {
		title?.let {
			Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
		}
		Text(
			text,
			style = MaterialTheme.typography.bodyMedium,
			fontStyle = if (muted) FontStyle.Italic else FontStyle.Normal,
			color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
		)
	}
}

@Composable
private fun DetailHomework(hw: WearHomework, onChange: (Boolean) -> Unit) {
	CheckboxButton(
		checked = hw.completed,
		onCheckedChange = onChange,
		label = {
			Text(
				hw.text,
				maxLines = 12,
				textDecoration = if (hw.completed) TextDecoration.LineThrough else null,
			)
		},
		secondaryLabel = { Text(hw.subject, maxLines = 2) },
		modifier = Modifier.fillMaxWidth()
	)
}
