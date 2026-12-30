package com.sapuseven.untis.feature.infocenter.pages

import com.sapuseven.untis.core.ui.mega.LocalUnderHeader
import com.sapuseven.untis.core.ui.mega.underHeader
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import androidx.compose.animation.animateColorAsState
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.sapuseven.untis.core.model.grades.OwnExam
import com.sapuseven.untis.core.model.grades.OwnHomework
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
import kotlinx.datetime.minus
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.todayIn
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Hausaufgaben, nach Fälligkeit gruppiert (MEGA Untis) */
/**
 * Hausaufgaben der Schule und selbst eingetragene (MEGA Untis), nach Fälligkeit gruppiert.
 * Eigene Hausaufgaben erscheinen wie bei den Prüfungen erst, wenn die Schul-Liste geladen ist
 * (oder das Laden länger dauert), damit die Liste nicht springt.
 */
@Composable
fun HomeworkList(
	state: EventsUiState,
	colors: TimetableColors,
	onToggleDone: ((Homework) -> Unit)? = null,
	ownHomework: List<OwnHomework> = emptyList(),
	onToggleOwn: ((OwnHomework) -> Unit)? = null,
	onDeleteOwn: ((OwnHomework) -> Unit)? = null,
) {
	var waitedLong by remember { mutableStateOf(false) }
	androidx.compose.runtime.LaunchedEffect(Unit) {
		kotlinx.coroutines.delay(1_500)
		waitedLong = true
	}
	if (state is EventsUiState.Loading && (ownHomework.isEmpty() || !waitedLong)) {
		Box(Modifier.fillMaxSize()) { InfoCenterLoading() }
		return
	}
	val today = today()
	val result = (state as? EventsUiState.Success)?.homework
	val school = result?.getOrNull().orEmpty()
	val error = result?.exceptionOrNull()
	val weekAgo = today.minus(kotlinx.datetime.DatePeriod(days = 7))
	val own = ownHomework.filter { it.due >= today || (!it.done && it.due >= weekAgo) }
	val entries = school.map { HomeworkEntry.School(it) } + own.map { HomeworkEntry.Own(it) }
	val bottom = 8.dp + com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.bottomBarSpace +
		(if (onDeleteOwn != null) 80.dp else 0.dp)

	if (entries.isEmpty()) {
		if (error != null) Box(Modifier.fillMaxSize()) { InfoCenterError(error) }
		else Box(
			Modifier
				.fillMaxSize()
				.padding(start = 32.dp, end = 32.dp, bottom = bottom),
			contentAlignment = Alignment.Center
		) {
			Text(
				stringResource(if (onDeleteOwn != null) R.string.feature_infocenter_mega_homework_empty_own else R.string.feature_infocenter_homework_empty),
				textAlign = TextAlign.Center,
				style = MaterialTheme.typography.bodyLarge
			)
		}
		return
	}

	var deleting by remember { mutableStateOf<OwnHomework?>(null) }
	LazyColumn(
		contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + LocalUnderHeader.current, bottom = bottom),
		verticalArrangement = Arrangement.spacedBy(10.dp),
		modifier = Modifier.fillMaxSize().underHeader()
	) {
		if (error != null) item(key = "error") { InfoCenterError(error) }
		// Erledigte rutschen innerhalb ihres Tages nach unten
		entries.sortedWith(compareBy({ it.due }, { it.done })).groupBy { it.due }.forEach { (due, list) ->
			item(key = "due-$due") { DueHeader(due, today, Modifier.animateItem()) }
			items(list, key = { it.key }) { entry ->
				when (entry) {
					is HomeworkEntry.School -> HomeworkCard(entry.homework, colors, onToggleDone, Modifier.animateItem())
					is HomeworkEntry.Own -> OwnHomeworkCard(
						entry.homework, colors,
						onToggle = { onToggleOwn?.invoke(entry.homework) },
						onDelete = { deleting = entry.homework },
						modifier = Modifier.animateItem()
					)
				}
			}
		}
	}

	deleting?.let { hw ->
		MegaAlertDialog(
			onDismissRequest = { deleting = null },
			title = { Text(stringResource(R.string.feature_infocenter_mega_homework_delete)) },
			text = { Text(stringResource(R.string.feature_infocenter_mega_homework_delete_text)) },
			confirmButton = {
				androidx.compose.material3.TextButton(onClick = {
					onDeleteOwn?.invoke(hw)
					deleting = null
				}) { Text(stringResource(R.string.feature_infocenter_mega_delete)) }
			},
			dismissButton = {
				androidx.compose.material3.TextButton(onClick = { deleting = null }) {
					Text(stringResource(R.string.feature_infocenter_mega_cancel))
				}
			}
		)
	}
}

private sealed interface HomeworkEntry {
	val due: LocalDate
	val done: Boolean
	val key: String

	data class School(val homework: Homework) : HomeworkEntry {
		override val due get() = homework.endDate
		override val done get() = homework.completed
		override val key get() = "hw-${homework.id}"
	}

	data class Own(val homework: OwnHomework) : HomeworkEntry {
		override val due get() = homework.due
		override val done get() = homework.done
		override val key get() = "own-hw-${homework.id}"
	}
}

/** Selbst eingetragene Hausaufgabe: abhaken und löschen */
@Composable
private fun OwnHomeworkCard(
	item: OwnHomework,
	colors: TimetableColors,
	onToggle: () -> Unit,
	onDelete: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val alpha by animateFloatAsState(if (item.done) 0.55f else 1f, label = "ownHomeworkDone")
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer { this.alpha = alpha }
	) {
		Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 14.dp)) {
			SubjectBadge(item.subject, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(
						item.subjectLong.ifBlank { item.subject },
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
					DoneCheck(item.done, onToggle)
				}
				if (item.text.isNotBlank()) LinkifiedText(
					item.text.trim(),
					style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
					maxPreviews = 1,
					modifier = Modifier.padding(top = 6.dp)
				)
				Row(verticalAlignment = Alignment.CenterVertically) {
					Box(Modifier.weight(1f)) { SourceLabel(stringResource(R.string.feature_infocenter_mega_exam_by_me), own = true) }
					androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
						Icon(
							androidx.compose.material.icons.Icons.Outlined.Delete,
							contentDescription = stringResource(R.string.feature_infocenter_mega_homework_delete),
							tint = MaterialTheme.colorScheme.onSurfaceVariant,
							modifier = Modifier.size(20.dp)
						)
					}
				}
			}
		}
	}
}

/** Prüfungen mit Countdown: von der Schule und selbst eingetragene (MEGA Untis) */
@Composable
fun ExamList(
	state: EventsUiState,
	colors: TimetableColors,
	ownExams: List<OwnExam> = emptyList(),
	onDeleteOwn: ((OwnExam) -> Unit)? = null,
) {
	// MEGA Untis: eigene Prüfungen nicht schon vor denen der Schule zeigen (sonst „springt“ die Liste);
	// nur wenn das Laden länger dauert (z. B. ohne Internet), erscheinen die eigenen vorab
	var waitedLong by remember { mutableStateOf(false) }
	androidx.compose.runtime.LaunchedEffect(Unit) {
		kotlinx.coroutines.delay(1_500)
		waitedLong = true
	}
	if (state is EventsUiState.Loading && (ownExams.isEmpty() || !waitedLong)) {
		Box(Modifier.fillMaxSize()) { InfoCenterLoading() }
		return
	}
	val today = today()
	val result = (state as? EventsUiState.Success)?.exams
	val school = result?.getOrNull().orEmpty()
	val error = result?.exceptionOrNull()
	val own = ownExams.filter { it.date >= today }
	val entries = (school.map { ExamEntry.School(it) } + own.map { ExamEntry.Own(it) }).sortedBy { it.date }
	val bottom = 8.dp + com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.bottomBarSpace + 80.dp

	if (entries.isEmpty()) {
		if (error != null) Box(Modifier.fillMaxSize()) { InfoCenterError(error) }
		else Box(
			Modifier
				.fillMaxSize()
				.padding(start = 32.dp, end = 32.dp, bottom = bottom),
			contentAlignment = Alignment.Center
		) {
			Text(
				stringResource(if (onDeleteOwn != null) R.string.feature_infocenter_mega_exams_empty_own else R.string.feature_infocenter_exams_empty),
				textAlign = TextAlign.Center,
				style = MaterialTheme.typography.bodyLarge
			)
		}
		return
	}

	var deleting by remember { mutableStateOf<OwnExam?>(null) }
	LazyColumn(
		contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + LocalUnderHeader.current, bottom = bottom),
		verticalArrangement = Arrangement.spacedBy(10.dp),
		modifier = Modifier.fillMaxSize().underHeader()
	) {
		if (error != null) item(key = "error") { InfoCenterError(error) }
		items(entries, key = { it.key }) { entry ->
			when (entry) {
				is ExamEntry.School -> ExamCard(entry.exam, colors, today, showSource = onDeleteOwn != null, modifier = Modifier.animateItem())
				is ExamEntry.Own -> OwnExamCard(entry.exam, colors, today, onDelete = { deleting = entry.exam }, modifier = Modifier.animateItem())
			}
		}
	}

	deleting?.let { exam ->
		MegaAlertDialog(
			onDismissRequest = { deleting = null },
			title = { Text(stringResource(R.string.feature_infocenter_mega_exam_delete)) },
			text = { Text(stringResource(R.string.feature_infocenter_mega_exam_delete_text)) },
			confirmButton = {
				androidx.compose.material3.TextButton(onClick = {
					onDeleteOwn?.invoke(exam)
					deleting = null
				}) { Text(stringResource(R.string.feature_infocenter_mega_delete)) }
			},
			dismissButton = {
				androidx.compose.material3.TextButton(onClick = { deleting = null }) {
					Text(stringResource(R.string.feature_infocenter_mega_cancel))
				}
			}
		)
	}
}

private sealed interface ExamEntry {
	val date: LocalDate
	val key: String

	data class School(val exam: Exam) : ExamEntry {
		override val date get() = exam.startDateTime.date
		override val key get() = "exam-${exam.id}"
	}

	data class Own(val exam: OwnExam) : ExamEntry {
		override val date get() = exam.date
		override val key get() = "own-${exam.id}"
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
							start = 16.dp, end = 16.dp, top = 8.dp + LocalUnderHeader.current,
							bottom = 8.dp + com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.bottomBarSpace
						),
						verticalArrangement = Arrangement.spacedBy(10.dp),
						modifier = Modifier.fillMaxSize().underHeader()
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
	val date = due.toJavaLocalDate().format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEEdMMMM"))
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
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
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
				// MEGA Untis: Teams-Knopf, wenn der Text auf Teams verweist
				TeamsChip(item.subject?.shortName, remember(item.text, item.remark) { listOfNotNull(item.text, item.remark) })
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
private fun ExamCard(item: Exam, colors: TimetableColors, today: LocalDate, showSource: Boolean = false, modifier: Modifier = Modifier) {
	val days = today.daysUntil(item.startDateTime.date)
	val subjectName = item.subject?.longName?.ifBlank { null } ?: item.subject?.shortName
	val title = item.name?.takeIf { it.isNotBlank() } ?: subjectName ?: stringResource(R.string.feature_infocenter_exam)
	val start = item.startDateTime.toJavaLocalDateTime()
	val end = item.endDateTime.toJavaLocalDateTime()
	val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = modifier.fillMaxWidth()
	) {
		Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
			SubjectBadge(item.subject, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
				if (subjectName != null && subjectName != title)
					Text(subjectName, style = MaterialTheme.typography.bodyMedium)
				Text(
					start.format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEdMMMyyyy")) + " · " + start.format(time) + " – " + end.format(time),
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
				if (showSource) SourceLabel(stringResource(R.string.feature_infocenter_mega_exam_by_teacher), own = false)
			}
			Spacer(Modifier.width(8.dp))
			CountdownChip(days)
		}
	}
}

@Composable
private fun OwnExamCard(item: OwnExam, colors: TimetableColors, today: LocalDate, onDelete: () -> Unit, modifier: Modifier = Modifier) {
	val days = today.daysUntil(item.date)
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = modifier.fillMaxWidth()
	) {
		Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
			SubjectBadge(item.subject, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Text(stringResource(item.type.examLabel()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
				Text(item.subjectLong.ifBlank { item.subject }, style = MaterialTheme.typography.bodyMedium)
				Text(
					item.date.toJavaLocalDate().format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEdMMMyyyy")),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp)
				)
				if (item.note.isNotBlank()) Text(
					item.note,
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(top = 4.dp)
				)
				SourceLabel(stringResource(R.string.feature_infocenter_mega_exam_by_me), own = true)
			}
			Column(horizontalAlignment = Alignment.End) {
				CountdownChip(days)
				androidx.compose.material3.IconButton(onClick = onDelete) {
					Icon(
						androidx.compose.material.icons.Icons.Outlined.Delete,
						contentDescription = stringResource(R.string.feature_infocenter_mega_exam_delete),
						tint = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
		}
	}
}

/** Kleiner Hinweis, wer die Prüfung eingetragen hat */
@Composable
private fun SourceLabel(text: String, own: Boolean) {
	Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
		Box(
			Modifier
				.size(6.dp)
				.background(if (own) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary, CircleShape)
		)
		Text(
			text,
			style = MaterialTheme.typography.labelSmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(start = 6.dp)
		)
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
private fun SubjectBadge(subject: Element?, colors: TimetableColors) = SubjectBadge(subject?.shortName, colors)

@Composable
internal fun SubjectBadge(shortName: String?, colors: TimetableColors) {
	val color = Color(colors.subjectColorFor(shortName))
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(46.dp)
			.background(color, RoundedCornerShape(12.dp))
	) {
		Text(
			text = shortName?.take(4) ?: "?",
			style = MaterialTheme.typography.titleSmall,
			fontWeight = FontWeight.Bold,
			maxLines = 1,
			color = if (color.luminance() > 0.5f) Color.Black else Color.White
		)
	}
}

private fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault())
