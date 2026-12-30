package com.sapuseven.untis.feature.infocenter

import com.sapuseven.untis.core.ui.mega.liquidTouch
import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ScaffoldDefaults
import dev.chrisbanes.haze.HazeState
import com.sapuseven.untis.core.ui.mega.liquidButtonOrNull
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.MegaSegment
import com.sapuseven.untis.core.ui.mega.MegaDecorStyle
import com.sapuseven.untis.core.ui.mega.megaSeasonTopDecor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.pressScale
import com.sapuseven.untis.feature.infocenter.pages.AddExamSheet
import com.sapuseven.untis.feature.infocenter.pages.AddHomeworkSheet
import com.sapuseven.untis.feature.infocenter.pages.AddGradeSheet
import com.sapuseven.untis.feature.infocenter.pages.GradesPage
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.feature.infocenter.pages.ExamList
import com.sapuseven.untis.feature.infocenter.pages.HomeworkList

/** Bildschirm "Prüfungen & Noten" mit zwei Reitern und Plus-Knopf (MEGA Untis) */
@Composable
fun ExamsScreen(
	viewModel: InfoCenterViewModel = hiltViewModel(),
	gradesViewModel: GradesViewModel = hiltViewModel(),
	onBackClick: () -> Unit,
) {
	val state by viewModel.eventsState.collectAsStateWithLifecycle()
	val colors by viewModel.timetableColors.collectAsStateWithLifecycle()
	val book by gradesViewModel.book.collectAsStateWithLifecycle()
	val subjects by gradesViewModel.subjects.collectAsStateWithLifecycle()
	val halfYear by gradesViewModel.halfYear.collectAsStateWithLifecycle()
	val halfYearHintSeen by gradesViewModel.halfYearHintSeen.collectAsStateWithLifecycle()
	var page by rememberSaveable { mutableIntStateOf(0) }
	var addExam by rememberSaveable { mutableStateOf(false) }
	var addGrade by rememberSaveable { mutableStateOf(false) }
	var gradeSubject by remember { mutableStateOf<SubjectChoice?>(null) }

	// Liquid Glass: Der Umschalter gehört zur schwebenden Kopfzeile, die Listen laufen darunter durch
	val switcherInHeader = LocalMegaDesign.current.liquidAll
	EventsScaffold(stringResource(R.string.feature_infocenter_mega_exams_title), onBackClick, header = {
		if (switcherInHeader) PageSwitcher(page) { page = it }
	}, content = {
		Column(Modifier.fillMaxSize()) {
			if (!switcherInHeader) PageSwitcher(page) { page = it }
			AnimatedContent(
				targetState = page,
				transitionSpec = {
					val direction = if (targetState > initialState) 1 else -1
					// ohne Größen-Animation: sie würde die Listen unter der Kopfzeile kurz abschneiden
					(slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith
						(slideOutHorizontally { -it / 4 * direction } + fadeOut()) using null
				},
				label = "examsGradesPage",
				modifier = Modifier.weight(1f)
			) { current ->
				if (current == 0) ExamList(
					state = state,
					colors = colors,
					ownExams = book?.ownExams.orEmpty(),
					onDeleteOwn = { gradesViewModel.deleteExam(it.id) }
				)
				else GradesPage(
					book = book,
					colors = colors,
					onAddGrade = {
						gradeSubject = it
						addGrade = true
					},
					onDeleteGrade = { gradesViewModel.deleteGrade(it.id) },
					onSetMainSubject = gradesViewModel::setMainSubject,
					onSetScale = gradesViewModel::setScale,
					halfYear = halfYear,
					hintSeen = halfYearHintSeen,
					onHintSeen = gradesViewModel::markHalfYearHintSeen
				)
			}
		}
	}, floating = { backdrop ->
		AddButton(
			backdrop = backdrop,
			contentDescription = stringResource(
				if (page == 0) R.string.feature_infocenter_mega_exam_add_title else R.string.feature_infocenter_mega_grade_add_title
			),
			onClick = {
				if (page == 0) addExam = true
				else {
					gradeSubject = null
					addGrade = true
				}
			},
			modifier = Modifier
				.align(Alignment.BottomEnd)
				.padding(end = 20.dp, bottom = 20.dp + LocalMegaDesign.current.bottomBarSpace)
		)
	})

	if (addExam) AddExamSheet(
		subjects = subjects,
		known = book?.grades.orEmpty().map { SubjectChoice(it.subject, it.subjectLong) } +
			book?.ownExams.orEmpty().map { SubjectChoice(it.subject, it.subjectLong) },
		onDismiss = { addExam = false },
		onSave = gradesViewModel::addExam
	)
	if (addGrade) AddGradeSheet(
		subjects = subjects,
		book = book ?: GradeBook(),
		preselected = gradeSubject,
		halfYear = halfYear,
		onDismiss = { addGrade = false },
		onSave = gradesViewModel::addGrade
	)
}

/** Umschalter oben: Prüfungen | Noten */
@Composable
private fun PageSwitcher(page: Int, onChange: (Int) -> Unit) {
	val labels = listOf(R.string.feature_infocenter_mega_tab_exams, R.string.feature_infocenter_mega_tab_grades)
	if (LocalMegaDesign.current.liquidAll) {
		MegaSegmentedRow(
			Modifier
				.padding(horizontal = 16.dp, vertical = 4.dp)
				.fillMaxWidth(),
			inHeader = true
		) {
			labels.forEachIndexed { index, label ->
				MegaSegment(selected = page == index, onClick = { onChange(index) }, shape = CircleShape, icon = {}) {
					Text(stringResource(label), maxLines = 1)
				}
			}
		}
		return
	}
	Row(
		modifier = Modifier
			.padding(horizontal = 16.dp, vertical = 4.dp)
			.fillMaxWidth()
			.height(48.dp)
			.glassCard(CircleShape, panel = true)
			.padding(4.dp)
	) {
		labels.forEachIndexed { index, label ->
			val selected = page == index
			val container by animateColorAsState(
				if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, label = "pageTab"
			)
			val interaction = remember { MutableInteractionSource() }
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
					.pressScale(interaction, 0.97f)
					.clip(CircleShape)
					.background(container)
					.clickable(interaction, ripple(), role = Role.Tab) { onChange(index) }
					.semantics { this.selected = selected }
			) {
				Text(
					stringResource(label),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
					color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
	}
}

/** Runder Plus-Knopf, im neuen Design aus Glas */
@Composable
private fun AddButton(contentDescription: String, onClick: () -> Unit, backdrop: HazeState?, modifier: Modifier = Modifier) {
	val interaction = remember { MutableInteractionSource() }
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.size(64.dp)
			.let { if (backdrop != null) it.liquidTouch(CircleShape, 1.1f) else it.pressScale(interaction) }
			.let {
				it.liquidButtonOrNull(backdrop) ?: it
					.shadow(10.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.primary)
					.glassCard(CircleShape, selected = true)
			}
			.clickable(interaction, ripple(), onClick = onClick)
	) {
		Icon(
			Icons.Outlined.Add,
			contentDescription = contentDescription,
			tint = MaterialTheme.colorScheme.onPrimaryContainer,
			modifier = Modifier.size(30.dp)
		)
	}
}

/** Eigener Bildschirm "Hausaufgaben" mit Plus-Knopf für eigene Hausaufgaben (MEGA Untis) */
@Composable
fun HomeworkScreen(
	viewModel: InfoCenterViewModel = hiltViewModel(),
	gradesViewModel: GradesViewModel = hiltViewModel(),
	onBackClick: () -> Unit,
) {
	val state by viewModel.eventsState.collectAsStateWithLifecycle()
	val colors by viewModel.timetableColors.collectAsStateWithLifecycle()
	val book by gradesViewModel.book.collectAsStateWithLifecycle()
	val subjects by gradesViewModel.subjects.collectAsStateWithLifecycle()
	var addHomework by rememberSaveable { mutableStateOf(false) }
	EventsScaffold(stringResource(R.string.feature_infocenter_homework), onBackClick, content = {
		HomeworkList(
			state, colors,
			onToggleDone = { viewModel.setHomeworkCompleted(it.id, !it.completed) },
			ownHomework = book?.ownHomework.orEmpty(),
			onToggleOwn = { gradesViewModel.setHomeworkDone(it.id, !it.done) },
			onDeleteOwn = { gradesViewModel.deleteHomework(it.id) }
		)
	}, floating = { backdrop ->
		AddButton(
			backdrop = backdrop,
			contentDescription = stringResource(R.string.feature_infocenter_mega_homework_add_title),
			onClick = { addHomework = true },
			modifier = Modifier
				.align(Alignment.BottomEnd)
				.padding(end = 20.dp, bottom = 20.dp + LocalMegaDesign.current.bottomBarSpace)
		)
	})
	if (addHomework) AddHomeworkSheet(
		subjects = subjects,
		known = book?.ownHomework.orEmpty().map { SubjectChoice(it.subject, it.subjectLong) } +
			book?.grades.orEmpty().map { SubjectChoice(it.subject, it.subjectLong) },
		onDismiss = { addHomework = false },
		onSave = gradesViewModel::addHomework
	)
}

/** Eigener Bildschirm "Fehlzeiten" (aus der Seitenleiste, MEGA Untis) */
@Composable
fun AbsencesScreen(viewModel: InfoCenterViewModel = hiltViewModel(), onBackClick: () -> Unit) {
	val state by viewModel.schoolYearAbsences.collectAsStateWithLifecycle()
	EventsScaffold(stringResource(R.string.feature_infocenter_mega_absences_title), onBackClick) {
		com.sapuseven.untis.feature.infocenter.pages.AbsenceList(state)
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventsScaffold(
	title: String,
	onBackClick: () -> Unit,
	header: @Composable () -> Unit = {},
	floating: @Composable BoxScope.(backdrop: HazeState?) -> Unit = {},
	content: @Composable BoxScope.() -> Unit,
) {
	// Eigene Aufnahme nur dieser Seite (ohne den Knopf), die der Knopf aus Glas bricht
	val backdrop = rememberPageBackdrop()
	Box(Modifier.fillMaxSize()) {
		MegaScaffold(
			// MEGA Untis: „Glas-Optik überall“ – Farbverlauf hinter der Seite (deckend, liegt über dem Stundenplan)
			modifier = Modifier.megaBackdrop(),
			backdrop = backdrop,
			containerColor = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
			topBar = {
				Column {
					CenterAlignedTopAppBar(
						modifier = Modifier.megaSeasonTopDecor(MegaDecorStyle.LIGHTS),
						title = { Text(title) },
						colors = megaTopBarColors(TopAppBarDefaults.centerAlignedTopAppBarColors()),
					)
					header()
				}
			}
		) { padding ->
			Box(Modifier.padding(padding).fillMaxSize()) { content() }
		}
		Box(Modifier.fillMaxSize().windowInsetsPadding(ScaffoldDefaults.contentWindowInsets)) { floating(backdrop) }
	}
}
