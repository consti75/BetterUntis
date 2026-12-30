package com.sapuseven.untis.feature.infocenter.pages.messages

import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.MegaTextField
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.sapuseven.untis.core.ui.mega.MegaGlassDefaults
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

	// MEGA Untis: wie die übrigen Seiten – deckender Grund, mit „Glas-Optik überall“ der Farbverlauf
	Box(
		Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background)
	) {
	MegaGlassPage {
		MegaScaffold(
			containerColor = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
			topBar = {
				TopAppBar(
					colors = megaTopBarColors(TopAppBarDefaults.topAppBarColors()),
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
							MegaBarIconButton(onClick = { viewModel.writing = false }) {
								Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
							}
						} else {
							MegaBarIconButton(onClick = onClose) {
								Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.feature_infocenter_mega_compose_cancel))
							}
						}
					},
					actions = {
						if (viewModel.writing) {
							if (viewModel.sendState == ComposeMessageViewModel.SendState.Sending) {
								CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
							} else {
								MegaBarIconButton(onClick = viewModel::send, enabled = viewModel.canSend) {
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
						MegaButton(
							onClick = { viewModel.writing = true },
							enabled = viewModel.selected.isNotEmpty(),
							shape = RoundedCornerShape(50),
							colors = ButtonDefaults.buttonColors(
								disabledContainerColor = MegaGlassDefaults.containerColor().compositeOver(MaterialTheme.colorScheme.background),
								disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
							),
							modifier = Modifier.fillMaxWidth().height(54.dp)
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
			MegaTextButton(onClick = viewModel::loadRecipients) { Text(stringResource(R.string.feature_infocenter_mega_compose_retry)) }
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
	// MEGA Untis: Karte wie die Kacheln der Stundenplan-Auswahl; Auswahl = hervorgehobene Karte + runder Haken
	val shape = RoundedCornerShape(20.dp)
	val scheme = MaterialTheme.colorScheme
	val badge by animateColorAsState(if (selected) scheme.primary else megaSoftFill(0.18f), label = "recipientBadge")
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 4.dp)
			.glassCard(shape, selected = selected, panel = true)
			.clip(shape)
			.clickable(onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 10.dp)
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(42.dp)
				.background(badge, CircleShape)
		) {
			Text(
				person.name.firstOrNull()?.uppercase() ?: "?",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				color = if (selected) scheme.onPrimary else scheme.primary
			)
		}
		Spacer(Modifier.width(12.dp))
		Column(Modifier.weight(1f)) {
			Text(
				person.name,
				style = MaterialTheme.typography.bodyLarge,
				fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
			)
			if (person.tags.isNotEmpty()) {
				FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
					person.tags.forEach { tag ->
						Surface(shape = RoundedCornerShape(50), color = megaSoftFill(0.14f), contentColor = scheme.onSurface) {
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
		// runder Haken statt eckigem Kästchen
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.padding(start = 8.dp)
				.size(26.dp)
				.background(if (selected) scheme.primary else Color.Transparent, CircleShape)
				.border(2.dp, if (selected) scheme.primary else scheme.outline, CircleShape)
		) {
			androidx.compose.animation.AnimatedVisibility(visible = selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
				Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
			}
		}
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
				val pill = RoundedCornerShape(50)
				Text(
					person.name,
					style = MaterialTheme.typography.labelLarge,
					modifier = Modifier
						.padding(vertical = 4.dp)
						.glassCard(pill, selected = true, panel = true)
						.clip(pill)
						.clickable(enabled = canChangeRecipients) { viewModel.writing = false }
						.padding(horizontal = 14.dp, vertical = 8.dp)
				)
			}
			if (canChangeRecipients) {
				MegaTextButton(onClick = { viewModel.writing = false }) {
					Text(stringResource(R.string.feature_infocenter_mega_compose_change))
				}
			}
		}

		MegaTextField(
			value = viewModel.subject,
			onValueChange = { viewModel.subject = it; viewModel.clearError() },
			label = { Text(stringResource(R.string.feature_infocenter_mega_compose_subject)) },
			singleLine = true,
			shape = RoundedCornerShape(18.dp),
			colors = fieldColors(),
			keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
			modifier = Modifier.fillMaxWidth()
		)
		MegaTextField(
			value = viewModel.content,
			onValueChange = { viewModel.content = it; viewModel.clearError() },
			label = { Text(stringResource(R.string.feature_infocenter_mega_compose_content)) },
			minLines = 8,
			shape = RoundedCornerShape(18.dp),
			colors = fieldColors(),
			keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
			modifier = Modifier.fillMaxWidth()
		)

		(viewModel.sendState as? ComposeMessageViewModel.SendState.Error)?.let { error ->
			Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(18.dp)) {
				Text(
					error.message,
					color = MaterialTheme.colorScheme.onErrorContainer,
					modifier = Modifier.padding(12.dp)
				)
			}
		}

		MegaButton(
			onClick = viewModel::send,
			enabled = viewModel.canSend,
			shape = RoundedCornerShape(50),
			colors = ButtonDefaults.buttonColors(
				disabledContainerColor = MegaGlassDefaults.containerColor().compositeOver(MaterialTheme.colorScheme.background),
				disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
			),
			modifier = Modifier.fillMaxWidth().height(54.dp)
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

/** Eingabefelder: getönte (Glas-)Fläche mit feinem Rand, passend zu den Karten */
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
	focusedContainerColor = MegaGlassDefaults.containerColor(),
	unfocusedContainerColor = MegaGlassDefaults.containerColor(),
	unfocusedBorderColor = MegaGlassDefaults.borderColor(),
)
