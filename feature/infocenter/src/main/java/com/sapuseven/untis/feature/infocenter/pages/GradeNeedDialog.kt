package com.sapuseven.untis.feature.infocenter.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.domain.grades.GradeScale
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
	/** MEGA Untis: im 2. Halbjahr wird das 1. Halbjahr in die Jahresnote eingerechnet */
	mix: com.sapuseven.untis.core.domain.grades.YearMix? = null,
	/** Noten oder – im Oberstufenmodus – Punkte */
	scale: GradeScale = GradeScale.NOTES,
) {
	val points = scale == GradeScale.POINTS
	val current = GradeCalculator.average(grades, mainSubject, scale).total?.let { mix?.apply(it) ?: it }
	// Vorschlag: eine Note bzw. ein Punkt besser als im Moment
	val suggested = if (points) current?.let { (ceil(it - 0.5).toInt() + 1).coerceIn(1, GradeScale.MAX_POINTS) } ?: 11
	else current?.let { (ceil(it - 0.5).toInt() - 1).coerceIn(1, 5) } ?: 2
	var target by rememberSaveable { mutableIntStateOf(suggested) }
	// 0 = schriftlich, 1 = mündlich, 2 = beides (Arbeit + mündliche Note zusammen)
	var kind by rememberSaveable { mutableIntStateOf(KIND_WRITTEN) }
	val result = remember(grades, mainSubject, kind, target, mix, scale) {
		if (kind == KIND_BOTH) GradeCalculator.neededGradeBoth(grades, mainSubject, target, mix, scale)
		else GradeCalculator.neededGrade(grades, mainSubject, kind == KIND_WRITTEN, target, mix, scale)
	}
	// Zum Ausprobieren: welche Note(n) man bekommen könnte
	var tryWritten by rememberSaveable { mutableIntStateOf(suggested) }
	var tryOral by rememberSaveable { mutableIntStateOf(suggested) }
	val tryRange = if (points) 0..GradeScale.MAX_POINTS else 1..6

	// MEGA Untis: „Ausprobieren“ liegt auf einer eigenen zweiten Seite
	var tryPage by rememberSaveable { mutableStateOf(false) }
	val hint: @Composable () -> Unit = {
		Text(
			stringResource(
				R.string.feature_infocenter_mega_need_hint_short,
				scale.writtenPercent(mainSubject)
			),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
		mix?.let {
			Text(
				stringResource(R.string.feature_infocenter_mega_need_with_first_half, GradeCalculator.formatAverage(it.firstHalf)) + " · " +
					stringResource(
						if (it.weighting == com.sapuseven.untis.core.domain.grades.HalfYearWeighting.SECOND_DOUBLE)
							R.string.feature_infocenter_mega_grades_year_double
						else R.string.feature_infocenter_mega_grades_year_equal
					),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.tertiary
			)
		}
	}
	val kindSelector: @Composable () -> Unit = {
		val kinds = listOf(
			R.string.feature_infocenter_mega_need_written,
			R.string.feature_infocenter_mega_need_oral,
			R.string.feature_infocenter_mega_need_both,
		)
		SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
			kinds.forEachIndexed { index, label ->
				SegmentedButton(
					selected = kind == index,
					onClick = { kind = index },
					shape = SegmentedButtonDefaults.itemShape(index, kinds.size),
					icon = {},
					label = { Text(stringResource(label), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp)) }
				)
			}
		}
	}

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = {
			Text(stringResource(if (tryPage) R.string.feature_infocenter_mega_need_try_open else R.string.feature_infocenter_mega_need_title))
		},
		text = {
			// Beide Seiten bleiben mindestens so hoch wie die höchste bisher gezeigte Seite – so springt
			// das Fenster beim Umblättern nicht in der Größe, und die Seiten gleiten sauber nebeneinander
			val density = LocalDensity.current
			var pageMinHeight by remember(kind) { mutableIntStateOf(0) }
			AnimatedContent(
				targetState = tryPage,
				transitionSpec = {
					val dir = if (targetState) 1 else -1
					(slideInHorizontally(tween(PAGE_MILLIS, easing = FastOutSlowInEasing)) { it * dir } +
						fadeIn(tween(PAGE_MILLIS / 2, delayMillis = PAGE_MILLIS / 4)))
						.togetherWith(
							slideOutHorizontally(tween(PAGE_MILLIS, easing = FastOutSlowInEasing)) { -it * dir } +
								fadeOut(tween(PAGE_MILLIS / 2))
						)
						.using(SizeTransform(clip = true) { _, _ -> tween(PAGE_MILLIS, easing = FastOutSlowInEasing) })
				},
				label = "gradeNeedPage"
			) { onTryPage ->
				Column(
					verticalArrangement = Arrangement.spacedBy(12.dp),
					modifier = Modifier
						.heightIn(min = with(density) { pageMinHeight.toDp() }, max = 560.dp)
						.onSizeChanged { if (it.height > pageMinHeight) pageMinHeight = it.height }
						.verticalScroll(rememberScrollState())
				) {
					if (!onTryPage) {
						Text(
							stringResource(
								R.string.feature_infocenter_mega_need_current,
								subjectName,
								current?.let(GradeCalculator::formatAverage) ?: "–"
							),
							style = MaterialTheme.typography.bodyMedium
						)

						Text(
							stringResource(if (points) R.string.feature_infocenter_mega_points_need_target else R.string.feature_infocenter_mega_need_target),
							style = MaterialTheme.typography.titleSmall
						)
						GradePicker(selected = target, range = if (points) 1..GradeScale.MAX_POINTS else 1..5, scale = scale, onSelect = { target = it })

						Text(stringResource(R.string.feature_infocenter_mega_need_next), style = MaterialTheme.typography.titleSmall)
						kindSelector()

						if (points) PointsNeedResult(result, target, both = kind == KIND_BOTH)
						else NeedResult(result, target, both = kind == KIND_BOTH)

						// Arbeit + mündlich: andere Kombinationen, die auch reichen
						if (kind == KIND_BOTH && result !is NeededGrade.Impossible) {
							BothCombinations(grades, mainSubject, target, mix, scale)
						}
						hint()
					} else {
						// Ausprobieren: Welche Note(n) bekomme ich – und was heißt das für den Schnitt?
						Text(
							stringResource(if (points) R.string.feature_infocenter_mega_points_need_try else R.string.feature_infocenter_mega_need_try),
							style = MaterialTheme.typography.bodyMedium
						)
						kindSelector()
						if (kind == KIND_BOTH) {
							Text(stringResource(R.string.feature_infocenter_mega_need_written), style = MaterialTheme.typography.labelLarge)
							GradePicker(selected = tryWritten, range = tryRange, scale = scale, onSelect = { tryWritten = it })
							Text(stringResource(R.string.feature_infocenter_mega_need_oral), style = MaterialTheme.typography.labelLarge)
							GradePicker(selected = tryOral, range = tryRange, scale = scale, onSelect = { tryOral = it })
						} else {
							GradePicker(selected = tryWritten, range = tryRange, scale = scale, onSelect = { tryWritten = it })
						}
						val tryAverage = if (kind == KIND_BOTH)
							GradeCalculator.averageWithBoth(grades, mainSubject, tryWritten.toDouble(), tryOral.toDouble(), mix, scale)
						else
							GradeCalculator.averageWith(grades, mainSubject, kind == KIND_WRITTEN, tryWritten.toDouble(), mix, scale)
						TryResult(tryAverage, scale)
						hint()
					}
				}
			}
		},
		dismissButton = {
			TextButton(onClick = { tryPage = !tryPage }) {
				Text(stringResource(if (tryPage) R.string.feature_infocenter_mega_need_back else R.string.feature_infocenter_mega_need_try_open))
			}
		},
		confirmButton = {
			TextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_infocenter_mega_need_close)) }
		}
	)
}

private const val KIND_WRITTEN = 0
private const val PAGE_MILLIS = 280
private const val KIND_BOTH = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradePicker(selected: Int, range: IntRange, scale: GradeScale, onSelect: (Int) -> Unit) {
	if (scale == GradeScale.POINTS) {
		PointsSlider(selected, range, onSelect)
		return
	}
	val count = range.count()
	SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
		range.forEachIndexed { index, grade ->
			SegmentedButton(
				selected = selected == grade,
				onClick = { onSelect(grade) },
				shape = SegmentedButtonDefaults.itemShape(index, count),
				icon = {},
				label = { Text(grade.toString()) }
			)
		}
	}
}

/** Neuer Schnitt und Zeugnisnote für die ausprobierte Note */
@Composable
private fun TryResult(average: Double, scale: GradeScale) {
	val color = scale.color(average)
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(16.dp))
			.background(color.copy(alpha = 0.16f))
			.padding(horizontal = 14.dp, vertical = 10.dp)
	) {
		Text(
			stringResource(R.string.feature_infocenter_mega_need_try_average),
			style = MaterialTheme.typography.bodyMedium,
			modifier = Modifier.weight(1f)
		)
		Text(
			GradeCalculator.formatAverage(average),
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.Bold,
			color = color
		)
		Text(
			stringResource(R.string.feature_infocenter_mega_need_try_report, scale.report(average)),
			style = MaterialTheme.typography.bodyMedium,
			modifier = Modifier.padding(start = 12.dp)
		)
	}
}

/** „Oder zum Beispiel“: für jede mögliche Arbeitsnote die mündliche Note, die noch reicht */
@Composable
private fun BothCombinations(grades: List<Grade>, mainSubject: Boolean, target: Int, mix: com.sapuseven.untis.core.domain.grades.YearMix?, scale: GradeScale) {
	val rows = remember(grades, mainSubject, target, mix, scale) {
		// Punkte: die glatten Noten 1 bis 6, sonst würde die Liste zu lang
		(if (scale == GradeScale.POINTS) listOf(14, 11, 8, 5, 2, 0) else (1..6).toList())
			.map { w -> w to GradeCalculator.neededOralWith(grades, mainSubject, w.toDouble(), target, mix, scale) }
			.filter { it.second !is NeededGrade.Impossible }
	}
	if (rows.size < 2) return
	Text(stringResource(R.string.feature_infocenter_mega_need_combos), style = MaterialTheme.typography.titleSmall)
	Column(
		verticalArrangement = Arrangement.spacedBy(2.dp),
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(16.dp))
			.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
			.padding(vertical = 6.dp)
	) {
		// Kopfzeile einmal oben: links die Note in der Arbeit, rechts die mündliche Note, die mindestens nötig ist
		Row(
			verticalAlignment = Alignment.Bottom,
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 12.dp, vertical = 4.dp)
		) {
			Text(
				stringResource(R.string.feature_infocenter_mega_need_combo_written),
				style = MaterialTheme.typography.labelMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
				modifier = Modifier.weight(1f)
			)
			Spacer(Modifier.width(24.dp))
			Text(
				stringResource(R.string.feature_infocenter_mega_need_combo_oral),
				style = MaterialTheme.typography.labelMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
				modifier = Modifier.weight(1f)
			)
		}
		rows.forEach { (written, oral) ->
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 12.dp, vertical = 3.dp)
			) {
				Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
					GradeBadge(written.toString(), scale.color(written.toDouble()))
				}
				Text(
					"→",
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					textAlign = TextAlign.Center,
					modifier = Modifier.width(24.dp)
				)
				Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
					if (oral is NeededGrade.AtLeast) {
						GradeBadge(scale.format(oral.value), scale.color(oral.value))
					} else {
						Text(
							stringResource(R.string.feature_infocenter_mega_need_combo_any),
							style = MaterialTheme.typography.bodyMedium,
							textAlign = TextAlign.Center
						)
					}
				}
			}
		}
	}
}

@Composable
private fun GradeBadge(text: String, color: Color, modifier: Modifier = Modifier) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.widthIn(min = 36.dp)
			.clip(RoundedCornerShape(8.dp))
			.background(color)
			.padding(horizontal = 8.dp, vertical = 2.dp)
	) {
		Text(
			text,
			style = MaterialTheme.typography.labelLarge,
			fontWeight = FontWeight.Bold,
			color = if (color.luminance() > 0.5f) Color.Black else Color.White
		)
	}
}

@Composable
private fun NeedResult(result: NeededGrade, target: Int, both: Boolean = false) {
	val (color, big, text) = when (result) {
		NeededGrade.Always -> Triple(
			gradeColor(1.0), "✓",
			stringResource(R.string.feature_infocenter_mega_need_always, target)
		)

		is NeededGrade.AtLeast -> Triple(
			gradeColor(result.value), GradeCalculator.format(result.value),
			stringResource(
				if (both) R.string.feature_infocenter_mega_need_at_least_both else R.string.feature_infocenter_mega_need_at_least,
				GradeCalculator.format(result.value), target
			)
		)

		is NeededGrade.Impossible -> Triple(
			gradeColor(6.0), "✗",
			stringResource(
				if (both) R.string.feature_infocenter_mega_need_impossible_both else R.string.feature_infocenter_mega_need_impossible,
				target, GradeCalculator.formatAverage(result.bestAverage)
			)
		)
	}
	NeedCard(color, big, text)
}

/** Dasselbe Ergebnis im Oberstufenmodus: „Für 11 Punkte im Zeugnis brauchst du mindestens 12 Punkte.“ */
@Composable
private fun PointsNeedResult(result: NeededGrade, target: Int, both: Boolean) {
	val wish = pointsText(target.toDouble())
	when (result) {
		NeededGrade.Always -> NeedCard(
			gradeColor(1.0), "✓",
			stringResource(R.string.feature_infocenter_mega_points_need_always, wish)
		)

		is NeededGrade.AtLeast -> NeedCard(
			GradeScale.POINTS.color(result.value), GradeScale.POINTS.format(result.value),
			stringResource(
				if (both) R.string.feature_infocenter_mega_points_need_at_least_both else R.string.feature_infocenter_mega_points_need_at_least,
				wish, pointsText(result.value)
			)
		)

		is NeededGrade.Impossible -> NeedCard(
			gradeColor(6.0), "✗",
			stringResource(
				if (both) R.string.feature_infocenter_mega_points_need_impossible_both else R.string.feature_infocenter_mega_points_need_impossible,
				wish, GradeCalculator.formatAverage(result.bestAverage), GradeCalculator.formatAverage(target - 0.5).trimEnd('0')
			)
		)
	}
}

@Composable
private fun NeedCard(color: Color, big: String, text: String) {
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
