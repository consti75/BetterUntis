package com.sapuseven.untis.feature.infocenter.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.domain.grades.NeededGrade
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.feature.infocenter.R
import kotlin.math.ceil

/**
 * Notenrechner „Was brauche ich?“ (MEGA Untis): Welche Note brauche ich in der nächsten
 * Schulaufgabe bzw. mündlich, damit es für meine Wunschnote im Zeugnis reicht?
 * Rechnet nur mit den selbst eingetragenen Noten auf dem Handy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeNeedDialog(
	subjectName: String,
	grades: List<Grade>,
	mainSubject: Boolean,
	onDismiss: () -> Unit,
) {
	val current = GradeCalculator.average(grades, mainSubject).total
	// Vorschlag: eine Note besser als die aktuelle Zeugnisnote
	val suggested = current?.let { (ceil(it - 0.5).toInt() - 1).coerceIn(1, 5) } ?: 2
	var target by rememberSaveable { mutableIntStateOf(suggested) }
	var written by rememberSaveable { mutableStateOf(true) }
	val result = remember(grades, mainSubject, written, target) {
		GradeCalculator.neededGrade(grades, mainSubject, written, target)
	}

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_infocenter_mega_need_title)) },
		text = {
			Column(
				verticalArrangement = Arrangement.spacedBy(12.dp),
				modifier = Modifier
					.heightIn(max = 520.dp)
					.verticalScroll(rememberScrollState())
			) {
				Text(
					stringResource(
						R.string.feature_infocenter_mega_need_current,
						subjectName,
						current?.let(GradeCalculator::formatAverage) ?: "–"
					),
					style = MaterialTheme.typography.bodyMedium
				)

				Text(stringResource(R.string.feature_infocenter_mega_need_target), style = MaterialTheme.typography.titleSmall)
				SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
					(1..5).forEach { grade ->
						SegmentedButton(
							selected = target == grade,
							onClick = { target = grade },
							shape = SegmentedButtonDefaults.itemShape(grade - 1, 5),
							icon = {},
							label = { Text(grade.toString()) }
						)
					}
				}

				Text(stringResource(R.string.feature_infocenter_mega_need_next), style = MaterialTheme.typography.titleSmall)
				SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
					SegmentedButton(
						selected = written,
						onClick = { written = true },
						shape = SegmentedButtonDefaults.itemShape(0, 2),
						label = { Text(stringResource(R.string.feature_infocenter_mega_need_written)) }
					)
					SegmentedButton(
						selected = !written,
						onClick = { written = false },
						shape = SegmentedButtonDefaults.itemShape(1, 2),
						label = { Text(stringResource(R.string.feature_infocenter_mega_need_oral)) }
					)
				}

				NeedResult(result, target)

				// „Was wäre, wenn …“ für ganze Noten
				Text(stringResource(R.string.feature_infocenter_mega_need_what_if), style = MaterialTheme.typography.titleSmall)
				Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
					(1..6).forEach { grade ->
						val avg = GradeCalculator.averageWith(grades, mainSubject, written, grade.toDouble())
						Column(
							horizontalAlignment = Alignment.CenterHorizontally,
							modifier = Modifier
								.weight(1f)
								.clip(RoundedCornerShape(10.dp))
								.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
								.padding(vertical = 6.dp)
						) {
							Text(grade.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
							Text(
								GradeCalculator.formatAverage(avg),
								style = MaterialTheme.typography.labelSmall,
								color = gradeColor(avg)
							)
						}
					}
				}

				Text(
					stringResource(
						R.string.feature_infocenter_mega_need_hint,
						if (mainSubject) GradeCalculator.MAIN_WRITTEN_PERCENT else GradeCalculator.SIDE_WRITTEN_PERCENT
					),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		},
		confirmButton = {
			TextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_infocenter_mega_need_close)) }
		}
	)
}

@Composable
private fun NeedResult(result: NeededGrade, target: Int) {
	val (color, big, text) = when (result) {
		NeededGrade.Always -> Triple(
			gradeColor(1.0), "✓",
			stringResource(R.string.feature_infocenter_mega_need_always, target)
		)

		is NeededGrade.AtLeast -> Triple(
			gradeColor(result.value), GradeCalculator.format(result.value),
			stringResource(R.string.feature_infocenter_mega_need_at_least, GradeCalculator.format(result.value), target)
		)

		is NeededGrade.Impossible -> Triple(
			gradeColor(6.0), "✗",
			stringResource(R.string.feature_infocenter_mega_need_impossible, target, GradeCalculator.formatAverage(result.bestAverage))
		)
	}
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(16.dp))
			.background(color.copy(alpha = 0.16f))
			.padding(12.dp)
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.clip(RoundedCornerShape(12.dp))
				.background(color)
				.padding(horizontal = 12.dp, vertical = 6.dp)
		) {
			Text(
				big,
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.Bold,
				color = if (color.luminance() > 0.5f) Color.Black else Color.White,
				textAlign = TextAlign.Center
			)
		}
		Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
	}
}
