package com.sapuseven.untis.feature.infocenter.pages.messages

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sapuseven.untis.core.model.messages.MessageRecipient
import com.sapuseven.untis.feature.infocenter.R

/** Neue Nachricht: 1. Empfänger wählen, 2. Betreff und Text schreiben (MEGA Untis) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeMessageScreen(
	reply: ReplyTarget?,
	onClose: () -> Unit,
	viewModel: ComposeMessageViewModel = hiltViewModel(),
) {
	val context = LocalContext.current
	LaunchedEffect(Unit) { viewModel.start(reply) }

	LaunchedEffect(viewModel.sendState) {
		if (viewModel.sendState == ComposeMessageViewModel.SendState.Sent) {
			Toast.makeText(context, R.string.feature_infocenter_mega_compose_sent, Toast.LENGTH_LONG).show()
			onClose()
		}
	}

	BackHandler {
		if (viewModel.writing && reply == null) viewModel.writing = false else onClose()
	}

	Surface(modifier = Modifier.fillMaxSize()) {
		Scaffold(
			topBar = {
				TopAppBar(
					title = {
						androidx.compose.animation.Crossfade(viewModel.writing, label = "ComposeTitle") { writing ->
							Text(
								stringResource(
									if (writing) R.string.feature_infocenter_mega_compose_title
									else R.string.feature_infocenter_mega_compose_pick_title
								)
							)
						}
					},
					navigationIcon = {
						if (viewModel.writing && reply == null) {
							IconButton(onClick = { viewModel.writing = false }) {
								Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
							}
						} else {
							IconButton(onClick = onClose) {
								Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.feature_infocenter_mega_compose_cancel))
							}
						}
					},
					actions = {
						if (viewModel.writing) {
							if (viewModel.sendState == ComposeMessageViewModel.SendState.Sending) {
								CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
							} else {
								IconButton(onClick = viewModel::send, enabled = viewModel.canSend) {
									Icon(
										Icons.AutoMirrored.Outlined.Send,
										contentDescription = stringResource(R.string.feature_infocenter_mega_compose_send)
									)
								}
							}
						}
					}
				)
			},
			bottomBar = {
				AnimatedVisibility(
					visible = !viewModel.writing,
					enter = slideInVertically { it } + fadeIn(),
					exit = slideOutVertically { it } + fadeOut()
				) {
					Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
						Button(
							onClick = { viewModel.writing = true },
							enabled = viewModel.selected.isNotEmpty(),
							modifier = Modifier.fillMaxWidth()
						) {
							Text(
								if (viewModel.selected.isEmpty()) stringResource(R.string.feature_infocenter_mega_compose_pick_hint)
								else stringResource(R.string.feature_infocenter_mega_compose_next, viewModel.selected.size)
							)
						}
					}
				}
			}
		) { padding ->
			// Flüssiger Übergang zwischen "Empfänger wählen" und "Schreiben" (wie beim Seitenwechsel)
			AnimatedContent(
				targetState = viewModel.writing,
				transitionSpec = {
					val forward = targetState
					(slideInHorizontally(tween(350)) { if (forward) it else -it / 3 } + fadeIn(tween(350))) togetherWith
						(slideOutHorizontally(tween(350)) { if (forward) -it / 3 else it } + fadeOut(tween(250)))
				},
				label = "ComposeStep",
				modifier = Modifier.padding(padding).fillMaxSize()
			) { writing ->
				if (writing) WritePage(viewModel, canChangeRecipients = reply == null)
				else PickPage(viewModel)
			}
		}
	}
}

@Composable
private fun PickPage(viewModel: ComposeMessageViewModel) {
	when (val state = viewModel.recipients) {
		ComposeMessageViewModel.RecipientsState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			CircularProgressIndicator()
		}

		is ComposeMessageViewModel.RecipientsState.Error -> Column(
			modifier = Modifier.fillMaxSize().padding(32.dp),
			verticalArrangement = Arrangement.Center,
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			Text(state.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
			TextButton(onClick = viewModel::loadRecipients) { Text(stringResource(R.string.feature_infocenter_mega_compose_retry)) }
		}

		is ComposeMessageViewModel.RecipientsState.Success -> {
			if (state.groups.isEmpty()) {
				Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
					Text(stringResource(R.string.feature_infocenter_mega_compose_no_recipients), textAlign = TextAlign.Center)
				}
			} else LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
				state.groups.forEach { group ->
					item(key = "group-${group.type}") {
						Text(
							groupLabel(group.type),
							style = MaterialTheme.typography.titleMedium,
							fontWeight = FontWeight.Bold,
							color = MaterialTheme.colorScheme.primary,
							modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
						)
					}
					items(group.persons, key = { "${group.type}-${it.id}" }) { person ->
						RecipientRow(person, viewModel.isSelected(person)) { viewModel.toggle(person) }
					}
				}
			}
		}
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipientRow(person: MessageRecipient, selected: Boolean, onClick: () -> Unit) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.clickable(onClick = onClick)
			.padding(horizontal = 16.dp, vertical = 8.dp)
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(44.dp)
				.background(
					if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
					CircleShape
				)
		) {
			Text(
				person.name.firstOrNull()?.uppercase() ?: "?",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
			)
		}
		Spacer(Modifier.width(14.dp))
		Column(Modifier.weight(1f)) {
			Text(person.name, style = MaterialTheme.typography.bodyLarge)
			if (person.tags.isNotEmpty()) {
				FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
					person.tags.forEach { tag ->
						Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
							Text(
								tag,
								style = MaterialTheme.typography.labelMedium,
								modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
							)
						}
					}
				}
			}
		}
		Checkbox(checked = selected, onCheckedChange = { onClick() })
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WritePage(viewModel: ComposeMessageViewModel, canChangeRecipients: Boolean) {
	Column(
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = Modifier
			.fillMaxSize()
			.imePadding()
			.verticalScroll(rememberScrollState())
			.padding(16.dp)
	) {
		Text(stringResource(R.string.feature_infocenter_mega_compose_to), style = MaterialTheme.typography.labelLarge)
		FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
			viewModel.selected.forEach { person ->
				InputChip(
					selected = true,
					onClick = { if (canChangeRecipients) viewModel.writing = false },
					label = { Text(person.name) },
				)
			}
			if (canChangeRecipients) {
				TextButton(onClick = { viewModel.writing = false }) {
					Text(stringResource(R.string.feature_infocenter_mega_compose_change))
				}
			}
		}

		OutlinedTextField(
			value = viewModel.subject,
			onValueChange = { viewModel.subject = it; viewModel.clearError() },
			label = { Text(stringResource(R.string.feature_infocenter_mega_compose_subject)) },
			singleLine = true,
			keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
			modifier = Modifier.fillMaxWidth()
		)
		OutlinedTextField(
			value = viewModel.content,
			onValueChange = { viewModel.content = it; viewModel.clearError() },
			label = { Text(stringResource(R.string.feature_infocenter_mega_compose_content)) },
			minLines = 8,
			keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
			modifier = Modifier.fillMaxWidth()
		)

		(viewModel.sendState as? ComposeMessageViewModel.SendState.Error)?.let { error ->
			Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
				Text(
					error.message,
					color = MaterialTheme.colorScheme.onErrorContainer,
					modifier = Modifier.padding(12.dp)
				)
			}
		}

		Button(
			onClick = viewModel::send,
			enabled = viewModel.canSend,
			modifier = Modifier.fillMaxWidth()
		) {
			if (viewModel.sendState == ComposeMessageViewModel.SendState.Sending) {
				CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
			} else {
				Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
				Spacer(Modifier.width(8.dp))
				Text(stringResource(R.string.feature_infocenter_mega_compose_send))
			}
		}
	}
}

@Composable
private fun groupLabel(type: String): String = stringResource(
	when (type) {
		"CLASS_TEACHERS", "CLASS_TEACHER" -> R.string.feature_infocenter_mega_group_class_teachers
		"TEACHERS", "TEACHER" -> R.string.feature_infocenter_mega_group_teachers
		"STAFF" -> R.string.feature_infocenter_mega_group_staff
		"CLASS", "CLASSES" -> R.string.feature_infocenter_mega_group_classes
		"STUDENT", "STUDENTS" -> R.string.feature_infocenter_mega_group_students
		else -> R.string.feature_infocenter_mega_group_others
	}
)
