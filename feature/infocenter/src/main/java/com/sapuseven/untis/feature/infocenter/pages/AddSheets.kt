package com.sapuseven.untis.feature.infocenter.pages

import com.sapuseven.untis.core.ui.mega.MegaFilterChip
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import com.sapuseven.untis.core.ui.mega.pageBackdrop
import com.sapuseven.untis.core.ui.mega.LocalMenuBackdrop
import com.sapuseven.untis.core.ui.mega.MegaDropdownMenu
import com.sapuseven.untis.core.ui.mega.MegaTextField
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.MegaSegment
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.LocalAppBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.domain.grades.GradeScale
import com.sapuseven.untis.core.domain.grades.isMain
import com.sapuseven.untis.core.domain.grades.scaleOf
import com.sapuseven.untis.core.domain.region.HalfYearInfo
import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.domain.region.periodOrGuess
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.ui.dialogs.DatePickerDialog
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.megaDialogGlass
import com.sapuseven.untis.core.ui.mega.megaGlassEverywhere
import com.sapuseven.untis.core.ui.mega.rememberDialogBlurBehind
import com.sapuseven.untis.feature.infocenter.R
import com.sapuseven.untis.feature.infocenter.SubjectChoice
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.todayIn
import java.time.format.DateTimeFormatter

// MEGA Untis: nach Zählweise getrennt – oben alles Mündliche, darunter die schriftliche Arbeit
private val ORAL_GRADE_TYPES = listOf(GradeType.ORAL, GradeType.PRESENTATION, GradeType.VOCAB, GradeType.SHORT_TEST, GradeType.OTHER)
private val WRITTEN_GRADE_TYPES = listOf(GradeType.WRITTEN)
private val EXAM_TYPES = listOf(GradeType.WRITTEN, GradeType.SHORT_TEST, GradeType.VOCAB, GradeType.PRESENTATION, GradeType.ORAL, GradeType.OTHER)

/** Tendenz „zwischen zwei Noten“ (z. B. 2–3) */
private const val BETWEEN = 2

/** Eingabe einer neuen Note (MEGA Untis) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGradeSheet(
	subjects: List<SubjectChoice>?,
	book: GradeBook,
	preselected: SubjectChoice?,
	halfYear: HalfYearInfo?,
	onDismiss: () -> Unit,
	onSave: (subject: SubjectChoice, main: Boolean, type: GradeType, value: Double, date: LocalDate, note: String, scale: GradeScale, period: HalfYearPeriod) -> Unit,
) {
	var date by remember { mutableStateOf(today()) }
	// Oberstufenmodus: Das Schuljahr des gewählten Datums entscheidet, ob Noten oder Punkte eingetragen werden
	val period = halfYear.periodOrGuess(date)
	val scale = book.scaleOf(period.schoolYear)
	val inPoints = scale == GradeScale.POINTS
	// MEGA Untis: aus einer Fach-Karte geöffnet → Fach steht fest, keine Fächerliste und kein Haupt/Neben-Umschalter
	val fixedSubject = preselected != null
	var subject by remember { mutableStateOf(preselected) }
	var main by remember(subject, scale, if (inPoints) period.key else 0) {
		mutableStateOf(subject?.let { book.isMain(scale, period, it.short, it.long) } ?: false)
	}
	var type by rememberSaveable { mutableStateOf(GradeType.ORAL) }
	var grade by rememberSaveable { mutableIntStateOf(0) }
	var tendency by rememberSaveable { mutableIntStateOf(0) } // -1 = plus (besser), 0 = glatt, 1 = minus, 2 = zwischen (z. B. 2–3)
	var points by rememberSaveable { mutableIntStateOf(-1) } // -1 = noch nichts gewählt
	var pointsBetween by rememberSaveable { mutableStateOf(false) } // zwischen zwei Punktzahlen (z. B. 9–10)
	var note by rememberSaveable { mutableStateOf("") }

	val title = preselected?.let { stringResource(R.string.feature_infocenter_mega_grade_add_title_for, it.displayName) }
		?: stringResource(R.string.feature_infocenter_mega_grade_add_title)
	SheetFrame(title, onDismiss) { close ->
		if (!fixedSubject) {
			// Über „+“: nur Fächer ohne Noten in diesem Halbjahr – die anderen haben schon ihre eigene Karte.
			// Noten aus früheren Halbjahren zählen nicht, sonst fehlten am Anfang eines Halbjahres fast alle Fächer.
			val graded = remember(book, halfYear, period) {
				book.grades.filter { halfYear.periodOrGuess(it.date) == period }.map { it.subject.lowercase() }.toSet()
			}
			val withoutGrades = subjects?.filter { it.short.lowercase() !in graded }
			SubjectPicker(withoutGrades, emptyList(), subject) { subject = it }
			if (graded.isNotEmpty()) Text(
				stringResource(R.string.feature_infocenter_mega_grade_subject_graded_hint),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(top = 6.dp)
			)
		}

		if (subject != null && !fixedSubject) {
			SectionTitle(stringResource(if (inPoints) R.string.feature_infocenter_mega_points_weight_title else R.string.feature_infocenter_mega_grade_kind))
			MainSubjectToggle(main, scale) { main = it }
			Text(
				stringResource(R.string.feature_infocenter_mega_grade_kind_hint),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(top = 4.dp)
			)
		}

		SectionTitle(stringResource(R.string.feature_infocenter_mega_grade_type))
		TypeGroupLabel(stringResource(R.string.feature_infocenter_mega_grade_group_oral))
		TypePicker(ORAL_GRADE_TYPES, type, label = { it.gradeLabel() }) { type = it }
		TypeGroupLabel(stringResource(R.string.feature_infocenter_mega_grade_group_written))
		TypePicker(WRITTEN_GRADE_TYPES, type, label = { R.string.feature_infocenter_mega_grade_type_written_exam }) { type = it }

		SectionTitle(stringResource(if (inPoints) R.string.feature_infocenter_mega_points_title else R.string.feature_infocenter_mega_grade_value))
		if (inPoints) PointsInput(
			points = points,
			between = pointsBetween,
			onPoints = {
				points = it
				// „15–16“ gibt es nicht
				if (it == GradeScale.MAX_POINTS) pointsBetween = false
			},
			onBetween = { pointsBetween = it }
		)
		else NotesInput(
			grade = grade,
			tendency = tendency,
			onGrade = {
				grade = it
				// „6–7“ gibt es nicht
				if (it == 6 && tendency == BETWEEN) tendency = 0
			},
			onTendency = { tendency = it }
		)

		SectionTitle(stringResource(R.string.feature_infocenter_mega_date))
		DateButton(date) { date = it }

		MegaTextField(
			value = note,
			onValueChange = { note = it },
			label = { Text(stringResource(R.string.feature_infocenter_mega_note)) },
			singleLine = true,
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 12.dp)
		)

		val entered = if (inPoints) points >= 0 else grade > 0
		val value = if (inPoints) points + (if (pointsBetween) 0.5 else 0.0)
		else if (tendency == BETWEEN) grade + 0.5 else grade + tendency * 0.25
		MegaButton(
			enabled = subject != null && entered,
			onClick = {
				val s = subject ?: return@MegaButton
				onSave(s, main, type, value, date, note, scale, period)
				close()
			},
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 16.dp)
				.height(52.dp)
		) {
			Text(
				when {
					!entered -> stringResource(R.string.feature_infocenter_mega_save)
					inPoints -> stringResource(R.string.feature_infocenter_mega_points_save, pointsText(value))
					else -> stringResource(R.string.feature_infocenter_mega_grade_save, GradeCalculator.format(value))
				}
			)
		}
	}
}

/** Noten 1 bis 6 mit Tendenz */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.NotesInput(grade: Int, tendency: Int, onGrade: (Int) -> Unit, onTendency: (Int) -> Unit) {
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
		(1..6).forEach { n ->
			val selected = grade == n
			val color = gradeColor(n.toDouble())
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier
					.weight(1f)
					.aspectRatio(1f)
					.clip(RoundedCornerShape(14.dp))
					.background(if (selected) color else MaterialTheme.colorScheme.surfaceContainerHighest)
					.border(2.dp, if (selected) color else Color.Transparent, RoundedCornerShape(14.dp))
					.clickable { onGrade(n) }
			) {
				Text(
					"$n",
					style = MaterialTheme.typography.titleLarge,
					fontWeight = FontWeight.Bold,
					color = if (!selected) MaterialTheme.colorScheme.onSurface
					else if (color.luminance() > 0.5f) Color.Black else Color.White
				)
			}
		}
	}
	MegaSegmentedRow(
		Modifier
			.fillMaxWidth()
			.padding(top = 8.dp)
	) {
		// „2–3“: Lehrkräfte sagen oft nur ungefähr, zwischen welchen Noten es liegt – zählt als 2,5
		val between = if (grade in 1..5) "$grade–${grade + 1}" else stringResource(R.string.feature_infocenter_mega_grade_between)
		listOf(
			-1 to "+",
			0 to stringResource(R.string.feature_infocenter_mega_grade_plain),
			1 to "−",
			BETWEEN to between,
		).forEachIndexed { index, (value, text) ->
			MegaSegment(
				selected = tendency == value,
				onClick = { onTendency(value) },
				enabled = value != BETWEEN || grade != 6,
				shape = SegmentedButtonDefaults.itemShape(index, 4),
				icon = {},
				label = { Text(text, maxLines = 1) }
			)
		}
	}
	androidx.compose.animation.AnimatedVisibility(visible = tendency == BETWEEN && grade in 1..5) {
		Text(
			stringResource(
				R.string.feature_infocenter_mega_grade_between_hint,
				"$grade–${grade + 1}",
				GradeCalculator.formatAverage(grade + 0.5).trimEnd('0')
			),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(top = 6.dp, start = 4.dp)
		)
	}
}

/** Oberstufenmodus: Punkte 15 bis 0; „9–10“ geht auch, wenn die Lehrkraft es nur ungefähr sagt */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.PointsInput(points: Int, between: Boolean, onPoints: (Int) -> Unit, onBetween: (Boolean) -> Unit) {
	PointsGrid(points.takeIf { it >= 0 }, onPoints)
	androidx.compose.animation.AnimatedVisibility(visible = points in 0 until GradeScale.MAX_POINTS) {
		Column {
			val range = "$points–${points + 1}"
			MegaSegmentedRow(
				Modifier
					.fillMaxWidth()
					.padding(top = 8.dp)
			) {
				listOf(false to "$points", true to range).forEachIndexed { index, (value, text) ->
					MegaSegment(
						selected = between == value,
						onClick = { onBetween(value) },
						shape = SegmentedButtonDefaults.itemShape(index, 2),
						icon = {},
						label = { Text(text, maxLines = 1) }
					)
				}
			}
			if (between) Text(
				stringResource(
					R.string.feature_infocenter_mega_grade_between_hint,
					range,
					GradeCalculator.formatAverage(points + 0.5).trimEnd('0')
				),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.padding(top = 6.dp, start = 4.dp)
			)
		}
	}
}

/** Eingabe einer eigenen Prüfung (MEGA Untis) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExamSheet(
	subjects: List<SubjectChoice>?,
	known: List<SubjectChoice>,
	onDismiss: () -> Unit,
	onSave: (subject: SubjectChoice, type: GradeType, date: LocalDate, note: String) -> Unit,
) {
	var subject by remember { mutableStateOf<SubjectChoice?>(null) }
	var type by rememberSaveable { mutableStateOf(GradeType.WRITTEN) }
	var date by remember { mutableStateOf(today().plus(DatePeriod(days = 7))) }
	var note by rememberSaveable { mutableStateOf("") }

	SheetFrame(stringResource(R.string.feature_infocenter_mega_exam_add_title), onDismiss) { close ->
		Text(
			stringResource(R.string.feature_infocenter_mega_exam_add_hint),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
		)
		SubjectPicker(subjects, known, subject) { subject = it }

		SectionTitle(stringResource(R.string.feature_infocenter_mega_grade_type))
		TypePicker(EXAM_TYPES, type, label = { it.examLabel() }) { type = it }

		SectionTitle(stringResource(R.string.feature_infocenter_mega_date))
		DateButton(date) { date = it }

		MegaTextField(
			value = note,
			onValueChange = { note = it },
			label = { Text(stringResource(R.string.feature_infocenter_mega_exam_note)) },
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 12.dp)
		)

		MegaButton(
			enabled = subject != null,
			onClick = {
				val s = subject ?: return@MegaButton
				onSave(s, type, date, note)
				close()
			},
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 16.dp)
				.height(52.dp)
		) { Text(stringResource(R.string.feature_infocenter_mega_save)) }
	}
}

/** Eigene Hausaufgabe eintragen: Fach, bis wann, was zu tun ist (nur auf dem Handy) */
@Composable
fun AddHomeworkSheet(
	subjects: List<SubjectChoice>?,
	known: List<SubjectChoice>,
	onDismiss: () -> Unit,
	onSave: (subject: SubjectChoice, due: LocalDate, text: String) -> Unit,
) {
	var subject by remember { mutableStateOf<SubjectChoice?>(null) }
	var due by remember { mutableStateOf(today().plus(DatePeriod(days = 1))) }
	var text by rememberSaveable { mutableStateOf("") }

	SheetFrame(stringResource(R.string.feature_infocenter_mega_homework_add_title), onDismiss) { close ->
		Text(
			stringResource(R.string.feature_infocenter_mega_homework_add_hint),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
		)
		SubjectPicker(subjects, known, subject) { subject = it }

		SectionTitle(stringResource(R.string.feature_infocenter_mega_homework_due))
		DateButton(due) { due = it }

		MegaTextField(
			value = text,
			onValueChange = { text = it },
			label = { Text(stringResource(R.string.feature_infocenter_mega_homework_text)) },
			minLines = 2,
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 12.dp)
		)

		MegaButton(
			enabled = subject != null && text.isNotBlank(),
			onClick = {
				val s = subject ?: return@MegaButton
				onSave(s, due, text)
				close()
			},
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 16.dp)
				.height(52.dp)
		) { Text(stringResource(R.string.feature_infocenter_mega_save)) }
	}
}

/**
 * Inhalt des Fensters behält seine Wischbewegungen für sich: Am oberen oder unteren Ende wird das
 * Fenster nicht mehr mitgezogen (kein Springen, kein versehentliches Schließen). Schließen geht
 * weiter über den Griff oben, Tippen daneben oder „Zurück“.
 */
private val KeepScrollInSheet = object : NestedScrollConnection {
	override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
	override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetFrame(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
	val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
	val scope = rememberCoroutineScope()
	val close: () -> Unit = {
		scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() }
	}
	// MEGA Untis: mit Glas-Optik eine Glasscheibe wie die Pop-up-Fenster (Bildschirm dahinter unscharf ab Android 12)
	val glass = megaGlassEverywhere()
	ModalBottomSheet(
		onDismissRequest = onDismiss,
		sheetState = state,
		containerColor = if (glass) Color.Transparent else BottomSheetDefaults.ContainerColor,
		tonalElevation = if (glass) 0.dp else BottomSheetDefaults.Elevation,
		dragHandle = null,
		contentWindowInsets = { WindowInsets(0) },
	) {
		val glassModifier = if (glass) {
			val design = LocalMegaDesign.current
			val blur = rememberDialogBlurBehind(radius = if (design.glassBlur && !(design.liquidAll && LocalAppBackdrop.current != null)) design.glassBlurRadius else 0.dp, dim = 0f)
			// Liquid Glass: Das Fenster schwebt mit Abstand zum Rand, wie unter iOS 26
			if (design.liquidAll) Modifier.padding(8.dp).megaDialogGlass(RoundedCornerShape(38.dp), blur, corner = 38.dp)
			else Modifier.megaDialogGlass(BottomSheetDefaults.ExpandedShape, blur, openBottom = true)
		} else Modifier
		val sheetBackdrop = rememberPageBackdrop()
		androidx.compose.runtime.CompositionLocalProvider(LocalMenuBackdrop provides sheetBackdrop) {
		Column(
			glassModifier
				.pageBackdrop(sheetBackdrop)
				.fillMaxWidth()
				.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
		) {
			// Griff außerhalb des scrollbaren Bereichs: daran lässt sich das Fenster nach unten wegziehen
			BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
			Column(
				Modifier
					.nestedScroll(KeepScrollInSheet)
					.verticalScroll(rememberScrollState())
					.imePadding()
					.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
			) {
				Text(
					title,
					style = MaterialTheme.typography.headlineSmall,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.padding(bottom = 8.dp)
				)
				content(close)
			}
		}
		}
	}
}

/** Kleine Überschrift einer Gruppe von Notenarten („Mündlich“, „Schriftlich“) */
@Composable
private fun TypeGroupLabel(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.labelLarge,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
	)
}

@Composable
private fun SectionTitle(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.titleSmall,
		fontWeight = FontWeight.Bold,
		modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
	)
}

/** Auswahl aus den eigenen Fächern, dazu "Anderes Fach" zum Eintippen */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SubjectPicker(
	subjects: List<SubjectChoice>?,
	known: List<SubjectChoice>,
	selected: SubjectChoice?,
	onSelect: (SubjectChoice?) -> Unit,
) {
	SectionTitle(stringResource(R.string.feature_infocenter_mega_grade_subject))
	val options = remember(subjects, known, selected) {
		(subjects.orEmpty() + known + listOfNotNull(selected))
			.filter { it.short.isNotBlank() }
			.distinctBy { it.short }
			.sortedBy { it.displayName.lowercase() }
	}
	var custom by rememberSaveable { mutableStateOf(false) }
	var customName by rememberSaveable { mutableStateOf("") }

	if (subjects == null) Text(
		stringResource(R.string.feature_infocenter_mega_grade_subjects_loading),
		style = MaterialTheme.typography.bodySmall,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(bottom = 6.dp)
	)
	FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		options.forEach { option ->
			MegaFilterChip(
				selected = !custom && selected?.short == option.short,
				onClick = {
					custom = false
					onSelect(option)
				},
				label = { Text(option.displayName) }
			)
		}
		MegaFilterChip(
			selected = custom,
			onClick = {
				custom = true
				onSelect(customName.trim().takeIf { it.isNotEmpty() }?.let { SubjectChoice(it, it) })
			},
			label = { Text(stringResource(R.string.feature_infocenter_mega_grade_subject_other)) }
		)
	}
	if (custom) MegaTextField(
		value = customName,
		onValueChange = {
			customName = it
			onSelect(it.trim().takeIf { name -> name.isNotEmpty() }?.let { name -> SubjectChoice(name, name) })
		},
		label = { Text(stringResource(R.string.feature_infocenter_mega_grade_subject_name)) },
		singleLine = true,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 6.dp)
	)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TypePicker(types: List<GradeType>, selected: GradeType, label: (GradeType) -> Int, onSelect: (GradeType) -> Unit) {
	FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		types.forEach { type ->
			MegaFilterChip(
				selected = type == selected,
				onClick = { onSelect(type) },
				label = { Text(stringResource(label(type))) }
			)
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainSubjectToggle(main: Boolean, scale: GradeScale, onChange: (Boolean) -> Unit) {
	// MEGA Untis: schmal und ohne Haken – die Markierung reicht; die Gewichtung steht klein darunter
	MegaSegmentedRow(Modifier.fillMaxWidth().height(40.dp)) {
		listOf(true, false).forEachIndexed { index, value ->
			MegaSegment(
				selected = main == value,
				onClick = { onChange(value) },
				shape = SegmentedButtonDefaults.itemShape(index, 2),
				icon = {},
				label = {
					Text(
						stringResource(
							if (scale == GradeScale.POINTS) if (value) R.string.feature_infocenter_mega_points_weight_half else R.string.feature_infocenter_mega_points_weight_third
							else weightTitle(value, scale)
						),
						maxLines = 1
					)
				}
			)
		}
	}
	Text(
		stringResource(weightDescription(main, scale)),
		style = MaterialTheme.typography.bodySmall,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(top = 4.dp)
	)
}

/** „Hauptfach / Nebenfach“ bzw. im Oberstufenmodus „Klausuren zählen die Hälfte / ein Drittel“ */
private fun weightTitle(main: Boolean, scale: GradeScale) = when {
	scale == GradeScale.POINTS && main -> R.string.feature_infocenter_mega_points_weight_half_long
	scale == GradeScale.POINTS -> R.string.feature_infocenter_mega_points_weight_third_long
	main -> R.string.feature_infocenter_mega_main_subject
	else -> R.string.feature_infocenter_mega_side_subject
}

private fun weightDescription(main: Boolean, scale: GradeScale) = when {
	scale == GradeScale.POINTS && main -> R.string.feature_infocenter_mega_points_weight_half_for
	scale == GradeScale.POINTS -> R.string.feature_infocenter_mega_points_weight_third_for
	main -> R.string.feature_infocenter_mega_main_subject_desc
	else -> R.string.feature_infocenter_mega_side_subject_desc
}

/** Kleines Auswahlmenü „Hauptfach / Nebenfach“ für die Fach-Karte (statt der großen Umschaltfläche) */
@Composable
internal fun MainSubjectDropdown(main: Boolean, onChange: (Boolean) -> Unit, scale: GradeScale, modifier: Modifier = Modifier) {
	// MEGA Untis: runde Pille wie die übrigen Chips; das Menü als abgerundete (Glas-)Fläche im Stil der Pop-ups
	var open by remember { mutableStateOf(false) }
	val arrow by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "mainSubjectArrow")
	val glass = com.sapuseven.untis.core.ui.mega.megaGlassEverywhere()
	val pillColor = if (glass) megaSoftFill(0.14f) else MaterialTheme.colorScheme.secondaryContainer
	Box(modifier) {
		androidx.compose.material3.Surface(
			onClick = { open = true },
			shape = RoundedCornerShape(50),
			color = pillColor,
			border = com.sapuseven.untis.core.ui.mega.megaCardBorder()
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
			) {
				Text(
					stringResource(weightTitle(main, scale)),
					style = MaterialTheme.typography.labelLarge,
					fontWeight = FontWeight.Bold
				)
				if (scale == GradeScale.NOTES) Text(
					"  ·  " + stringResource(weightDescription(main, scale)),
					style = MaterialTheme.typography.labelMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1
				)
				Icon(
					Icons.Outlined.KeyboardArrowDown,
					contentDescription = null,
					modifier = Modifier
						.padding(start = 4.dp)
						.size(20.dp)
						.rotate(arrow)
				)
			}
		}
		MegaDropdownMenu(
			expanded = open,
			onDismissRequest = { open = false },
			offset = androidx.compose.ui.unit.DpOffset(0.dp, 6.dp),
			shape = RoundedCornerShape(22.dp),
			containerColor = if (glass) com.sapuseven.untis.core.ui.mega.megaDialogContainerColor() else MaterialTheme.colorScheme.surfaceContainerHighest,
			border = com.sapuseven.untis.core.ui.mega.megaCardBorder()
				?: androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
		) {
			Column(
				verticalArrangement = Arrangement.spacedBy(4.dp),
				modifier = Modifier.padding(horizontal = 6.dp)
			) {
				listOf(true, false).forEach { value ->
					val selected = value == main
					Row(
						verticalAlignment = Alignment.CenterVertically,
						modifier = Modifier
							.clip(RoundedCornerShape(16.dp))
							.background(if (selected) megaSoftFill(0.16f) else Color.Transparent)
							.clickable {
								open = false
								if (!selected) onChange(value)
							}
							.padding(horizontal = 14.dp, vertical = 10.dp)
					) {
						Box(
							Modifier
								.size(10.dp)
								.clip(RoundedCornerShape(50))
								.background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
						)
						Column(Modifier.padding(start = 12.dp, end = 8.dp)) {
							Text(
								stringResource(weightTitle(value, scale)),
								style = MaterialTheme.typography.titleSmall,
								fontWeight = FontWeight.Bold,
								color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
							)
							Text(
								stringResource(weightDescription(value, scale)),
								style = MaterialTheme.typography.bodySmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun DateButton(date: LocalDate, onChange: (LocalDate) -> Unit) {
	var picker by remember { mutableStateOf(false) }
	MegaOutlinedButton(onClick = { picker = true }) {
		Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
		Spacer(Modifier.size(8.dp))
		Text(date.toJavaLocalDate().format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEEdMMMMyyyy")))
	}
	if (picker) DatePickerDialog(
		initialSelection = date.toJavaLocalDate(),
		onDismiss = { picker = false },
		onDateSelected = {
			onChange(it.toKotlinLocalDate())
			picker = false
		}
	)
}

private fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault())
