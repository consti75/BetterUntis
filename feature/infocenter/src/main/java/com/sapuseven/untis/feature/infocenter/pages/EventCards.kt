package com.sapuseven.untis.feature.infocenter.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.Exam
import com.sapuseven.untis.core.model.timetable.Homework
import com.sapuseven.untis.core.ui.common.LinkifiedText
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.infocenter.R
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.todayIn
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Hausaufgaben, nach Fälligkeit gruppiert (MEGA Untis) */
@Composable
fun HomeworkList(state: EventsUiState, colors: TimetableColors, onToggleDone: ((Homework) -> Unit)? = null) {
	EventList(state, empty = R.string.feature_infocenter_homework_empty, result = { it.homework }) { homework ->
		val today = today()
		// Erledigte rutschen innerhalb ihres Tages nach unten
		homework.sortedWith(compareBy({ it.endDate }, { it.completed })).groupBy { it.endDate }.forEach { (due, list) ->
			item(key = "due-$due") { DueHeader(due, today, Modifier.animateItem()) }
			items(list, key = { "hw-${it.id}" }) { HomeworkCard(it, colors, onToggleDone, Modifier.animateItem()) }
		}
	}
}

/** Prüfungen mit Countdown (MEGA Untis) */
@Composable
fun ExamList(state: EventsUiState, colors: TimetableColors) {
	EventList(state, empty = R.string.feature_infocenter_exams_empty, result = { it.exams }) { exams ->
		val today = today()
		items(exams.sortedBy { it.startDateTime }, key = { "exam-${it.id}" }) { ExamCard(it, colors, today) }
	}
}

@Composable
private fun <T> EventList(
	state: EventsUiState,
	empty: Int,
	result: (EventsUiState.Success) -> Result<List<T>>,
	content: androidx.compose.foundation.lazy.LazyListScope.(List<T>) -> Unit,
) {
	when (state) {
		EventsUiState.Loading -> Box(Modifier.fillMaxSize()) { InfoCenterLoading() }
		is EventsUiState.Success -> result(state).fold(
			onSuccess = { list ->
				if (list.isEmpty()) {
					Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
						Text(stringResource(empty), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
					}
				} else {
					LazyColumn(
						contentPadding = PaddingValues(
							start = 16.dp, end = 16.dp, top = 8.dp,
							bottom = 8.dp + com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.bottomBarSpace
						),
						verticalArrangement = Arrangement.spacedBy(10.dp),
						modifier = Modifier.fillMaxSize()
					) { content(list) }
				}
			},
			onFailure = { Box(Modifier.fillMaxSize()) { InfoCenterError(it) } }
		)
	}
}

@Composable
private fun DueHeader(due: LocalDate, today: LocalDate, modifier: Modifier = Modifier) {
	val days = today.daysUntil(due)
	val date = due.toJavaLocalDate().format(DateTimeFormatter.ofPattern("EEEE, d. MMMM"))
	Text(
		text = when (days) {
			0 -> stringResource(R.string.feature_infocenter_mega_due_today)
			1 -> stringResource(R.string.feature_infocenter_mega_due_tomorrow)
			else -> stringResource(R.string.feature_infocenter_mega_due_on, date)
		},
		style = MaterialTheme.typography.titleSmall,
		color = if (days <= 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
		fontWeight = FontWeight.Bold,
		modifier = modifier.padding(top = 12.dp, bottom = 2.dp, start = 4.dp)
	)
}

@Composable
private fun HomeworkCard(
	item: Homework,
	colors: TimetableColors,
	onToggleDone: ((Homework) -> Unit)? = null,
	modifier: Modifier = Modifier,
) {
	val alpha by animateFloatAsState(if (item.completed) 0.55f else 1f, label = "homeworkDone")
	Card(
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer { this.alpha = alpha }
	) {
		Row(Modifier.padding(14.dp)) {
			SubjectBadge(item.subject, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(
						text = item.subject?.longName?.ifBlank { item.subject?.shortName }
							?: stringResource(R.string.feature_infocenter_mega_unknown_subject),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
					if (onToggleDone != null) {
						DoneCheck(item.completed) { onToggleDone(item) }
					} else if (item.completed) {
						Text(
							stringResource(R.string.feature_infocenter_mega_done),
							style = MaterialTheme.typography.labelMedium,
							color = MaterialTheme.colorScheme.primary
						)
					}
				}
				item.teachers.takeIf { it.isNotEmpty() }?.let { teachers ->
					Text(
						teachers.joinToString { it.shortName },
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				if (item.text.isNotBlank()) {
					LinkifiedText(
						item.text.trim(),
						style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
						maxPreviews = 1,
						modifier = Modifier.padding(top = 6.dp)
					)
				}
				item.remark?.let {
					Text(
						it,
						style = MaterialTheme.typography.bodyMedium,
						fontStyle = FontStyle.Italic,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(top = 4.dp)
					)
				}
				if (item.attachments.isNotEmpty()) {
					Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
						Icon(painterResource(R.drawable.feature_infocenter_attachments), null, Modifier.size(16.dp))
						Text(
							pluralStringResource(R.plurals.feature_infocenter_mega_attachments, item.attachments.size, item.attachments.size),
							style = MaterialTheme.typography.labelMedium,
							modifier = Modifier.padding(start = 4.dp)
						)
					}
				}
			}
		}
	}
}

@Composable
private fun ExamCard(item: Exam, colors: TimetableColors, today: LocalDate) {
	val days = today.daysUntil(item.startDateTime.date)
	val subjectName = item.subject?.longName?.ifBlank { null } ?: item.subject?.shortName
	val title = item.name?.takeIf { it.isNotBlank() } ?: subjectName ?: stringResource(R.string.feature_infocenter_exam)
	val start = item.startDateTime.toJavaLocalDateTime()
	val end = item.endDateTime.toJavaLocalDateTime()
	val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

	Card(
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
		modifier = Modifier.fillMaxWidth()
	) {
		Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
			SubjectBadge(item.subject, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
				if (subjectName != null && subjectName != title)
					Text(subjectName, style = MaterialTheme.typography.bodyMedium)
				Text(
					start.format(DateTimeFormatter.ofPattern("EEE, d. MMM yyyy")) + " · " + start.format(time) + " – " + end.format(time),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp)
				)
				val extra = (item.rooms.map { it.shortName } + item.teachers.map { it.shortName }).joinToString(" · ")
				if (extra.isNotBlank())
					Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
				item.text?.takeIf { it.isNotBlank() }?.let {
					LinkifiedText(
						it,
						style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
						maxPreviews = 1,
						modifier = Modifier.padding(top = 4.dp)
					)
				}
			}
			Spacer(Modifier.width(8.dp))
			CountdownChip(days)
		}
	}
}

@Composable
private fun CountdownChip(days: Int) {
	val soon = days <= 3
	Surface(
		shape = RoundedCornerShape(50),
		color = if (soon) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
	) {
		Text(
			text = when {
				days <= 0 -> stringResource(R.string.feature_infocenter_mega_today)
				days == 1 -> stringResource(R.string.feature_infocenter_mega_tomorrow)
				else -> stringResource(R.string.feature_infocenter_mega_in_days, days)
			},
			style = MaterialTheme.typography.labelMedium,
			color = if (soon) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
		)
	}
}

/** Runder Haken zum Abhaken einer Hausaufgabe */
@Composable
private fun DoneCheck(done: Boolean, onClick: () -> Unit) {
	val haptics = LocalHapticFeedback.current
	val container by animateColorAsState(
		if (done) MaterialTheme.colorScheme.primary else Color.Transparent, label = "doneContainer"
	)
	val border by animateColorAsState(
		if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "doneBorder"
	)
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.clip(RoundedCornerShape(50))
			.clickable(role = Role.Checkbox) {
				haptics.performHapticFeedback(HapticFeedbackType.LongPress)
				onClick()
			}
			.semantics { stateDescription = if (done) "✓" else "" }
			.padding(horizontal = 6.dp, vertical = 4.dp)
	) {
		if (done) Text(
			stringResource(R.string.feature_infocenter_mega_done),
			style = MaterialTheme.typography.labelMedium,
			color = MaterialTheme.colorScheme.primary,
			modifier = Modifier.padding(end = 6.dp)
		)
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(26.dp)
				.background(container, CircleShape)
				.border(2.dp, border, CircleShape)
		) {
			androidx.compose.animation.AnimatedVisibility(
				visible = done,
				enter = scaleIn() + fadeIn(),
				exit = scaleOut() + fadeOut()
			) {
				Icon(
					Icons.Outlined.Check,
					contentDescription = stringResource(R.string.feature_infocenter_mega_mark_done),
					tint = MaterialTheme.colorScheme.onPrimary,
					modifier = Modifier.size(18.dp)
				)
			}
		}
	}
}

/** Farbiges Kästchen mit dem Fach-Kürzel (Farbe wie im Stundenplan) */
@Composable
private fun SubjectBadge(subject: Element?, colors: TimetableColors) {
	val color = Color(colors.subjectColorFor(subject?.shortName))
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(46.dp)
			.background(color, RoundedCornerShape(12.dp))
	) {
		Text(
			text = subject?.shortName?.take(4) ?: "?",
			style = MaterialTheme.typography.titleSmall,
			fontWeight = FontWeight.Bold,
			maxLines = 1,
			color = if (color.luminance() > 0.5f) Color.Black else Color.White
		)
	}
}

private fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault())
