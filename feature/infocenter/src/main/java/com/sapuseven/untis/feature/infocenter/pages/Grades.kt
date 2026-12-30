package com.sapuseven.untis.feature.infocenter.pages

import com.sapuseven.untis.core.ui.mega.LocalUnderHeader
import com.sapuseven.untis.core.ui.mega.underHeader
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.MegaSegment
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.domain.grades.GradeScale
import com.sapuseven.untis.core.domain.grades.SubjectAverage
import com.sapuseven.untis.core.domain.grades.isMain
import com.sapuseven.untis.core.domain.grades.scaleOf
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.infocenter.R
import com.sapuseven.untis.feature.infocenter.SubjectChoice
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.mutableIntStateOf
import com.sapuseven.untis.core.domain.region.HalfYearInfo
import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.domain.region.periodOrGuess
import com.sapuseven.untis.core.ui.utils.LocalizedDate
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** Name der Notenart */
@StringRes
fun GradeType.gradeLabel(): Int = when (this) {
	GradeType.ORAL -> R.string.feature_infocenter_mega_grade_type_oral
	GradeType.VOCAB -> R.string.feature_infocenter_mega_grade_type_vocab
	GradeType.SHORT_TEST -> R.string.feature_infocenter_mega_grade_type_short
	GradeType.PRESENTATION -> R.string.feature_infocenter_mega_grade_type_presentation
	GradeType.WRITTEN -> R.string.feature_infocenter_mega_grade_type_written
	GradeType.OTHER -> R.string.feature_infocenter_mega_grade_type_other
}

/** Name der Prüfungsart */
@StringRes
fun GradeType.examLabel(): Int = when (this) {
	GradeType.WRITTEN -> R.string.feature_infocenter_mega_exam_type_written
	GradeType.ORAL -> R.string.feature_infocenter_mega_exam_type_oral
	else -> gradeLabel()
}

/** Farbe einer Note: grün (gut) bis rot (schlecht) */
@Composable
fun gradeColor(value: Double): Color = when {
	value < 1.5 -> Color(0xFF1B9E4B)
	value < 2.5 -> Color(0xFF5DB12F)
	value < 3.5 -> Color(0xFFE0A100)
	value < 4.5 -> Color(0xFFEF7A1A)
	else -> Color(0xFFD93025)
}

/** Noten-Seite: Gesamtschnitt und eine aufklappbare Karte pro Fach (MEGA Untis) */
@Composable
fun GradesPage(
	book: GradeBook?,
	colors: TimetableColors,
	onAddGrade: (SubjectChoice?) -> Unit,
	onDeleteGrade: (Grade) -> Unit,
	onSetMainSubject: (subject: String, main: Boolean, scale: GradeScale, period: HalfYearPeriod) -> Unit,
	onSetScale: (schoolYear: Int, scale: GradeScale, currentYear: Int) -> Unit,
	halfYear: HalfYearInfo? = null,
	hintSeen: Int? = null,
	onHintSeen: (Int) -> Unit = {},
) {
	if (book == null) {
		Box(Modifier.fillMaxSize()) { InfoCenterLoading() }
		return
	}
	val bottom = LocalMegaDesign.current.bottomBarSpace + 88.dp
	val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
	val currentYear = halfYear.periodOrGuess(today).schoolYear
	if (book.grades.isEmpty()) {
		Column(Modifier.fillMaxSize()) {
			ScaleSwitch(
				book.scaleOf(currentYear), currentYear,
				onChange = { onSetScale(currentYear, it, currentYear) },
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
			)
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				verticalArrangement = Arrangement.Center,
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f)
					.padding(start = 32.dp, end = 32.dp, bottom = bottom)
			) {
				Text("📒", style = MaterialTheme.typography.displayMedium)
				Text(
					stringResource(R.string.feature_infocenter_mega_grades_empty),
					textAlign = TextAlign.Center,
					style = MaterialTheme.typography.bodyLarge,
					modifier = Modifier.padding(top = 12.dp)
				)
			}
		}
		return
	}

	// MEGA Untis: Noten nach Halbjahren getrennt
	val current = remember(halfYear, today) { halfYear?.periodOf(today) }
	val periodOfGrade = remember(halfYear, book.grades) {
		if (halfYear == null) emptyMap() else book.grades.associate { it.id to halfYear.periodOf(it.date) }
	}
	var selectedKey by rememberSaveable { mutableIntStateOf(0) }
	val selected = current?.let { cur ->
		if (selectedKey == 0) cur else HalfYearPeriod(selectedKey / 10, selectedKey % 10)
	}
	// Frühere Schuljahre mit Noten, das neueste zuerst: letztes Halbjahr mit Noten → Anzahl der Noten im ganzen Jahr
	val olderYears = remember(periodOfGrade, current) {
		if (current == null) emptyList()
		else periodOfGrade.values.filter { it.schoolYear < current.schoolYear }.groupBy { it.schoolYear }
			.map { (_, periods) -> periods.max() to periods.size }.sortedByDescending { it.first }
	}
	// Oberstufenmodus: Noten oder Punkte – je Schuljahr
	val shownPeriod = selected ?: halfYear.periodOrGuess(today)
	val scale = book.scaleOf(shownPeriod.schoolYear)
	val shownGrades = if (selected == null) book.grades else book.grades.filter { periodOfGrade[it.id] == selected }
	val showHint = current != null && current.half == 2 && hintSeen != current.key &&
		periodOfGrade.values.any { it == HalfYearPeriod(current.schoolYear, 1) }
	var showOlder by remember { mutableStateOf(false) }

	// MEGA Untis: im 2. Halbjahr zählt das 1. Halbjahr in die Jahresnote mit (Gewichtung je nach Bundesland/Einstellung)
	// In der Oberstufe steht jedes Halbjahr für sich – da wird nichts verrechnet
	val weighting = halfYear?.weighting?.takeIf { scale == GradeScale.NOTES }
	val firstHalfGrades = if (selected != null && selected.half == 2 && weighting != null && weighting.first > 0)
		book.grades.filter { periodOfGrade[it.id] == HalfYearPeriod(selected.schoolYear, 1) }.groupBy { it.subject }
	else emptyMap()

	val subjects = shownGrades.groupBy { it.subject }.map { (short, grades) ->
		val long = grades.lastOrNull { it.subjectLong.isNotBlank() }?.subjectLong.orEmpty()
		val main = book.isMain(scale, shownPeriod, short, long)
		val mix = firstHalfGrades[short]?.let { GradeCalculator.average(it, main).total }
			?.let { com.sapuseven.untis.core.domain.grades.YearMix(it, weighting!!) }
		SubjectGrades(SubjectChoice(short, long), grades.sortedByDescending { it.date }, main, GradeCalculator.average(grades, main, scale), mix, scale)
	}.sortedBy { it.subject.displayName.lowercase() }

	var expanded by rememberSaveable { mutableStateOf<String?>(null) }

	LazyColumn(
		contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + LocalUnderHeader.current, bottom = bottom),
		verticalArrangement = Arrangement.spacedBy(10.dp),
		modifier = Modifier.fillMaxSize().underHeader()
	) {
		// MEGA Untis: nur Ein-/Ausblenden animieren, kein verzögertes Nachrutschen beim Auf-/Zuklappen
		// Ein gemeinsamer Kopf: So bleibt die Liste oben, auch wenn die Halbjahre erst kurz nach den Noten geladen sind
		item(key = "header") {
			Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
				if (halfYear != null && current != null && selected != null) HalfYearSelector(
					info = halfYear,
					current = current,
					selected = selected,
					onSelect = { selectedKey = if (it == current) 0 else it.key },
					onShowOlder = { showOlder = true },
				)
				ScaleSwitch(scale, shownPeriod.schoolYear, onChange = { onSetScale(shownPeriod.schoolYear, it, currentYear) })
			}
		}
		if (current != null && showHint) item(key = "halfyear-hint") {
			HalfYearHintCard(onOk = { onHintSeen(current.key) }, modifier = Modifier.animateItem(placementSpec = null))
		}
		if (shownGrades.isEmpty()) item(key = "period-empty") {
			Text(
				stringResource(R.string.feature_infocenter_mega_grades_period_empty),
				textAlign = TextAlign.Center,
				style = MaterialTheme.typography.bodyLarge,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 16.dp, vertical = 32.dp)
			)
		}
		else item(key = "overview") { OverviewCard(subjects, shownGrades.size, scale, Modifier.animateItem(placementSpec = null)) }
		items(subjects, key = { "subject-${it.subject.short}" }) { item ->
			SubjectGradeCard(
				item = item,
				colors = colors,
				expanded = expanded == item.subject.short,
				onToggle = { expanded = if (expanded == item.subject.short) null else item.subject.short },
				onAddGrade = { onAddGrade(item.subject) },
				onDeleteGrade = onDeleteGrade,
				onSetMainSubject = { onSetMainSubject(item.subject.short, it, scale, shownPeriod) },
				modifier = Modifier.animateItem(placementSpec = null)
			)
		}
	}

	if (showOlder) OlderYearsDialog(
		years = olderYears,
		onSelect = {
			selectedKey = it.key
			showOlder = false
		},
		onDismiss = { showOlder = false },
	)
}

internal fun schoolYearLabel(year: Int) = "%d/%02d".format(year, (year + 1) % 100)

@Composable
private fun halfLabel(half: Int) = stringResource(
	if (half == 1) R.string.feature_infocenter_mega_grades_half_1 else R.string.feature_infocenter_mega_grades_half_2
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HalfYearSelector(
	info: HalfYearInfo,
	current: HalfYearPeriod,
	selected: HalfYearPeriod,
	onSelect: (HalfYearPeriod) -> Unit,
	onShowOlder: () -> Unit,
) {
	Column(Modifier.fillMaxWidth()) {
		if (selected.schoolYear != current.schoolYear) {
			Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
				Text(
					stringResource(R.string.feature_infocenter_mega_grades_school_year, schoolYearLabel(selected.schoolYear)),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.SemiBold,
					color = MaterialTheme.colorScheme.onSurface,
					modifier = Modifier
						.weight(1f)
						.padding(start = 4.dp)
				)
				MegaTextButton(onClick = { onSelect(current) }) {
					Text(stringResource(R.string.feature_infocenter_mega_grades_back_current))
				}
			}
		}
		MegaSegmentedRow(Modifier.fillMaxWidth()) {
			listOf(1, 2).forEachIndexed { index, half ->
				val period = HalfYearPeriod(selected.schoolYear, half)
				MegaSegment(
					selected = selected == period,
					onClick = { onSelect(period) },
					shape = SegmentedButtonDefaults.itemShape(index, 2),
					label = { Text(halfLabel(half), maxLines = 1, overflow = TextOverflow.Ellipsis) }
				)
			}
		}
		Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
			val report = info.report(selected.schoolYear)
			Text(
				stringResource(
					R.string.feature_infocenter_mega_grades_report_day,
					LocalizedDate.formatter("ddMMyyyy").format(report.date.toJavaLocalDate())
				),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier
					.weight(1f)
					.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
			)
			MegaTextButton(onClick = onShowOlder) {
				Text(stringResource(R.string.feature_infocenter_mega_grades_older), maxLines = 1)
			}
		}
	}
}

@Composable
private fun HalfYearHintCard(onOk: () -> Unit, modifier: Modifier = Modifier) {
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)),
		border = megaCardBorder(),
		modifier = modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
			Text(
				stringResource(R.string.feature_infocenter_mega_grades_new_half_title),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold,
				color = MaterialTheme.colorScheme.onTertiaryContainer
			)
			Text(
				stringResource(R.string.feature_infocenter_mega_grades_new_half_text),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onTertiaryContainer,
				modifier = Modifier.padding(top = 4.dp, end = 8.dp)
			)
			MegaTextButton(onClick = onOk, modifier = Modifier.align(Alignment.End)) {
				Text(stringResource(R.string.feature_infocenter_mega_grades_new_half_ok))
			}
		}
	}
}

/** Liste der früheren Schuljahre; ein Tipp öffnet das Jahr mit allen Noten von damals */
@Composable
private fun OlderYearsDialog(
	years: List<Pair<HalfYearPeriod, Int>>,
	onSelect: (HalfYearPeriod) -> Unit,
	onDismiss: () -> Unit,
) {
	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_infocenter_mega_grades_older)) },
		text = {
			if (years.isEmpty()) Text(stringResource(R.string.feature_infocenter_mega_grades_older_empty))
			else Column(Modifier.verticalScroll(rememberScrollState())) {
				years.forEach { (period, count) ->
					Row(
						verticalAlignment = Alignment.CenterVertically,
						modifier = Modifier
							.fillMaxWidth()
							.clickable { onSelect(period) }
							.padding(vertical = 12.dp, horizontal = 4.dp)
					) {
						Text(
							stringResource(R.string.feature_infocenter_mega_grades_school_year, schoolYearLabel(period.schoolYear)),
							style = MaterialTheme.typography.bodyLarge,
							modifier = Modifier.weight(1f)
						)
						Text(
							pluralStringResource(R.plurals.feature_infocenter_mega_grades_count, count, count),
							style = MaterialTheme.typography.bodyMedium,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_infocenter_mega_need_close)) }
		}
	)
}

internal data class SubjectGrades(
	val subject: SubjectChoice,
	val grades: List<Grade>,
	val main: Boolean,
	val average: SubjectAverage,
	/** MEGA Untis: im 2. Halbjahr der Schnitt des 1. Halbjahres und die Gewichtung (für die Jahresnote) */
	val mix: com.sapuseven.untis.core.domain.grades.YearMix? = null,
	val scale: GradeScale = GradeScale.NOTES,
) {
	/** Schnitt fürs Zeugnis: im 2. Halbjahr mit dem 1. Halbjahr verrechnet */
	val reportAverage: Double? get() = average.total?.let { mix?.apply(it) ?: it }
}

@Composable
private fun OverviewCard(subjects: List<SubjectGrades>, count: Int, scale: GradeScale, modifier: Modifier = Modifier) {
	val totals = subjects.mapNotNull { it.average.total }
	val overall = if (totals.isEmpty()) null else totals.average()
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), selected = true),
		border = megaCardBorder(selected = true),
		modifier = modifier.fillMaxWidth()
	) {
		Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(18.dp)) {
			Column(Modifier.weight(1f)) {
				Text(
					stringResource(R.string.feature_infocenter_mega_grades_overall),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold
				)
				Text(
					pluralStringResource(R.plurals.feature_infocenter_mega_grades_count, count, count) + " · " +
						pluralStringResource(R.plurals.feature_infocenter_mega_grades_subjects, subjects.size, subjects.size),
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(top = 2.dp)
				)
			}
			Column(horizontalAlignment = Alignment.End) {
				Text(
					overall?.let(GradeCalculator::formatAverage) ?: "–",
					style = MaterialTheme.typography.displaySmall,
					fontWeight = FontWeight.Bold
				)
				if (scale == GradeScale.POINTS && overall != null) Text(
					"≈ " + stringResource(R.string.feature_infocenter_mega_points_as_note, GradeCalculator.formatAverage(scale.asNote(overall))),
					style = MaterialTheme.typography.bodyMedium
				)
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectGradeCard(
	item: SubjectGrades,
	colors: TimetableColors,
	expanded: Boolean,
	onToggle: () -> Unit,
	onAddGrade: () -> Unit,
	onDeleteGrade: (Grade) -> Unit,
	onSetMainSubject: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val arrow by animateFloatAsState(if (expanded) 180f else 0f, label = "gradeArrow")
	val lastOral = item.grades.firstOrNull { !it.type.written }
	val lastWritten = item.grades.firstOrNull { it.type.written }
	var deleting by remember { mutableStateOf<Grade?>(null) }
	var calculator by remember { mutableStateOf(false) }
	if (calculator) {
		GradeNeedDialog(item.subject.displayName, item.grades, item.main, onDismiss = { calculator = false }, mix = item.mix, scale = item.scale)
	}

	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = modifier
			.fillMaxWidth()
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier
				.clickable(onClick = onToggle)
				.padding(14.dp)
		) {
			SubjectBadge(item.subject.short, colors)
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(
						item.subject.displayName,
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f, fill = false)
					)
					SmallChip(
						stringResource(
							when {
								item.scale == GradeScale.POINTS && item.main -> R.string.feature_infocenter_mega_points_weight_half_chip
								item.scale == GradeScale.POINTS -> R.string.feature_infocenter_mega_points_weight_third_chip
								item.main -> R.string.feature_infocenter_mega_main_subject
								else -> R.string.feature_infocenter_mega_side_subject
							}
						),
						modifier = Modifier.padding(start = 6.dp)
					)
				}
				Text(
					stringResource(R.string.feature_infocenter_mega_grades_last_oral, lastOral?.let { item.scale.format(item.scale.valueOf(it)) } ?: "–") +
						" · " +
						stringResource(R.string.feature_infocenter_mega_grades_last_written, lastWritten?.let { item.scale.format(item.scale.valueOf(it)) } ?: "–"),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp)
				)
				item.reportAverage?.let {
					Text(
						stringResource(R.string.feature_infocenter_mega_grades_report_short, item.scale.reportText(it)),
						style = MaterialTheme.typography.labelMedium,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.primary,
						modifier = Modifier.padding(top = 2.dp)
					)
				}
			}
			Spacer(Modifier.width(8.dp))
			AverageBubble(item.average.total, item.scale)
			Icon(
				Icons.Outlined.KeyboardArrowDown,
				contentDescription = null,
				modifier = Modifier
					.padding(start = 4.dp)
					.rotate(arrow)
			)
		}

		AnimatedVisibility(
			visible = expanded,
			enter = expandVertically() + fadeIn(),
			exit = shrinkVertically() + fadeOut()
		) {
			Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
				MainSubjectDropdown(item.main, onSetMainSubject, item.scale)

				Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					AverageTile(
						stringResource(R.string.feature_infocenter_mega_grades_avg_oral),
						item.average.oral,
						item.scale,
						"${item.average.oralWeight} %",
						Modifier.weight(1f)
					)
					AverageTile(
						stringResource(R.string.feature_infocenter_mega_grades_avg_written),
						item.average.written,
						item.scale,
						"${item.average.writtenWeight} %",
						Modifier.weight(1f)
					)
					AverageTile(
						stringResource(R.string.feature_infocenter_mega_grades_avg_total),
						item.average.total,
						item.scale,
						item.average.total?.let { stringResource(R.string.feature_infocenter_mega_grades_report_short, item.scale.report(it)) },
						Modifier.weight(1f),
						highlight = true
					)
				}

				item.mix?.let { mix -> item.average.total?.let { second -> YearGradeCard(mix, second) } }

				Text(
					stringResource(R.string.feature_infocenter_mega_grades_distribution),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
				)
				Distribution(item.grades, item.scale)

				Text(
					stringResource(R.string.feature_infocenter_mega_grades_all),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
				)
				item.grades.forEachIndexed { index, grade ->
					if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
					GradeRow(grade, item.scale, onDelete = { deleting = grade })
				}

				MegaTextButton(onClick = onAddGrade, modifier = Modifier.padding(top = 6.dp)) {
					Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
					Text(
						stringResource(R.string.feature_infocenter_mega_grades_add_for, item.subject.displayName),
						modifier = Modifier.padding(start = 6.dp)
					)
				}
				// MEGA Untis: Notenrechner „Was brauche ich?“
				MegaTextButton(onClick = { calculator = true }) {
					Text("🎯")
					Text(
						stringResource(R.string.feature_infocenter_mega_need_button),
						modifier = Modifier.padding(start = 6.dp)
					)
				}
			}
		}
	}

	deleting?.let { grade ->
		MegaAlertDialog(
			onDismissRequest = { deleting = null },
			title = { Text(stringResource(R.string.feature_infocenter_mega_grades_delete_title)) },
			text = {
				if (item.scale == GradeScale.POINTS) Text(
					pointsText(item.scale.valueOf(grade)) + " · " + stringResource(grade.type.gradeLabel())
				)
				else Text(
					stringResource(
						R.string.feature_infocenter_mega_grades_delete_text,
						item.scale.format(item.scale.valueOf(grade)),
						stringResource(grade.type.gradeLabel())
					)
				)
			},
			confirmButton = {
				MegaTextButton(onClick = {
					onDeleteGrade(grade)
					deleting = null
				}) { Text(stringResource(R.string.feature_infocenter_mega_delete)) }
			},
			dismissButton = {
				MegaTextButton(onClick = { deleting = null }) { Text(stringResource(R.string.feature_infocenter_mega_cancel)) }
			}
		)
	}
}

/** MEGA Untis: Jahresnote aus beiden Halbjahren (Schätzung) */
@Composable
private fun YearGradeCard(mix: com.sapuseven.untis.core.domain.grades.YearMix, secondHalf: Double) {
	val year = mix.apply(secondHalf)
	Surface(
		shape = RoundedCornerShape(16.dp),
		color = MaterialTheme.colorScheme.tertiaryContainer,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 10.dp)
	) {
		Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Column(Modifier.weight(1f)) {
					Text(
						stringResource(R.string.feature_infocenter_mega_grades_year_title),
						style = MaterialTheme.typography.titleSmall,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.onTertiaryContainer
					)
					Text(
						stringResource(
							R.string.feature_infocenter_mega_grades_year_halves,
							GradeCalculator.formatAverage(mix.firstHalf),
							GradeCalculator.formatAverage(secondHalf)
						),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onTertiaryContainer
					)
				}
				Column(horizontalAlignment = Alignment.End) {
					Text(
						GradeCalculator.formatAverage(year),
						style = MaterialTheme.typography.titleLarge,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.onTertiaryContainer
					)
					Text(
						stringResource(R.string.feature_infocenter_mega_grades_report_short, GradeCalculator.reportGrade(year)),
						style = MaterialTheme.typography.labelMedium,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.onTertiaryContainer
					)
				}
			}
			Text(
				stringResource(
					if (mix.weighting == com.sapuseven.untis.core.domain.grades.HalfYearWeighting.SECOND_DOUBLE)
						R.string.feature_infocenter_mega_grades_year_double
					else R.string.feature_infocenter_mega_grades_year_equal
				) + " · " + stringResource(R.string.feature_infocenter_mega_grades_year_hint),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
				modifier = Modifier.padding(top = 6.dp)
			)
		}
	}
}

@Composable
private fun AverageBubble(total: Double?, scale: GradeScale) {
	val color = total?.let { scale.color(it) } ?: MaterialTheme.colorScheme.surfaceVariant
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(width = 58.dp, height = 40.dp)
			.background(color, RoundedCornerShape(12.dp))
	) {
		Text(
			total?.let(GradeCalculator::formatAverage) ?: "–",
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.Bold,
			color = if (total == null) MaterialTheme.colorScheme.onSurfaceVariant
			else if (color.luminance() > 0.5f) Color.Black else Color.White
		)
	}
}

@Composable
private fun AverageTile(label: String, value: Double?, scale: GradeScale, caption: String?, modifier: Modifier = Modifier, highlight: Boolean = false) {
	Surface(
		shape = RoundedCornerShape(16.dp),
		color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
		modifier = modifier
	) {
		Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)) {
			Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
			Text(
				value?.let(GradeCalculator::formatAverage) ?: "–",
				style = MaterialTheme.typography.titleLarge,
				fontWeight = FontWeight.Bold,
				color = value?.let { scale.color(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant
			)
			caption?.let {
				Text(
					it,
					style = MaterialTheme.typography.labelSmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
			}
		}
	}
}

/** Wie oft welche Note (1 bis 6) bzw. welche Punktzahl (15 bis 0) vorkommt – links steht immer das beste Ergebnis */
@Composable
private fun Distribution(grades: List<Grade>, scale: GradeScale) {
	val points = scale == GradeScale.POINTS
	val steps = if (points) (GradeScale.MAX_POINTS downTo 0).toList() else (1..6).toList()
	val counts = steps.associateWith { n ->
		grades.count {
			val value = scale.valueOf(it)
			// Zwischenwerte zählen zum schlechteren Ergebnis: „2–3“ zur 3, „9–10“ zu 9 Punkten
			if (points) ceil(value - 0.5).toInt() == n else value.roundToInt().coerceIn(1, 6) == n
		}
	}
	val max = (counts.values.maxOrNull() ?: 0).coerceAtLeast(1)
	Row(
		horizontalArrangement = Arrangement.spacedBy(if (points) 3.dp else 8.dp),
		verticalAlignment = Alignment.Bottom,
		modifier = Modifier
			.fillMaxWidth()
			.height(96.dp)
	) {
		steps.forEach { n ->
			val count = counts[n] ?: 0
			val fraction by animateFloatAsState(count.toFloat() / max, label = "distribution")
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				verticalArrangement = Arrangement.Bottom,
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
			) {
				if (count > 0) Text("$count", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
				Box(
					Modifier
						.fillMaxWidth()
						.height(56.dp * fraction + 3.dp)
						.background(
							if (count > 0) scale.color(n.toDouble()) else MaterialTheme.colorScheme.outlineVariant,
							RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
						)
				)
				Text(
					"$n",
					style = if (points) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
					maxLines = 1,
					softWrap = false,
					overflow = TextOverflow.Visible,
					modifier = Modifier.padding(top = 2.dp)
				)
			}
		}
	}
}

@Composable
private fun GradeRow(grade: Grade, scale: GradeScale, onDelete: () -> Unit) {
	val value = scale.valueOf(grade)
	Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
		val color = scale.color(value)
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(40.dp)
				.background(color, RoundedCornerShape(10.dp))
		) {
			Text(
				scale.format(value),
				style = MaterialTheme.typography.titleSmall,
				fontWeight = FontWeight.Bold,
				color = if (color.luminance() > 0.5f) Color.Black else Color.White
			)
		}
		Column(
			Modifier
				.weight(1f)
				.padding(horizontal = 12.dp)
		) {
			Text(
				stringResource(grade.type.gradeLabel()) + if (scale == GradeScale.POINTS) " · " + pointsAsNote(value) else "",
				style = MaterialTheme.typography.bodyMedium,
				fontWeight = FontWeight.Medium
			)
			Text(
				grade.date.toJavaLocalDate().format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEdMMMyyyy")) + " · " +
					stringResource(if (grade.type.written) R.string.feature_infocenter_mega_grade_counts_written else R.string.feature_infocenter_mega_grade_counts_oral),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			if (grade.note.isNotBlank()) Text(grade.note, style = MaterialTheme.typography.bodySmall)
		}
		IconButton(onClick = onDelete) {
			Icon(
				Icons.Outlined.Delete,
				contentDescription = stringResource(R.string.feature_infocenter_mega_delete),
				tint = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
internal fun SmallChip(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondaryContainer) {
	Surface(shape = RoundedCornerShape(50), color = color, modifier = modifier) {
		Text(
			text,
			style = MaterialTheme.typography.labelSmall,
			maxLines = 1,
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
		)
	}
}
