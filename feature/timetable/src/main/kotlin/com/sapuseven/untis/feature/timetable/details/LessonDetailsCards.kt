package com.sapuseven.untis.feature.timetable.details

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.common.ClickableUrlText
import com.sapuseven.untis.feature.timetable.R
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter

/**
 * Lehrstoff, Notiz und Hausaufgaben einer Stunde als Karten (MEGA Untis).
 */
@Composable
internal fun LessonExtras(state: LessonDetailsState?, period: Period, modifier: Modifier = Modifier) {
	AnimatedContent(
		targetState = state,
		transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
		contentKey = { it?.javaClass },
		label = "lessonExtras",
		modifier = modifier.fillMaxWidth()
	) { current ->
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 16.dp, vertical = 8.dp)
		) {
			when (current) {
				null, LessonDetailsState.Loading -> SectionCard(
					icon = painterResource(R.drawable.feature_timetable_mega_topic),
					title = stringResource(R.string.feature_timetable_mega_topic),
				) {
					Text(
						stringResource(R.string.feature_timetable_mega_topic_loading),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					Spacer(Modifier.height(10.dp))
					LinearProgressIndicator(Modifier.fillMaxWidth())
				}

				LessonDetailsState.Error -> SectionCard(
					icon = painterResource(R.drawable.feature_timetable_mega_topic),
					title = stringResource(R.string.feature_timetable_mega_topic),
				) {
					Text(
						stringResource(R.string.feature_timetable_mega_topic_error),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}

				is LessonDetailsState.Loaded -> LoadedExtras(current, period)
			}
		}
	}
}

@Composable
private fun LoadedExtras(state: LessonDetailsState.Loaded, period: Period) {
	val details = state.details
	val uriHandler = LocalUriHandler.current

	SectionCard(
		icon = painterResource(R.drawable.feature_timetable_mega_topic),
		title = stringResource(R.string.feature_timetable_mega_topic),
	) {
		val topic = details.topic
		if (topic != null) {
			SelectionContainer {
				ClickableUrlText(topic, style = bodyStyle()) { uriHandler.openUri(it) }
			}
		} else {
			Text(
				stringResource(R.string.feature_timetable_mega_topic_none),
				style = MaterialTheme.typography.bodyMedium,
				fontStyle = FontStyle.Italic,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}

	details.notes?.let { notes ->
		SectionCard(
			icon = painterResource(R.drawable.feature_timetable_info),
			title = stringResource(R.string.feature_timetable_mega_notes),
		) {
			SelectionContainer {
				ClickableUrlText(notes, style = bodyStyle()) { uriHandler.openUri(it) }
			}
		}
	}

	if (details.homeworks.isNotEmpty()) {
		val date = period.startDateTime.date
		val due = details.homeworks.filter { it.due == date }
		val given = details.homeworks.filter { it.due != date && it.assigned == date }
		val other = details.homeworks - due.toSet() - given.toSet()

		SectionCard(
			icon = painterResource(R.drawable.infocenter_homework),
			title = stringResource(R.string.feature_timetable_mega_homework),
			count = details.homeworks.size,
		) {
			var first = true
			listOf(
				R.string.feature_timetable_mega_homework_due_here to due,
				R.string.feature_timetable_mega_homework_given_here to given,
				R.string.feature_timetable_mega_homework_other to other,
			).forEach { (label, items) ->
				if (items.isEmpty()) return@forEach
				if (!first) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
				first = false
				if (label != R.string.feature_timetable_mega_homework_other || due.isNotEmpty() || given.isNotEmpty()) {
					Text(
						stringResource(label),
						style = MaterialTheme.typography.labelLarge,
						color = MaterialTheme.colorScheme.primary,
						modifier = Modifier.padding(bottom = 6.dp)
					)
				}
				items.forEachIndexed { index, hw ->
					if (index > 0) Spacer(Modifier.height(10.dp))
					HomeworkItem(hw, lessonDate = date)
				}
			}
		}
	}
}

@Composable
private fun HomeworkItem(hw: LessonHomework, lessonDate: LocalDate) {
	val uriHandler = LocalUriHandler.current
	Column(Modifier.alpha(if (hw.completed) 0.6f else 1f)) {
		SelectionContainer {
			ClickableUrlText(hw.text, style = bodyStyle()) { uriHandler.openUri(it) }
		}
		hw.remark?.let {
			Text(
				it,
				style = MaterialTheme.typography.bodyMedium,
				fontStyle = FontStyle.Italic,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(top = 4.dp)
			)
		}
		Row(
			horizontalArrangement = Arrangement.spacedBy(6.dp),
			modifier = Modifier.padding(top = 6.dp)
		) {
			hw.due?.takeIf { it != lessonDate }?.let {
				InfoChip(stringResource(R.string.feature_timetable_mega_homework_due, it.pretty()))
			}
			hw.assigned?.takeIf { it != lessonDate && hw.due == lessonDate }?.let {
				InfoChip(stringResource(R.string.feature_timetable_mega_homework_given, it.pretty()))
			}
			if (hw.completed) {
				InfoChip(
					stringResource(R.string.feature_timetable_mega_homework_done),
					container = MaterialTheme.colorScheme.primaryContainer,
					content = MaterialTheme.colorScheme.onPrimaryContainer,
					check = true
				)
			}
		}
	}
}

@Composable
private fun InfoChip(
	text: String,
	container: Color = MaterialTheme.colorScheme.secondaryContainer,
	content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
	check: Boolean = false,
) {
	Surface(shape = RoundedCornerShape(50), color = container) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
		) {
			if (check) {
				Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = content)
				Spacer(Modifier.width(4.dp))
			}
			Text(text, style = MaterialTheme.typography.labelMedium, color = content)
		}
	}
}

@Composable
private fun SectionCard(
	icon: Painter,
	title: String,
	count: Int? = null,
	content: @Composable () -> Unit,
) {
	Card(
		shape = RoundedCornerShape(20.dp),
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(16.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.size(32.dp)
						.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
				) {
					Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
				}
				Spacer(Modifier.width(12.dp))
				Text(
					title,
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.weight(1f)
				)
				count?.let {
					Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
						Text(
							it.toString(),
							style = MaterialTheme.typography.labelMedium,
							color = MaterialTheme.colorScheme.onPrimary,
							modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
						)
					}
				}
			}
			Spacer(Modifier.height(12.dp))
			content()
		}
	}
}

private fun LocalDate.pretty(): String =
	toJavaLocalDate().format(DateTimeFormatter.ofPattern("EEE, dd.MM."))

@Composable
private fun bodyStyle() = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
