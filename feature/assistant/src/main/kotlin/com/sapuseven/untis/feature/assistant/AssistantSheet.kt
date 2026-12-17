package com.sapuseven.untis.feature.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.ai.AiLicense
import com.sapuseven.untis.core.ai.AiModel
import com.sapuseven.untis.core.ai.ModelState
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.ui.ai.AiSparkleIcon
import com.sapuseven.untis.core.ui.dialogs.DatePickerDialog
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.core.ui.utils.LocalizedDate
import com.sapuseven.untis.core.domain.assistant.SubjectRef
import com.sapuseven.untis.feature.infocenter.pages.examLabel
import com.sapuseven.untis.feature.infocenter.pages.gradeColor
import com.sapuseven.untis.feature.infocenter.pages.gradeLabel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate

/**
 * Der KI-Chat als Blatt von unten (öffnet sich über den Funkel-Knopf in der Leiste).
 * Eintragen geht nur über Karten mit „Speichern / Bearbeiten / Abbrechen“.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSheet(onDismiss: () -> Unit, viewModel: AssistantViewModel = hiltViewModel()) {
	val items by viewModel.items.collectAsStateWithLifecycle()
	val busy by viewModel.busy.collectAsStateWithLifecycle()
	val model by viewModel.model.collectAsStateWithLifecycle()
	val subjects by viewModel.subjects.collectAsStateWithLifecycle()
	var input by remember { mutableStateOf("") }
	val homeworkPrefix = stringResource(R.string.feature_assistant_homework_prefix) + " "
	val listState = rememberLazyListState()

	LaunchedEffect(items.size, busy) {
		val count = items.size + (if (busy) 1 else 0)
		if (count > 0) listState.animateScrollToItem(count - 1)
	}

	ModalBottomSheet(
		onDismissRequest = onDismiss,
		sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
	) {
		Column(
			Modifier
				.fillMaxWidth()
				.fillMaxHeight(0.92f)
				.imePadding()
		) {
			Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
				AiSparkleIcon(Modifier.size(26.dp))
				Spacer(Modifier.width(10.dp))
				Text(
					stringResource(R.string.feature_assistant_title),
					style = MaterialTheme.typography.titleLarge,
					modifier = Modifier.weight(1f)
				)
				if (items.isNotEmpty()) IconButton(onClick = viewModel::clear) {
					Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.feature_assistant_clear))
				}
				IconButton(onClick = onDismiss) {
					Icon(Icons.Default.Close, contentDescription = stringResource(R.string.feature_assistant_close))
				}
			}

			LazyColumn(
				state = listState,
				modifier = Modifier.weight(1f).fillMaxWidth(),
				contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp)
			) {
				model?.let { (m, state) ->
					if (state !is ModelState.Ready) item("model") {
						ModelBanner(m, state, onDownload = { viewModel.download(m) })
					}
				}
				if (items.isEmpty()) item("intro") {
					Intro(onExample = { input = it })
				}
				items(items, key = { it.id }) { item ->
					when (item) {
						is ChatItem.User -> UserBubble(item.text)
						is ChatItem.Info -> InfoBubble(item.kind)
						is ChatItem.ProposalCard -> ProposalCardView(
							card = item,
							subjects = subjects,
							onSave = { viewModel.save(item.id, homeworkPrefix) },
							onCancel = { viewModel.cancel(item.id) },
							onEdit = { viewModel.update(item.id, it) },
						)
						is ChatItem.Result -> ResultCardView(item)
					}
				}
				if (busy) item("busy") {
					LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
				}
			}

			InputRow(
				text = input,
				onTextChange = { input = it },
				enabled = !busy,
				onSend = {
					viewModel.send(input)
					input = ""
				},
			)
		}
	}
}

@Composable
private fun Intro(onExample: (String) -> Unit) {
	Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Text(stringResource(R.string.feature_assistant_subtitle), style = MaterialTheme.typography.bodyMedium)
		val examples = listOf(
			stringResource(R.string.feature_assistant_example_1),
			stringResource(R.string.feature_assistant_example_2),
			stringResource(R.string.feature_assistant_example_3),
			stringResource(R.string.feature_assistant_example_4),
		)
		FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			examples.forEach { AssistChip(onClick = { onExample(it) }, label = { Text(it) }) }
		}
	}
}

@Composable
private fun ModelBanner(model: AiModel, state: ModelState, onDownload: () -> Unit) {
	val uriHandler = LocalUriHandler.current
	Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
		Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Text(
				stringResource(R.string.feature_assistant_model_needed, formatMb(model.sizeBytes)),
				style = MaterialTheme.typography.bodyMedium
			)
			if (model.license == AiLicense.GEMMA) {
				Text(stringResource(R.string.feature_assistant_gemma_notice), style = MaterialTheme.typography.bodySmall)
				TextButton(onClick = { uriHandler.openUri(AiLicense.GEMMA.url) }) {
					Text(stringResource(R.string.feature_assistant_gemma_terms))
				}
			}
			when (state) {
				is ModelState.Downloading -> {
					LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
					Text(stringResource(R.string.feature_assistant_model_downloading, "${(state.progress * 100).toInt()} %"))
				}
				ModelState.Verifying -> {
					LinearProgressIndicator(Modifier.fillMaxWidth())
					Text(stringResource(R.string.feature_assistant_model_verifying))
				}
				else -> {
					if (state is ModelState.Failed) Text(
						stringResource(R.string.feature_assistant_model_failed),
						color = MaterialTheme.colorScheme.error
					)
					Button(onClick = onDownload) { Text(stringResource(R.string.feature_assistant_model_download)) }
				}
			}
		}
	}
}

private fun formatMb(bytes: Long) = "${(bytes / 1_000_000L)} MB"

@Composable
private fun UserBubble(text: String) {
	Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
		Card(
			shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
			colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
			modifier = Modifier.widthIn(max = 320.dp)
		) {
			Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
		}
	}
}

@Composable
private fun InfoBubble(kind: InfoKind) {
	val text = stringResource(
		when (kind) {
			InfoKind.OUT_OF_SCOPE -> R.string.feature_assistant_info_out_of_scope
			InfoKind.NOT_UNDERSTOOD -> R.string.feature_assistant_info_not_understood
			InfoKind.ERROR -> R.string.feature_assistant_info_error
			InfoKind.MODEL_MISSING -> R.string.feature_assistant_info_model_missing
			InfoKind.NO_USER -> R.string.feature_assistant_info_no_user
		}
	)
	Row(verticalAlignment = Alignment.Top) {
		AiSparkleIcon(Modifier.size(20.dp).padding(top = 2.dp))
		Spacer(Modifier.width(8.dp))
		Text(text, style = MaterialTheme.typography.bodyMedium)
	}
}

private fun formatDate(date: LocalDate): String =
	date.toJavaLocalDate().format(LocalizedDate.formatter("EEEEdMMMM"))

private fun formatShortDate(date: LocalDate): String =
	date.toJavaLocalDate().format(LocalizedDate.formatter("EEEdMM"))

private fun IntRange.label() = if (first == last) "$first" else "$first–$last"

@Composable
private fun FieldLine(label: String, value: String?) {
	Row {
		Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(80.dp))
		Text(value ?: "–", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
	}
}

@Composable
private fun ProposalCardView(
	card: ChatItem.ProposalCard,
	subjects: List<SubjectRef>,
	onSave: () -> Unit,
	onCancel: () -> Unit,
	onEdit: (Proposal) -> Unit,
) {
	val p = card.proposal
	var editing by remember { mutableStateOf(false) }
	Card(Modifier.fillMaxWidth()) {
		Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
			Text(
				stringResource(
					when (p) {
						is Proposal.Note -> if (p.homework) R.string.feature_assistant_card_homework else R.string.feature_assistant_card_note
						is Proposal.GradeEntry -> R.string.feature_assistant_card_grade
						is Proposal.Exam -> R.string.feature_assistant_card_exam
					}
				),
				style = MaterialTheme.typography.titleMedium
			)
			FieldLine(stringResource(R.string.feature_assistant_field_subject), p.subject?.name)
			when (p) {
				is Proposal.Note -> {
					FieldLine(stringResource(R.string.feature_assistant_field_day), (p.lesson?.start?.date ?: p.date)?.let(::formatDate))
					(p.lesson?.periods ?: p.periods)?.let {
						FieldLine(stringResource(R.string.feature_assistant_field_period), stringResource(R.string.feature_assistant_period_value, it.label()))
					}
					FieldLine(stringResource(R.string.feature_assistant_field_text), p.text.ifBlank { null })
				}
				is Proposal.GradeEntry -> {
					FieldLine(stringResource(R.string.feature_assistant_field_grade), p.value?.let(GradeCalculator::format))
					FieldLine(stringResource(R.string.feature_assistant_field_type), stringResource(p.type.gradeLabel()))
					FieldLine(stringResource(R.string.feature_assistant_field_day), formatDate(p.date))
				}
				is Proposal.Exam -> {
					FieldLine(stringResource(R.string.feature_assistant_field_type), stringResource(p.type.examLabel()))
					FieldLine(stringResource(R.string.feature_assistant_field_day), p.date?.let(::formatDate))
				}
			}
			p.problem?.let { problem ->
				Text(
					stringResource(
						when (problem) {
							Problem.NO_SUBJECT -> R.string.feature_assistant_problem_no_subject
							Problem.NO_DATE -> R.string.feature_assistant_problem_no_date
							Problem.NO_LESSON -> R.string.feature_assistant_problem_no_lesson
							Problem.NO_GRADE -> R.string.feature_assistant_problem_no_grade
							Problem.NO_TEXT -> R.string.feature_assistant_problem_no_text
						}
					),
					color = MaterialTheme.colorScheme.error,
					style = MaterialTheme.typography.bodySmall
				)
			}
			when (card.state) {
				ProposalState.OPEN -> Row(
					Modifier.fillMaxWidth().padding(top = 6.dp),
					horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
				) {
					TextButton(onClick = onCancel) { Text(stringResource(R.string.feature_assistant_cancel)) }
					OutlinedButton(onClick = { editing = true }) { Text(stringResource(R.string.feature_assistant_edit)) }
					Button(onClick = onSave, enabled = p.problem == null) { Text(stringResource(R.string.feature_assistant_save)) }
				}
				ProposalState.SAVED -> Text(
					"✓ " + stringResource(R.string.feature_assistant_saved),
					color = MaterialTheme.colorScheme.primary,
					fontWeight = FontWeight.Medium
				)
				ProposalState.CANCELLED -> Text(
					stringResource(R.string.feature_assistant_cancelled),
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
	}
	if (editing) EditDialog(p, subjects, onDismiss = { editing = false }, onConfirm = {
		editing = false
		onEdit(it)
	})
}

/** Bearbeiten einer Karte: Fach, Tag, Stunde, Text, Note und Art */
@Composable
private fun EditDialog(p: Proposal, subjects: List<SubjectRef>, onDismiss: () -> Unit, onConfirm: (Proposal) -> Unit) {
	var subject by remember { mutableStateOf(p.subject) }
	var date by remember {
		mutableStateOf(
			when (p) {
				is Proposal.Note -> p.lesson?.start?.date ?: p.date
				is Proposal.GradeEntry -> p.date
				is Proposal.Exam -> p.date
			}
		)
	}
	var periodText by remember { mutableStateOf((p as? Proposal.Note)?.let { (it.lesson?.periods ?: it.periods)?.first?.toString() }.orEmpty()) }
	var text by remember { mutableStateOf((p as? Proposal.Note)?.text.orEmpty()) }
	var value by remember { mutableStateOf((p as? Proposal.GradeEntry)?.value) }
	var type by remember {
		mutableStateOf(
			when (p) {
				is Proposal.GradeEntry -> p.type
				is Proposal.Exam -> p.type
				else -> GradeType.OTHER
			}
		)
	}
	var datePicker by remember { mutableStateOf(false) }

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_assistant_edit)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
				Picker(
					label = stringResource(R.string.feature_assistant_field_subject),
					value = subject?.name,
					options = subjects,
					optionLabel = { it.name },
					onSelect = { subject = it }
				)
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(stringResource(R.string.feature_assistant_field_day), Modifier.width(80.dp))
					OutlinedButton(onClick = { datePicker = true }) { Text(date?.let(::formatShortDate) ?: "–") }
				}
				if (p is Proposal.Note && !p.homework) OutlinedTextField(
					value = periodText,
					onValueChange = { periodText = it.filter(Char::isDigit).take(2) },
					label = { Text(stringResource(R.string.feature_assistant_field_period)) },
					singleLine = true
				)
				if (p is Proposal.Note) OutlinedTextField(
					value = text,
					onValueChange = { text = it },
					label = { Text(stringResource(R.string.feature_assistant_field_text)) }
				)
				if (p is Proposal.GradeEntry) Picker(
					label = stringResource(R.string.feature_assistant_field_grade),
					value = value?.let(GradeCalculator::format),
					options = GradeCalculator.gradeSteps,
					optionLabel = { GradeCalculator.format(it) },
					onSelect = { value = it }
				)
				if (p is Proposal.GradeEntry || p is Proposal.Exam) Picker(
					label = stringResource(R.string.feature_assistant_field_type),
					value = stringResource(if (p is Proposal.Exam) type.examLabel() else type.gradeLabel()),
					options = GradeType.entries,
					optionLabel = { if (p is Proposal.Exam) it.examLabel() else it.gradeLabel() },
					labelIsRes = true,
					onSelect = { type = it }
				)
			}
		},
		confirmButton = {
			TextButton(onClick = {
				onConfirm(
					when (p) {
						is Proposal.Note -> p.copy(
							subject = subject, date = date, text = text.trim(),
							periods = periodText.toIntOrNull()?.let { it..it }
						)
						is Proposal.GradeEntry -> p.copy(subject = subject, value = value, type = type, date = date ?: p.date)
						is Proposal.Exam -> p.copy(subject = subject, type = type, date = date)
					}
				)
			}) { Text(stringResource(android.R.string.ok)) }
		},
		dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_assistant_cancel)) } }
	)

	if (datePicker) DatePickerDialog(
		initialSelection = (date ?: java.time.LocalDate.now().toKotlinLocalDate()).toJavaLocalDate(),
		onDismiss = { datePicker = false },
		onDateSelected = {
			date = it.toKotlinLocalDate()
			datePicker = false
		}
	)
}

/** Auswahl aus einer Liste (Fach, Note, Art) */
@Composable
private fun <T> Picker(
	label: String,
	value: String?,
	options: List<T>,
	optionLabel: @Composable (T) -> Any,
	onSelect: (T) -> Unit,
	labelIsRes: Boolean = false,
) {
	var open by remember { mutableStateOf(false) }
	Row(verticalAlignment = Alignment.CenterVertically) {
		Text(label, Modifier.width(80.dp))
		Box {
			OutlinedButton(onClick = { open = true }, enabled = options.isNotEmpty()) { Text(value ?: "–") }
			DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
				options.forEach { option ->
					val l = optionLabel(option)
					DropdownMenuItem(
						text = { Text(if (labelIsRes && l is Int) stringResource(l) else l.toString()) },
						onClick = {
							onSelect(option)
							open = false
						}
					)
				}
			}
		}
	}
}

@Composable
private fun ResultCardView(result: ChatItem.Result) {
	val title = stringResource(
		when (result.kind) {
			ResultKind.HOMEWORK -> R.string.feature_assistant_result_homework
			ResultKind.EXAMS -> R.string.feature_assistant_result_exams
			ResultKind.TIMETABLE -> R.string.feature_assistant_result_timetable
			ResultKind.GRADES -> R.string.feature_assistant_result_grades
			ResultKind.NOTES -> R.string.feature_assistant_result_notes
		}
	)
	val range = result.range?.let { r ->
		if (r.start == r.endInclusive) formatDate(r.start) else "${formatShortDate(r.start)} – ${formatShortDate(r.endInclusive)}"
	}
	Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
		Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
			Text(listOfNotNull(title, result.subject).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
			range?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
			if (result.rows.isEmpty()) Text(stringResource(R.string.feature_assistant_result_empty), style = MaterialTheme.typography.bodyMedium)
			result.rows.forEach { row ->
				Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
					Column(Modifier.weight(1f)) {
						Text(
							row.title,
							style = MaterialTheme.typography.bodyMedium,
							fontWeight = FontWeight.Medium,
							color = row.gradeValue?.takeIf { row.trailing == null }?.let { gradeColor(it) } ?: MaterialTheme.colorScheme.onSurface,
							textDecoration = if (row.cancelled || row.done) TextDecoration.LineThrough else null
						)
						val sub = listOfNotNull(
							row.date?.takeIf { result.range?.let { r -> r.start == r.endInclusive } != true }?.let(::formatShortDate),
							row.gradeType?.let { stringResource(it.gradeLabel()) },
							row.text
						).joinToString(" · ")
						if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
					}
					row.trailing?.let {
						Text(
							it,
							style = MaterialTheme.typography.bodyMedium,
							fontWeight = FontWeight.Medium,
							color = row.gradeValue?.let { v -> gradeColor(v) } ?: MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
			}
		}
	}
}

@Composable
private fun InputRow(text: String, onTextChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
	val context = LocalContext.current
	var listening by remember { mutableStateOf(false) }
	val available = remember { SpeechRecognizer.isRecognitionAvailable(context) }
	val recognizer = remember { if (available) SpeechRecognizer.createSpeechRecognizer(context) else null }
	val latestText by androidx.compose.runtime.rememberUpdatedState(text)
	val latestChange by androidx.compose.runtime.rememberUpdatedState(onTextChange)

	DisposableEffect(recognizer) {
		var base = ""
		recognizer?.setRecognitionListener(object : RecognitionListener {
			override fun onReadyForSpeech(params: Bundle?) {
				base = latestText.trim().let { if (it.isEmpty()) "" else "$it " }
			}
			override fun onBeginningOfSpeech() = Unit
			override fun onRmsChanged(rmsdB: Float) = Unit
			override fun onBufferReceived(buffer: ByteArray?) = Unit
			override fun onEndOfSpeech() = Unit
			override fun onError(error: Int) {
				listening = false
			}
			override fun onPartialResults(partialResults: Bundle?) {
				partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { latestChange(base + it) }
			}
			override fun onResults(results: Bundle?) {
				results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { latestChange(base + it) }
				listening = false
			}
			override fun onEvent(eventType: Int, params: Bundle?) = Unit
		})
		onDispose { recognizer?.destroy() }
	}

	fun startListening() {
		val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
			putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
			putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
			putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
			putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
		}
		runCatching { recognizer?.startListening(intent) }.onSuccess { listening = true }
	}

	val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
		if (granted) startListening()
	}

	Row(
		Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		OutlinedTextField(
			value = text,
			onValueChange = onTextChange,
			modifier = Modifier.weight(1f),
			placeholder = {
				Text(stringResource(if (listening) R.string.feature_assistant_listening else R.string.feature_assistant_input_hint))
			},
			shape = RoundedCornerShape(24.dp),
			maxLines = 4,
		)
		if (recognizer != null) IconButton(onClick = {
			if (listening) {
				recognizer.stopListening()
				listening = false
			} else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
				startListening()
			} else permission.launch(Manifest.permission.RECORD_AUDIO)
		}) {
			Icon(
				com.sapuseven.untis.core.ui.mega.MegaIcons.Mic,
				contentDescription = stringResource(R.string.feature_assistant_mic),
				tint = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
		FilledIconButton(
			onClick = onSend,
			enabled = enabled && text.isNotBlank(),
			colors = IconButtonDefaults.filledIconButtonColors()
		) {
			Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.feature_assistant_send))
		}
	}
}
