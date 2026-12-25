package com.sapuseven.untis.feature.timetable.details

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ai.TeamsPlacement
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessCalculator
import com.sapuseven.untis.core.domain.timetable.isCancelled
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.domain.timetable.classes
import com.sapuseven.untis.core.domain.timetable.rooms
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.notes.NoteReminder
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.mega.DetailsBlock
import com.sapuseven.untis.core.ui.mega.DetailsLayout

/**
 * MEGA Untis: die Blöcke der Stunden-Details in der eingestellten Reihenfolge, Breite und Größe. Wird von den
 * echten Stunden-Details und von der Live-Vorschau im Editor benutzt – beide sehen also gleich aus.
 *
 * @param wrap legt sich um jeden Block (die Vorschau macht ihn damit antippbar und markiert ihn)
 */
@Composable
internal fun LessonDetailBlocks(
	period: Period,
	details: LessonDetailsState?,
	layout: DetailsLayout,
	showEmpty: Boolean,
	note: LessonNote?,
	lateness: TeacherLatenessData?,
	latenessAskAll: Boolean,
	latenessEnabled: Boolean,
	onElementClick: (com.sapuseven.untis.core.model.timetable.Element) -> Unit = {},
	onToggleHomework: (LessonHomework) -> Unit = {},
	onSaveNote: (String, NoteReminder) -> Unit = { _, _ -> },
	onDeleteNote: () -> Unit = {},
	onSaveLateness: (Int) -> Unit = {},
	onRemoveLateness: () -> Unit = {},
	onLatenessAsk: (Boolean) -> Unit = {},
	wrap: @Composable (DetailsBlock, @Composable () -> Unit) -> Unit = { _, content -> content() },
	/** Editor: leere Blöcke als Platzhalter zeigen statt wegzulassen */
	emptyContent: (@Composable (DetailsBlock) -> Unit)? = null,
	/** Block, der über den anderen liegt (wird gerade gezogen) */
	front: DetailsBlock? = null,
	/** wirkt auf die Fläche der Blöcke (ohne Rand) */
	modifier: Modifier = Modifier,
) {
	val blocks = layout.visible
	val hideEmpty = !showEmpty
	val teamsOn = DetailsBlock.TEAMS in blocks
	val teamsTexts = remember(period, details, teamsOn) { if (teamsOn) teamsTexts(period, details) else emptyMap() }
	val subject = remember(period) { period.teamsSubject() }
	val teams = rememberTeamsPlacement(subject, teamsTexts).takeIf { teamsOn }
	val shownKeys = shownTeamsKeys(period, details, blocks)

	// Blöcke ohne Inhalt fallen ganz weg (oder bekommen im Editor einen Platzhalter)
	val shown = blocks.filter { block ->
		emptyContent != null || blockHasContent(block, period, details, hideEmpty, teams, shownKeys, latenessEnabled, lateness)
	}

	val content: @Composable (DetailsBlock) -> Unit = { block ->
		val filled = emptyContent == null ||
			blockHasContent(block, period, details, hideEmpty, teams, shownKeys, latenessEnabled, lateness)
		wrap(block) {
			ScaledBlock(layout.sizeOf(block)) {
				if (!filled) emptyContent?.invoke(block)
				else when (block) {
					DetailsBlock.TEACHER -> LessonPeopleTile(block, period.teachers, onElementClick)
					DetailsBlock.CLASS -> LessonPeopleTile(block, period.classes, onElementClick)
					DetailsBlock.ROOM -> LessonPeopleTile(block, period.rooms, onElementClick)
					DetailsBlock.INFO -> InfoBlock(period, details, teams)
					DetailsBlock.TEAMS -> TeamsStandaloneBlock(teams, shownKeys)
					DetailsBlock.TOPIC -> TopicBlock(details, teams, hideEmpty)
					DetailsBlock.TEACHER_NOTE -> TeacherNoteBlock(details, teams)
					DetailsBlock.HOMEWORK -> HomeworkBlock(details, period, teams, hideEmpty, onToggleHomework)

					// eigene Notiz zu dieser Stunde (mit Erinnerung); leer nur ein kleiner Knopf
					DetailsBlock.MY_NOTE -> com.sapuseven.untis.feature.timetable.notes.LessonNoteCard(
						period = period,
						note = note,
						onSave = onSaveNote,
						onDelete = onDeleteNote,
						compactWhenEmpty = hideEmpty,
					)

					// Wie spät kommt die Lehrkraft? (lässt sich in den Einstellungen ganz ausschalten)
					DetailsBlock.LATENESS -> if (latenessEnabled) com.sapuseven.untis.feature.timetable.lateness.TeacherLatenessCard(
						period = period,
						data = lateness,
						askAll = latenessAskAll,
						onSave = onSaveLateness,
						onRemove = onRemoveLateness,
						onAsk = onLatenessAsk,
					)
				}
			}
		}
	}

	DetailsGrid(
		blocks = shown,
		layout = layout,
		front = front,
		modifier = modifier,
		content = content,
	)
}

/** Slot für das erste Ausmessen eines Blocks (Höhe der Zeile bestimmen) */
private data class MeasureSlot(val block: DetailsBlock)

/**
 * Legt die Blöcke in Zeilen zu 6 Sechsteln. Stehen mehrere Blöcke in einer Zeile, werden sie zuerst
 * ausgemessen und dann alle so hoch wie der höchste gezeichnet. Jeder Block behält dabei seinen Platz
 * in der Komposition (Slot = Block), auch wenn er die Zeile wechselt – Ziehen im Editor reißt nicht ab.
 */
@Composable
private fun DetailsGrid(
	blocks: List<DetailsBlock>,
	layout: DetailsLayout,
	front: DetailsBlock?,
	modifier: Modifier,
	content: @Composable (DetailsBlock) -> Unit,
) {
	SubcomposeLayout(
		Modifier
			.fillMaxWidth()
			.animateContentSize()
			.padding(horizontal = 16.dp, vertical = 6.dp)
			.then(modifier)
	) { constraints ->
		val gap = BlockGap.roundToPx()
		val total = constraints.maxWidth
		val rows = layout.rows(blocks)
		val placed = ArrayList<Triple<Placeable, IntOffset, DetailsBlock>>()
		var y = 0
		rows.forEachIndexed { rowIndex, row ->
			if (rowIndex > 0) y += gap
			val widths = row.map { block ->
				((total + gap) * layout.widthOf(block) / DetailsLayout.FULL - gap).coerceIn(0, total)
			}
			val placeables = if (row.size == 1) {
				listOf(
					subcompose(row[0]) { BlockSlot(fill = false) { content(row[0]) } }
						.first().measure(Constraints(minWidth = widths[0], maxWidth = widths[0]))
				)
			} else {
				val height = row.mapIndexed { i, block ->
					subcompose(MeasureSlot(block)) { BlockSlot(fill = false) { content(block) } }
						.first().measure(Constraints(minWidth = widths[i], maxWidth = widths[i])).height
				}.max()
				row.mapIndexed { i, block ->
					subcompose(block) { BlockSlot(fill = true) { content(block) } }
						.first().measure(Constraints.fixed(widths[i], height))
				}
			}
			var x = 0
			placeables.forEachIndexed { i, placeable ->
				placed += Triple(placeable, IntOffset(x, y), row[i])
				x += widths[i] + gap
			}
			y += placeables.maxOf { it.height }
		}
		layout(total, y) {
			placed.forEach { (placeable, offset, block) ->
				placeable.placeRelative(offset, zIndex = if (block == front) 1f else 0f)
			}
		}
	}
}

@Composable
private fun BlockSlot(fill: Boolean, content: @Composable () -> Unit) {
	CompositionLocalProvider(LocalFillBlockHeight provides fill) {
		Box { content() }
	}
}

internal val BlockGap = 12.dp

/** Hat der Block gerade etwas zu zeigen? (sonst fällt er weg, statt eine leere Lücke zu lassen) */
internal fun blockHasContent(
	block: DetailsBlock,
	period: Period,
	details: LessonDetailsState?,
	hideEmpty: Boolean,
	teams: TeamsPlacement?,
	shownKeys: Set<String>,
	latenessEnabled: Boolean,
	lateness: TeacherLatenessData?,
): Boolean {
	val loaded = (details as? LessonDetailsState.Loaded)?.details
	return when (block) {
		DetailsBlock.TEACHER -> period.teachers.isNotEmpty()
		DetailsBlock.CLASS -> period.classes.isNotEmpty()
		DetailsBlock.ROOM -> period.rooms.isNotEmpty()
		DetailsBlock.INFO -> visibleInfos(period, details).isNotEmpty()
		DetailsBlock.TEAMS -> teams != null && teams.hits.none { it in shownKeys }
		DetailsBlock.TOPIC -> !hideEmpty || loaded?.topic != null
		DetailsBlock.TEACHER_NOTE -> loaded?.notes != null
		DetailsBlock.HOMEWORK -> !hideEmpty || !loaded?.homeworks.isNullOrEmpty()
		DetailsBlock.MY_NOTE -> true
		DetailsBlock.LATENESS -> latenessEnabled && lateness != null && !period.isCancelled() &&
			TeacherLatenessCalculator.activeTeachers(period).isNotEmpty()
	}
}

/** Vergrößert oder verkleinert einen Block samt Schrift, Abständen und Symbolen */
@Composable
private fun ScaledBlock(percent: Int, content: @Composable () -> Unit) {
	if (percent == 100) {
		content()
		return
	}
	val density = LocalDensity.current
	val factor = percent / 100f
	CompositionLocalProvider(LocalDensity provides Density(density.density * factor, density.fontScale)) {
		Box { content() }
	}
}
