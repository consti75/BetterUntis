package com.sapuseven.untis.feature.infocenter.pages

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaSlider
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.MegaSegment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.grades.GradeScale
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.feature.infocenter.R
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

// Oberstufenmodus (MEGA Untis): Bausteine zum Anzeigen und Eintragen von 0 bis 15 Punkten

/** Farbe eines Wertes: grün (gut) bis rot (schlecht); die Grenzen der Punkte passen genau zu denen der Noten */
@Composable
internal fun GradeScale.color(value: Double): Color = gradeColor(asNote(value))

/** "11 Punkte", "9–10 Punkte" */
@Composable
internal fun pointsText(value: Double): String =
	pluralStringResource(R.plurals.feature_infocenter_mega_points_value, ceil(value).toInt(), GradeScale.POINTS.format(value))

/** Passende Note zu eingetragenen Punkten: 11 → "Note 2", 9–10 → "Note 2–3" */
@Composable
internal fun pointsAsNote(value: Double): String =
	stringResource(R.string.feature_infocenter_mega_points_as_note, GradeScale.noteOf(floor(value).toInt()..ceil(value).toInt()))

/** Voraussichtlich im Zeugnis: "2" bzw. "11 Punkte (2)" */
@Composable
internal fun GradeScale.reportText(total: Double): String = when (this) {
	GradeScale.NOTES -> report(total)
	GradeScale.POINTS -> GradeScale.reportPoints(total).let { points ->
		pluralStringResource(R.plurals.feature_infocenter_mega_points_value, points.last, report(total)) + " (${GradeScale.noteOf(points)})"
	}
}

/** Umschalter „Noten 1–6 | Punkte 0–15“. Vor dem Umstellen auf Punkte wird kurz erklärt, was passiert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScaleSwitch(scale: GradeScale, schoolYear: Int, onChange: (GradeScale) -> Unit, modifier: Modifier = Modifier) {
	var confirm by remember { mutableStateOf(false) }
	MegaSegmentedRow(
		modifier
			.fillMaxWidth()
			.height(40.dp)
	) {
		GradeScale.entries.forEachIndexed { index, value ->
			MegaSegment(
				selected = scale == value,
				onClick = {
					when {
						value == scale -> Unit
						value == GradeScale.POINTS -> confirm = true
						else -> onChange(value)
					}
				},
				shape = SegmentedButtonDefaults.itemShape(index, GradeScale.entries.size),
				icon = {},
				label = {
					Text(
						stringResource(
							if (value == GradeScale.POINTS) R.string.feature_infocenter_mega_points_scale_points
							else R.string.feature_infocenter_mega_points_scale_notes
						),
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
				}
			)
		}
	}
	if (confirm) MegaAlertDialog(
		onDismissRequest = { confirm = false },
		title = { Text(stringResource(R.string.feature_infocenter_mega_points_switch_title)) },
		text = { Text(stringResource(R.string.feature_infocenter_mega_points_switch_text, schoolYearLabel(schoolYear))) },
		confirmButton = {
			MegaTextButton(onClick = {
				confirm = false
				onChange(GradeScale.POINTS)
			}) { Text(stringResource(R.string.feature_infocenter_mega_points_switch_ok)) }
		},
		dismissButton = {
			MegaTextButton(onClick = { confirm = false }) { Text(stringResource(R.string.feature_infocenter_mega_cancel)) }
		}
	)
}

/** Große Tasten 15 bis 0 mit der passenden Note darunter */
@Composable
internal fun PointsGrid(selected: Int?, onSelect: (Int) -> Unit) {
	Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
		(GradeScale.MAX_POINTS downTo 0).chunked(4).forEach { row ->
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
				row.forEach { points ->
					val color = GradeScale.POINTS.color(points.toDouble())
					val active = selected == points
					val content = when {
						!active -> MaterialTheme.colorScheme.onSurface
						color.luminance() > 0.5f -> Color.Black
						else -> Color.White
					}
					Column(
						horizontalAlignment = Alignment.CenterHorizontally,
						verticalArrangement = Arrangement.Center,
						modifier = Modifier
							.weight(1f)
							.heightIn(min = 52.dp)
							.clip(RoundedCornerShape(14.dp))
							.background(if (active) color else MaterialTheme.colorScheme.surfaceContainerHighest)
							.border(2.dp, if (active) color else color.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
							.clickable { onSelect(points) }
							.padding(vertical = 4.dp)
					) {
						Text("$points", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = content)
						Text(GradeScale.noteOf(points), style = MaterialTheme.typography.labelSmall, color = content.copy(alpha = 0.75f))
					}
				}
			}
		}
	}
}

/** Punkte im Rechner einstellen: Regler zum Ziehen, − und + für einen einzelnen Punkt */
@Composable
internal fun PointsSlider(selected: Int, range: IntRange, onSelect: (Int) -> Unit) {
	Column {
		Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
			FilledTonalIconButton(onClick = { onSelect(selected - 1) }, enabled = selected > range.first) {
				Text("−", style = MaterialTheme.typography.titleLarge)
			}
			Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
				Column(horizontalAlignment = Alignment.CenterHorizontally) {
					Text(
						pointsText(selected.toDouble()),
						style = MaterialTheme.typography.titleLarge,
						fontWeight = FontWeight.Bold,
						color = GradeScale.POINTS.color(selected.toDouble())
					)
					Text(
						pointsAsNote(selected.toDouble()),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
			FilledTonalIconButton(onClick = { onSelect(selected + 1) }, enabled = selected < range.last) {
				Text("+", style = MaterialTheme.typography.titleLarge)
			}
		}
		MegaSlider(
			value = selected.toFloat(),
			onValueChange = { value -> value.roundToInt().let { if (it != selected) onSelect(it) } },
			valueRange = range.first.toFloat()..range.last.toFloat(),
			steps = range.last - range.first - 1
		)
	}
}
