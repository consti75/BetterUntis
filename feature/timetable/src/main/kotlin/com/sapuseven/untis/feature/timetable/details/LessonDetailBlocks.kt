package com.sapuseven.untis.feature.timetable.details

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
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
 * MEGA Untis: die Blöcke der Stunden-Details in der eingestellten Reihenfolge und Größe. Wird von den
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
) {
	val blocks = layout.visible
	val hideEmpty = !showEmpty
	val teamsOn = DetailsBlock.TEAMS in blocks
	val teamsTexts = remember(period, details, teamsOn) { if (teamsOn) teamsTexts(period, details) else emptyMap() }
	val subject = remember(period) { period.teamsSubject() }
	val teams = rememberTeamsPlacement(subject, teamsTexts).takeIf { teamsOn }
	val shownKeys = shownTeamsKeys(period, details, blocks)

	blocks.forEach { block ->
		key(block) {
			wrap(block) {
				ScaledBlock(layout.sizeOf(block)) {
					when (block) {
						DetailsBlock.PEOPLE -> LessonPeopleTiles(
							teachers = period.teachers,
							classes = period.classes,
							rooms = period.rooms,
							onElementClick = onElementClick,
						)

						DetailsBlock.INFO -> InfoBlock(period, details, teams)
						DetailsBlock.TEAMS -> TeamsStandaloneBlock(teams, shownKeys)
						DetailsBlock.TOPIC -> TopicBlock(details, teams, hideEmpty)
						DetailsBlock.TEACHER_NOTE -> TeacherNoteBlock(details, teams)
						DetailsBlock.HOMEWORK -> HomeworkBlock(details, period, teams, onToggleHomework)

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
