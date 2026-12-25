package com.sapuseven.untis.feature.timetable.details

import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import com.sapuseven.untis.core.ai.TeamsPlacement
import com.sapuseven.untis.core.ui.mega.DetailsBlock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.InfoTextType
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.common.LinkifiedText
import com.sapuseven.untis.feature.timetable.R
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter

/**
 * MEGA Untis: Texte einer Stunde, in denen Teams erwähnt sein könnte (Schlüssel → Text).
 * Schlüssel: "info:<n>", "topic", "notes", "hw:<id>".
 */
internal fun teamsTexts(period: Period, state: LessonDetailsState?): Map<String, String> {
	val map = LinkedHashMap<String, String>()
	period.infoTexts.forEachIndexed { index, info -> if (info.text.isNotBlank()) map["info:$index"] = info.text }
	(state as? LessonDetailsState.Loaded)?.details?.let { details ->
		details.topic?.let { map["topic"] = it }
		details.notes?.let { map["notes"] = it }
		details.homeworks.forEach { map["hw:${it.id}"] = it.text }
	}
	return map
}

/** Kurzname des Fachs (für Teams-Kanal und -Einstellung) */
internal fun Period.teamsSubject(): String? =
	elements.filter { it.type == com.sapuseven.untis.core.model.timetable.ElementType.SUBJECT }
		.let { all -> all.firstOrNull { !it.replaced } ?: all.firstOrNull() }?.shortName

/**
 * Hinweise (z. B. Vertretungstext) mit ihrem Teams-Schlüssel – ohne Text, der schon als Notiz der
 * Lehrkraft erscheint. Während des Ladens allgemeine Stunden-Infos zurückhalten (meist die spätere Notiz).
 */
internal fun visibleInfos(period: Period, state: LessonDetailsState?): List<Pair<String, String>> {
	val all = period.infoTexts.mapIndexedNotNull { index, info ->
		info.takeIf { it.text.isNotBlank() }?.let { Triple("info:$index", it.text, it.type) }
	}
	return when (state) {
		is LessonDetailsState.Loaded -> all.filterNot { isSameText(it.second, state.details.notes) }
		LessonDetailsState.Error -> all
		else -> all.filter { it.third != InfoTextType.PERIOD_INFO }
	}.map { it.first to it.second }
}

/** Schlüssel der Texte, die gerade wirklich in einer Karte zu sehen sind */
internal fun shownTeamsKeys(period: Period, state: LessonDetailsState?, blocks: Collection<DetailsBlock>): Set<String> {
	val keys = HashSet<String>()
	if (DetailsBlock.INFO in blocks) visibleInfos(period, state).forEach { keys += it.first }
	(state as? LessonDetailsState.Loaded)?.details?.let { details ->
		if (DetailsBlock.TOPIC in blocks && details.topic != null) keys += "topic"
		if (DetailsBlock.TEACHER_NOTE in blocks && details.notes != null) keys += "notes"
		if (DetailsBlock.HOMEWORK in blocks) details.homeworks.forEach { keys += "hw:${it.id}" }
	}
	return keys
}

private val BlockPadding = Modifier

/** MEGA Untis: Block steht neben anderen in einer Zeile → Karte so hoch wie die höchste der Zeile */
internal val LocalFillBlockHeight = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
internal fun Modifier.fillBlockHeight(): Modifier =
	if (LocalFillBlockHeight.current) this.then(Modifier.fillMaxHeight()) else this

/** Hinweise (z. B. Vertretungstext) */
@Composable
internal fun InfoBlock(period: Period, state: LessonDetailsState?, teams: TeamsPlacement?) {
	val infos = visibleInfos(period, state)
	AnimatedVisibility(visible = infos.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
		Box(BlockPadding) {
			SectionCard(
				icon = painterResource(R.drawable.feature_timetable_info),
				title = stringResource(R.string.feature_timetable_mega_info),
			) {
				infos.forEachIndexed { index, (key, text) ->
					if (index > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
					LinkifiedText(text, style = bodyStyle())
					TeamsPillIfHit(teams, key)
				}
			}
		}
	}
}

/** Lehrstoff (mit Lade- und Fehleranzeige) */
@Composable
internal fun TopicBlock(state: LessonDetailsState?, teams: TeamsPlacement?, hideEmpty: Boolean = false) {
	// „leere Karten ausblenden“: erst zeigen, wenn wirklich Lehrstoff eingetragen ist
	val hidden = hideEmpty && (state !is LessonDetailsState.Loaded || state.details.topic == null)
	AnimatedVisibility(visible = !hidden, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
		Box(BlockPadding) {
			SectionCard(
				icon = painterResource(R.drawable.feature_timetable_mega_topic),
				title = stringResource(R.string.feature_timetable_mega_topic),
			) {
				AnimatedContent(
					targetState = state,
					transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
					contentKey = { it?.javaClass },
					label = "topic",
				) { current ->
					Column {
						when (current) {
							null, LessonDetailsState.Loading -> {
								Text(
									stringResource(R.string.feature_timetable_mega_topic_loading),
									style = MaterialTheme.typography.bodyMedium,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
								Spacer(Modifier.height(10.dp))
								LinearProgressIndicator(Modifier.fillMaxWidth())
							}

							LessonDetailsState.Error -> Text(
								stringResource(R.string.feature_timetable_mega_topic_error),
								style = MaterialTheme.typography.bodyMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)

							is LessonDetailsState.Loaded -> {
								val topic = current.details.topic
								if (topic != null) {
									LinkifiedText(topic, style = bodyStyle())
									TeamsPillIfHit(teams, "topic")
								} else {
									Text(
										stringResource(R.string.feature_timetable_mega_topic_none),
										style = MaterialTheme.typography.bodyMedium,
										fontStyle = FontStyle.Italic,
										color = MaterialTheme.colorScheme.onSurfaceVariant
									)
								}
							}
						}
					}
				}
			}
		}
	}
}

/** Notiz der Lehrkraft */
@Composable
internal fun TeacherNoteBlock(state: LessonDetailsState?, teams: TeamsPlacement?) {
	val notes = (state as? LessonDetailsState.Loaded)?.details?.notes
	AnimatedVisibility(visible = notes != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
		val text = notes ?: return@AnimatedVisibility
		Box(BlockPadding) {
			SectionCard(
				icon = painterResource(R.drawable.feature_timetable_info),
				title = stringResource(R.string.feature_timetable_mega_notes),
			) {
				LinkifiedText(text, style = bodyStyle())
				TeamsPillIfHit(teams, "notes")
			}
		}
	}
}

/** Hausaufgaben dieser Stunde (fällig / aufgegeben / weitere); ohne Einträge nur mit [hideEmpty] ausgeblendet */
@Composable
internal fun HomeworkBlock(
	state: LessonDetailsState?,
	period: Period,
	teams: TeamsPlacement?,
	hideEmpty: Boolean = false,
	onToggleHomework: (LessonHomework) -> Unit,
) {
	val homeworks = (state as? LessonDetailsState.Loaded)?.details?.homeworks.orEmpty()
	AnimatedVisibility(visible = homeworks.isNotEmpty() || !hideEmpty, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
		val date = period.startDateTime.date
		val due = homeworks.filter { it.due == date }
		val given = homeworks.filter { it.due != date && it.assigned == date }
		val other = homeworks - due.toSet() - given.toSet()

		Box(BlockPadding) {
			SectionCard(
				icon = painterResource(R.drawable.infocenter_homework),
				title = stringResource(R.string.feature_timetable_mega_homework),
				count = homeworks.size.takeIf { it > 0 },
			) {
				if (homeworks.isEmpty()) NoHomework(state)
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
						HomeworkItem(
							hw,
							lessonDate = date,
							teamsChannel = teams?.takeIf { "hw:${hw.id}" in it.hits }?.let { TeamsTarget(it.channel) },
							onToggle = { onToggleHomework(hw) }
						)
					}
				}
			}
		}
	}
}

/** Inhalt der Hausaufgaben-Karte, wenn (noch) nichts eingetragen ist */
@Composable
private fun NoHomework(state: LessonDetailsState?) {
	val loading = state == null || state == LessonDetailsState.Loading
	Text(
		stringResource(
			when {
				loading -> R.string.feature_timetable_mega_homework_loading
				state == LessonDetailsState.Error -> R.string.feature_timetable_mega_homework_error
				else -> R.string.feature_timetable_mega_homework_none
			}
		),
		style = MaterialTheme.typography.bodyMedium,
		fontStyle = if (state is LessonDetailsState.Loaded) FontStyle.Italic else null,
		color = MaterialTheme.colorScheme.onSurfaceVariant
	)
	if (loading) LinearProgressIndicator(
		Modifier
			.padding(top = 10.dp)
			.fillMaxWidth()
	)
}

/**
 * Einzelner Teams-Knopf – nur, wenn Teams für das Fach „immer“ eingestellt ist oder der erkannte
 * Hinweis in einer gerade nicht sichtbaren Karte steckt.
 */
@Composable
internal fun TeamsStandaloneBlock(teams: TeamsPlacement?, shownKeys: Set<String>) {
	val show = teams != null && teams.hits.none { it in shownKeys }
	AnimatedVisibility(visible = show, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
		Box(BlockPadding.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
			TeamsPill(teams?.channel)
		}
	}
}

/** Teams-Kanal (null = nur die App öffnen) */
private class TeamsTarget(val channel: String?)

@Composable
private fun TeamsPillIfHit(teams: TeamsPlacement?, key: String) {
	if (teams != null && key in teams.hits) TeamsPill(teams.channel, Modifier.padding(top = 10.dp))
}

@Composable
private fun HomeworkItem(hw: LessonHomework, lessonDate: LocalDate, teamsChannel: TeamsTarget?, onToggle: () -> Unit) {
	val doneAlpha by animateFloatAsState(if (hw.completed) 0.55f else 1f, tween(250), label = "hwAlpha")
	Row(verticalAlignment = Alignment.Top) {
		DoneButton(done = hw.completed, onClick = onToggle)
		Spacer(Modifier.width(12.dp))
		Column(
			Modifier
				.weight(1f)
				.alpha(doneAlpha)
		) {
			LinkifiedText(
				hw.text,
				style = bodyStyle().copy(textDecoration = if (hw.completed) TextDecoration.LineThrough else null)
			)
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
			teamsChannel?.let { TeamsPill(it.channel, Modifier.padding(top = 8.dp)) }
		}
	}
}

/** Runder Abhak-Knopf wie in einer To-do-Liste */
@Composable
private fun DoneButton(done: Boolean, onClick: () -> Unit) {
	val haptics = LocalHapticFeedback.current
	val fill by animateColorAsState(
		if (done) MaterialTheme.colorScheme.primary else Color.Transparent, tween(200), label = "doneFill"
	)
	val scale by animateFloatAsState(if (done) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "doneCheck")
	val label = stringResource(
		if (done) R.string.feature_timetable_mega_homework_mark_open else R.string.feature_timetable_mega_homework_mark_done
	)
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(28.dp)
			.clip(CircleShape)
			.background(fill)
			.border(2.dp, if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
			.clickable(onClickLabel = label) {
				haptics.performHapticFeedback(HapticFeedbackType.LongPress)
				onClick()
			}
			.semantics { stateDescription = label }
	) {
		Icon(
			Icons.Outlined.Check,
			contentDescription = null,
			tint = MaterialTheme.colorScheme.onPrimary,
			modifier = Modifier
				.size(18.dp)
				.scale(scale)
		)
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

/**
 * Gleicher Text? Vergleicht ohne HTML, Groß-/Kleinschreibung und Leerzeichen. Ein Hinweis, der
 * vollständig in der Notiz steckt (oder umgekehrt), zählt ebenfalls als gleich.
 */
internal fun isSameText(info: String, notes: String?): Boolean {
	if (notes.isNullOrBlank()) return false
	val a = normalizeForCompare(info)
	val b = normalizeForCompare(notes)
	if (a.isEmpty() || b.isEmpty()) return false
	return a == b || (a.length >= 12 && b.contains(a)) || (b.length >= 12 && a.contains(b))
}

private fun normalizeForCompare(text: String): String =
	text.replace(Regex("<[^>]*>"), " ")
		.replace("&nbsp;", " ")
		.replace(Regex("&[a-zA-Z#0-9]+;"), "")
		.lowercase()
		.replace(Regex("[^\\p{L}\\p{N}]+"), "")

@Composable
internal fun SectionCard(
	icon: Painter,
	title: String,
	count: Int? = null,
	content: @Composable () -> Unit,
) {
	Card(
		shape = RoundedCornerShape(20.dp),
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = Modifier
			.fillMaxWidth()
			.fillBlockHeight()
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
	toJavaLocalDate().format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEddMM"))

@Composable
private fun bodyStyle() = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
