package com.sapuseven.untis.feature.timetable.details

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.offset
import com.sapuseven.untis.core.ui.mega.LocalUnderHeader
import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaTextField
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.sapuseven.untis.core.ui.mega.DetailsBlock
import com.sapuseven.untis.core.ui.mega.DetailsLayout

import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.core.ui.mega.megaTopBarColors
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.timetable.TimetableAccess
import com.sapuseven.untis.core.domain.timetable.classes
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.domain.timetable.isExam
import com.sapuseven.untis.core.domain.timetable.isTeacherAbsent
import com.sapuseven.untis.core.domain.timetable.isProjected
import com.sapuseven.untis.core.domain.timetable.isIrregular
import com.sapuseven.untis.core.domain.timetable.rooms
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.domain.timetable.teachers
import com.sapuseven.untis.core.domain.timetable.toLongString
import com.sapuseven.untis.core.model.timetable.Attachment
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.common.ClickableUrlText
import com.sapuseven.untis.core.ui.common.HorizontalPagerIndicator
import com.sapuseven.untis.core.ui.functional.None
import com.sapuseven.untis.core.ui.functional.bottomInsets
import com.sapuseven.untis.feature.timetable.R
import kotlinx.coroutines.launch
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun PeriodDetailsScreen(
	viewModel: PeriodDetailsViewModel = hiltViewModel(),
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	useSharedBounds: Boolean = true,
	initialPeriodId: Long,
	onBackClick: () -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	//periodItems: List<PeriodItem>,
	//onDismiss: (requestedElement: ElementEntity?) -> Unit,
	//absenceCheckViewModel: AbsenceCheckViewModel = hiltViewModel()
) = with(sharedTransitionScope) {
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val lateness by viewModel.lateness.collectAsStateWithLifecycle()
	val latenessAskAll by viewModel.latenessAskAll.collectAsStateWithLifecycle()
	val latenessEnabled by viewModel.latenessEnabled.collectAsStateWithLifecycle()
	val notes by viewModel.notes.collectAsStateWithLifecycle()
	val detailsLayouts by viewModel.detailsLayouts.collectAsStateWithLifecycle()
	val mySubjects by viewModel.mySubjects.collectAsStateWithLifecycle()
	val detailsShowEmpty by viewModel.detailsShowEmpty.collectAsStateWithLifecycle()
	var showLayoutDialog by rememberSaveable { mutableStateOf(false) }

	// MEGA Untis: gesperrte Stundenpläne (Lehrkraft, Klasse, Raum) nicht einfach leer öffnen, sondern nachfragen
	val scope = rememberCoroutineScope()
	var checkingAccess by remember { mutableStateOf(false) }
	var lockedTimetable by remember { mutableStateOf<Pair<Element, TimetableAccess>?>(null) }
	val openTimetable: (Element) -> Unit = { element ->
		if (!checkingAccess) scope.launch {
			checkingAccess = true
			val access = try {
				viewModel.timetableAccess(element)
			} finally {
				checkingAccess = false
			}
			// inzwischen geschlossen? Dann nichts mehr öffnen
			if (animatedVisibilityScope.transition.targetState != EnterExitState.Visible) return@launch
			if (access == TimetableAccess.OPEN) onElementClick(element.id, element.type)
			else lockedTimetable = element to access
		}
	}
	lockedTimetable?.let { (element, access) ->
		LockedTimetableDialog(
			element = element,
			access = access,
			onDismiss = { lockedTimetable = null },
			onOpen = {
				lockedTimetable = null
				onElementClick(element.id, element.type)
			},
		)
	}
	val pagerState = rememberPagerState(uiState.initialPeriod) { uiState.periods.size }

	// MEGA Untis: Stunden-Details anordnen – Vorschau mit der gerade offenen Stunde
	if (showLayoutDialog) uiState.periods.getOrNull(pagerState.currentPage)?.let { current ->
		LaunchedEffect(Unit) { viewModel.loadMySubjects() }
		val layouts = detailsLayouts ?: com.sapuseven.untis.core.ui.mega.DetailsLayouts()
		val subject = current.teamsSubject()
		DetailsLayoutEditorDialog(
			initial = layouts,
			// gibt es für dieses Fach schon eine eigene Anordnung, gleich die öffnen
			initialSubject = subject?.takeIf { layouts.hasOwn(it) },
			subjects = subjectChoices(current, mySubjects),
			initialShowEmpty = detailsShowEmpty,
			period = current,
			details = uiState.details[current.id],
			note = notes[com.sapuseven.untis.core.domain.notes.LessonNotes.keyFor(current)],
			lateness = lateness,
			latenessEnabled = latenessEnabled,
			onDismiss = { showLayoutDialog = false },
			onSave = viewModel::saveDetailsLayout,
		)
	}

	// MEGA Untis: mit „Glas-Optik überall“ liegen die Listeneinträge durchsichtig auf dem Farbverlauf
	// (vorher deckende helle Streifen bei Lehrkraft/Klasse/Raum)
	com.sapuseven.untis.core.ui.mega.MegaGlassSurfaces {
	MegaScaffold(
		// MEGA Untis: „Glas-Optik überall“ – deckender Farbverlauf (die Details liegen über dem Stundenplan)
		containerColor = megaScreenColor(),
		contentColor = MaterialTheme.colorScheme.onBackground,
		topBar = {
			CenterAlignedTopAppBar(
				colors = megaTopBarColors(TopAppBarDefaults.centerAlignedTopAppBarColors()),
				title = {
					Text(
						/*absenceCheckUiState.detailedPerson?.fullName()
							?:*/ stringResource(id = R.string.feature_timetable_lesson_details)
					)
				},
				navigationIcon = {
					MegaBarIconButton(onClick = {
						/*if (absenceCheckUiState.visible)
							absenceCheckViewModel.hide()
						else*/
						onBackClick()
					}) {
						Icon(
							imageVector = Icons.Outlined.Close,
							contentDescription = stringResource(id = com.sapuseven.untis.core.ui.R.string.core_ui_action_close)
						)
					}
				},
				/*actions = {
					if (BuildConfig.DEBUG)
						DebugTimetableItemDetailsAction(periodItems, uiState.periodDataMap)
				}*/
			)
		},
		contentWindowInsets = WindowInsets.None,
		modifier = (if (useSharedBounds) Modifier
			.sharedBounds(
				sharedContentState = rememberSharedContentState(key = "period-${uiState.periods[pagerState.currentPage]?.id ?: initialPeriodId}"),
				animatedVisibilityScope = animatedVisibilityScope
			) else Modifier).megaBackdrop()
	) { paddingValues ->
		Surface(
			modifier = Modifier
				.fillMaxSize()
				// Liquid Glass: Die Karten laufen unter der Kopfzeile durch
				.padding(
					start = paddingValues.calculateStartPadding(LocalLayoutDirection.current),
					end = paddingValues.calculateEndPadding(LocalLayoutDirection.current),
					bottom = paddingValues.calculateBottomPadding(),
					top = if (LocalUnderHeader.current > 0.dp) 0.dp else paddingValues.calculateTopPadding()
				),
			color = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
		) {
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				modifier = Modifier
					.fillMaxSize()
			) {
				// Zugriff auf den angetippten Stundenplan wird geprüft (bei langsamem Internet sichtbar).
				// Liegt ohne eigene Höhe über den Karten, damit sich nichts verschiebt.
				Box(
					Modifier
						.fillMaxWidth()
						.height(0.dp)
						.offset(y = LocalUnderHeader.current)
						.zIndex(1f)
				) {
					androidx.compose.animation.AnimatedVisibility(
						visible = checkingAccess,
						enter = fadeIn(tween(150, delayMillis = 250)),
						exit = fadeOut(tween(100)),
						modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true),
					) {
						LinearProgressIndicator(Modifier.fillMaxWidth())
					}
				}

				HorizontalPager(
					state = pagerState,
					modifier = Modifier
						.weight(1f)
				) { page ->
					uiState.periods[page]?.also { period ->
						TimetableItemDetailsDialogPage(
							period = period,
							periodData = null,//uiState.periodDataMap[periodItem.id],
							details = uiState.details[period.id],
							onToggleHomework = viewModel::toggleHomework,
							lateness = lateness,
							latenessAskAll = latenessAskAll,
							latenessEnabled = latenessEnabled,
							onSaveLateness = { viewModel.saveLateness(period, it) },
							onRemoveLateness = { viewModel.removeLateness(period) },
							onLatenessAsk = { viewModel.setLatenessAsk(period, it) },
							note = notes[com.sapuseven.untis.core.domain.notes.LessonNotes.keyFor(period)],
							onSaveNote = { text, reminder -> viewModel.saveNote(period, text, reminder) },
							onDeleteNote = { viewModel.deleteNote(period) },
							layout = detailsLayouts?.forSubject(period.teamsSubject()),
							showEmpty = detailsShowEmpty,
							onEditLayout = { showLayoutDialog = true },
							//error = error,
							//viewModel = viewModel,
							onElementClick = openTimetable,
							/*onAbsenceCheck = { periodData ->
								absenceCheckViewModel.show(periodItem, periodData, uiState.studentData)
							}*/
						)
					}
				}

				if (uiState.periods.size > 1)
					HorizontalPagerIndicator(
						pagerState = pagerState,
						activeColor = MaterialTheme.colorScheme.primary,
						inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
						modifier = Modifier
							.align(Alignment.CenterHorizontally)
							.padding(16.dp)
							.bottomInsets()
					)
			}
		}
	}
	}
}


@Composable
private fun TimetableItemDetailsDialogPage(
	period: Period,
	periodData: Nothing?,//PeriodData?,
	details: LessonDetailsState? = null,
	onToggleHomework: (com.sapuseven.untis.core.model.timetable.LessonHomework) -> Unit = {},
	lateness: com.sapuseven.untis.core.domain.lateness.TeacherLatenessData? = null,
	latenessAskAll: Boolean = false,
	latenessEnabled: Boolean = true,
	onSaveLateness: (Int) -> Unit = {},
	onRemoveLateness: () -> Unit = {},
	onLatenessAsk: (Boolean) -> Unit = {},
	note: com.sapuseven.untis.core.model.notes.LessonNote? = null,
	onSaveNote: (String, com.sapuseven.untis.core.model.notes.NoteReminder) -> Unit = { _, _ -> },
	onDeleteNote: () -> Unit = {},
	layout: DetailsLayout? = DetailsLayout(),
	showEmpty: Boolean = true,
	onEditLayout: () -> Unit = {},
	error: Throwable? = null,
	onElementClick: (element: Element) -> Unit,
	//onAbsenceCheck: (periodData: PeriodData) -> Unit,
	//viewModel: TimetableItemDetailsDialogViewModel = hiltViewModel()
) {
	val uriHandler = LocalUriHandler.current
	val title = period.subjects.toLongString().let { title ->
		if (period.isProjected())
			stringResource(R.string.feature_timetable_lesson_projected, title)
		else if (period.isCancelled())
			stringResource(R.string.feature_timetable_lesson_cancelled, title)
		else if (period.isExam())
			stringResource(R.string.feature_timetable_lesson_exam, title)
		else if (period.isTeacherAbsent())
			stringResource(R.string.feature_timetable_lesson_teacher_absent, title)
		else if (period.isIrregular())
			stringResource(R.string.feature_timetable_lesson_irregular, title)
		else
			title
	}

	val errorMessage = error?.message?.let { stringResource(id = R.string.feature_timetable_error_details, it) }

	val time = stringResource(
		R.string.feature_timetable_main_dialog_itemdetails_timeformat,
		period.startDateTime.toJavaLocalDateTime().format(
			DateTimeFormatter.ofLocalizedTime(
				FormatStyle.SHORT
			)
		),
		period.endDateTime.toJavaLocalDateTime().format(
			DateTimeFormatter.ofLocalizedTime(
				FormatStyle.SHORT
			)
		)
	)

	var errorDialog by rememberSaveable { mutableStateOf<String?>(null) }

	var attachmentsDialog by rememberSaveable {
		mutableStateOf<List<Attachment>?>(
			null
		)
	}

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(top = LocalUnderHeader.current)
			.bottomInsets()
	) {
		Icon(
			painter = painterResource(com.sapuseven.untis.core.ui.R.drawable.core_ui_subject),
			contentDescription = null,
			tint = MaterialTheme.colorScheme.tertiary,
			modifier = Modifier
				.padding(top = 24.dp, bottom = 8.dp)
				.size(48.dp)
		)

		Text(
			text = title,
			style = MaterialTheme.typography.headlineSmall,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(horizontal = 8.dp)
		)

		Text(
			text = time,
			style = MaterialTheme.typography.labelLarge,
			modifier = Modifier.padding(top = 8.dp)
		)

		if (period.isProjected()) {
			Text(
				text = stringResource(R.string.feature_timetable_projected_hint),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
				modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp)
			)
		}

		Spacer(Modifier.height(16.dp))

		// MEGA Untis: Blöcke in der eingestellten Reihenfolge und Größe (Einstellungen → Stundenplan)
		if (layout != null) LessonDetailBlocks(
			period = period,
			details = details,
			layout = layout,
			showEmpty = showEmpty,
			note = note,
			lateness = lateness,
			latenessAskAll = latenessAskAll,
			latenessEnabled = latenessEnabled,
			onElementClick = onElementClick,
			onToggleHomework = onToggleHomework,
			onSaveNote = onSaveNote,
			onDeleteNote = onDeleteNote,
			onSaveLateness = onSaveLateness,
			onRemoveLateness = onRemoveLateness,
			onLatenessAsk = onLatenessAsk,
		)

		// Lesson homeworks
		period.homeworks.forEach { homeWork ->
			val endDate = homeWork.endDate

			ListItem(
				headlineContent = {
					ClickableUrlText(homeWork.text) {
						uriHandler.openUri(it)
					}
				},
				supportingContent = {
					Text(
						stringResource(
							id = R.string.feature_timetable_homeworks_due_time,
							endDate.toJavaLocalDate().format(
								DateTimeFormatter.ofPattern(
									stringResource(R.string.feature_timetable_homeworks_due_time_format)
								)
							)
						)
					)
				},
				leadingContent = {
					Icon(
						painter = painterResource(id = R.drawable.infocenter_homework),
						contentDescription = stringResource(id = R.string.feature_timetable_homework),
						tint = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(horizontal = 8.dp)
					)
				},
				trailingContent = if (homeWork.attachments.isNotEmpty()) {
					{
						IconButton(onClick = {
							attachmentsDialog = homeWork.attachments
						}) {
							Icon(
								painter = painterResource(id = R.drawable.infocenter_attachments),
								contentDescription = stringResource(id = R.string.feature_timetable_infocenter_messages_attachments)
							)
						}
					}
				} else null
			)
		}

		// Lesson exam
		period.exam?.also { exam ->
			ListItem(
				headlineContent = {
					Text(exam.name ?: stringResource(id = R.string.feature_timetable_exam))
				},
				supportingContent = exam.text?.let { { Text(it) } },
				leadingContent = {
					Icon(
						painter = painterResource(id = R.drawable.infocenter_exam),
						contentDescription = stringResource(id = R.string.feature_timetable_exam),
						tint = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(horizontal = 8.dp)
					)
				}
			)
		}

		// Online lesson
		if (period.onlinePeriod == true) {
			ListItem(
				headlineContent = { Text(stringResource(R.string.feature_timetable_lesson_online)) },
				leadingContent = {
					Icon(
						painter = painterResource(id = R.drawable.feature_timetable_lesson_online),
						contentDescription = stringResource(id = R.string.feature_timetable_lesson_info),
						tint = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(horizontal = 8.dp)
					)
				},
				trailingContent = period.onlinePeriodLink?.let {
					{
						IconButton(onClick = {
							uriHandler.openUri(it)
						}) {
							Icon(
								painter = painterResource(id = R.drawable.feature_timetable_open_in_new),
								contentDescription = stringResource(R.string.feature_timetable_open_link)
							)
						}
					}
				}
			)
		}

		// Lesson absence check
		/*if (period.rights.contains(PeriodRight.READ_STUD_ABSENCE))
			ListItemWithPeriodData(
				periodData = periodData,
				error = error,
				headlineContent = {
					Text(stringResource(id = R.string.feature_timetable_absences))
				},
				supportingContent = {
					Text(
						stringResource(
							if (it.absenceChecked) R.string.feature_timetable_dialog_absences_checked
							else R.string.feature_timetable_dialog_absences_not_checked
						)
					)
				},
				leadingContent = {
					Icon(
						painter = painterResource(
							if (it?.absenceChecked == true)
								R.drawable.feature_timetable_absences_checked
							else
								R.drawable.feature_timetable_absences
						),
						contentDescription = stringResource(id = R.string.feature_timetable_absences),
						tint = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(horizontal = 8.dp)
					)
				},
				onClick = {
					errorMessage?.let {
						errorDialog = it
					} ?: periodData?.let {
						if (period.can(PeriodRight.WRITE_STUD_ABSENCE)) {
							onAbsenceCheck(it)
						}
					}
				}
			)

		// Lesson topic
		val uiState by viewModel.uiState.collectAsStateWithLifecycle()
		val lessonTopicUiState by viewModel.lessonTopicUiState.collectAsStateWithLifecycle()
		val visibleLessonTopic = uiState.newLessonTopics[periodData?.ttId] ?: periodData?.topic?.text ?: ""

		if (period.can(PeriodRight.READ_LESSONTOPIC))
			ListItemWithPeriodData(
				periodData = periodData,
				error = error,
				headlineContent = {
					Text(stringResource(id = R.string.feature_timetable_lessontopic))
				},
				supportingContent = {
					Text(
						visibleLessonTopic.ifBlank {
							if (period.can(PeriodRight.WRITE_LESSONTOPIC))
								stringResource(R.string.feature_timetable_hint_tap_to_edit)
							else
								stringResource(R.string.feature_timetable_lessontopic_none)
						}
					)
				},
				leadingContent = {
					Icon(
						painter = painterResource(id = R.drawable.feature_timetable_lessontopic),
						contentDescription = stringResource(id = R.string.feature_timetable_lessontopic),
						tint = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(horizontal = 8.dp)
					)
				},
				onClick = {
					errorMessage?.let {
						errorDialog = it
					} ?: run {
						if (period.can(PeriodRight.WRITE_LESSONTOPIC)) {
							viewModel.showLessonTopic(period.id, visibleLessonTopic)
						}
					}
				}
			)

		errorDialog?.let { error ->
			MegaAlertDialog(
				onDismissRequest = { errorDialog = null },
				title = { Text(stringResource(id = R.string.feature_timetable_error)) },
				text = { Text(error) },
				confirmButton = {
					MegaTextButton(
						onClick = { errorDialog = null }
					) {
						Text(stringResource(id = R.string.feature_timetable_ok))
					}
				}
			)
		}

		attachmentsDialog?.let { attachments ->
			AttachmentsDialog(
				attachments = attachments,
				onDismiss = { attachmentsDialog = null }
			)
		}

		lessonTopicUiState.periodId?.let { periodId ->
			LessonTopicDialog(
				uiState = lessonTopicUiState,
				text = lessonTopicUiState.lessonTopic,
				onTextChanged = { viewModel.setLessonTopic(it) },
				onConfirm = {
					viewModel.submitLessonTopic(periodId, lessonTopicUiState.lessonTopic)
				},
				onDismiss = {
					viewModel.resetLessonTopicState()
				}
			)
		}*/

		// MEGA Untis: Blöcke direkt von hier aus anordnen / ausblenden
		androidx.compose.material3.TextButton(
			onClick = onEditLayout,
			modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
		) {
			Text(stringResource(com.sapuseven.untis.core.ui.R.string.core_ui_mega_details_layout_title))
		}
	}
}

/*	var dismissed by rememberSaveable { mutableStateOf(false) }
	val pagerState = rememberPagerState(initialPage) { periodItems.size }
	val error by remember { mutableStateOf<Throwable?>(null) }

	val uiState by viewModel.uiState.collectAsStateWithLifecycle()
	val absenceCheckUiState by absenceCheckViewModel.uiState.collectAsStateWithLifecycle()

	val absenceCheckViewModel: AbsenceCheckViewModel = hiltViewModel()

	fun dismiss(requestedElement: ElementEntity? = null) {
		onDismiss(requestedElement)
		dismissed = true
	}

	BackHandler(
		enabled = !dismissed,
	) {
		dismiss()
	}

	LaunchedEffect(Unit) {
		val periods = periodItems.map { it }.toSet()
		Log.d("TimetableItemDetailsDlg", "Fetching period data for ${periods.map { it.id }}")
		viewModel.loadPeriodData(periods)
	}

	LaunchedEffect(absenceCheckUiState.periodData) {
		absenceCheckUiState.periodData?.let { updatedPeriodData ->
			viewModel.updatePeriodData(updatedPeriodData)
		}
	}

	AppScaffold(
		floatingActionButton = {
			AnimatedVisibility(
				visible = absenceCheckUiState.visible,
				enter = scaleIn(),
				exit = scaleOut()
			) {
				FloatingActionButton(
					modifier = Modifier.Companion.bottomInsets(),
					containerColor = MaterialTheme.colorScheme.primary,
					contentColor = MaterialTheme.colorScheme.onPrimary,
					onClick = {
						absenceCheckUiState.detailedPerson?.let {
							absenceCheckViewModel.createAbsence(it.id)
							absenceCheckViewModel.hideDetailed()
						} ?: run {
							absenceCheckViewModel.submitAbsencesChecked()
						}
					}
				) {
					if (absenceCheckUiState.loading)
						SmallCircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
					else if (absenceCheckUiState.detailedPerson != null)
						Icon(
							painter = painterResource(id = R.drawable.feature_timetable_check),
							contentDescription = stringResource(R.string.feature_timetable_dialog_absences_save_detailed)
						)
					else
						Icon(
							painter = painterResource(id = R.drawable.feature_timetable_save),
							contentDescription = stringResource(R.string.feature_timetable_dialog_absences_save)
						)
				}
			}
		}
	) { innerPadding ->
		Box(
			modifier = padding(innerPadding)
		) {
			Column(
				horizontalAlignment = Alignment.CenterHorizontally,
				modifier = Modifier
					.fillMaxSize()
			) {
				HorizontalPager(
					state = pagerState,
					modifier = Modifier
						.weight(1f)
				) { page ->
					periodItems[page].also { periodItem ->
						TimetableItemDetailsDialogPage(
							periodItem = periodItem,
							periodData = uiState.periodDataMap[periodItem.id],
							error = error,
							viewModel = viewModel,
							onElementClick = { dismiss(it) },
							onAbsenceCheck = { periodData ->
								absenceCheckViewModel.show(periodItem, periodData, uiState.studentData)
							}
						)
					}
				}

				if (periodItems.size > 1)
					HorizontalPagerIndicator(
						pagerState = pagerState,
						activeColor = MaterialTheme.colorScheme.primary,
						inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
						modifier = Modifier
							.align(Alignment.CenterHorizontally)
							.padding(16.dp)
							.bottomInsets()
					)
			}

			AbsenceCheck(
				modifier = Modifier
					.fillMaxSize()
					.background(MaterialTheme.colorScheme.surface),
				viewModel = absenceCheckViewModel
			)
		}
	}
}

@Composable
fun LessonTopicDialog(
	text: String,
	uiState: LessonTopicUiState,
	onTextChanged: (String) -> Unit,
	onConfirm: (String) -> Unit,
	onDismiss: () -> Unit
) {
	DynamicHeightAlertDialog(
		title = { Text(stringResource(id = R.string.feature_timetable_lessontopic_edit)) },
		text = {
			Column(
				modifier = Modifier.fillMaxWidth()
			) {
				MegaTextField(
					value = text,
					onValueChange = onTextChanged,
					isError = uiState.error != null,
					enabled = !uiState.loading,
					label = { Text(stringResource(id = R.string.feature_timetable_lessontopic)) },
					modifier = Modifier.fillMaxWidth()
				)

				AnimatedVisibility(visible = uiState.error != null) {
					Text(
						modifier = Modifier.padding(
							horizontal = 16.dp,
							vertical = 4.dp
						),
						color = MaterialTheme.colorScheme.error,
						style = MaterialTheme.typography.bodyMedium,
						text = uiState.error?.stringResource() ?: ""
					)
				}
			}
		},
		onDismissRequest = onDismiss,
		confirmButton = {
			MegaTextButton(
				enabled = !uiState.loading,
				onClick = {
					onConfirm(text)
				}) {
				Text(stringResource(id = R.string.feature_timetable_ok))
			}
		},
		dismissButton = {
			MegaTextButton(
				enabled = !uiState.loading,
				onClick = onDismiss
			) {
				Text(stringResource(id = R.string.feature_timetable_cancel))
			}
		}
	)
}

@Composable
private fun ListItemWithPeriodData(
	periodData: PeriodData?,
	error: Throwable?,
	headlineContent: @Composable () -> Unit,
	supportingContent: @Composable (PeriodData) -> Unit,
	leadingContent: @Composable (PeriodData?) -> Unit,
	onClick: () -> Unit
) {
	ListItem(
		headlineContent = headlineContent,
		supportingContent = {
			periodData?.let {
				supportingContent(it)
			} ?: error?.let {
				Text(stringResource(R.string.feature_timetable_error))
			} ?: Text(stringResource(R.string.loading))
		},
		leadingContent = { leadingContent(periodData) },
		modifier = Modifier
			.clickable {
				onClick()
			}
	)
}
*/
