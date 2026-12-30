package com.sapuseven.untis.feature.infocenter.pages.messages

import androidx.compose.foundation.layout.PaddingValues
import com.sapuseven.untis.core.ui.mega.LocalUnderHeader
import com.sapuseven.untis.core.ui.mega.underHeader
import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.model.messages.DirectMessage
import com.sapuseven.untis.core.model.messages.MessageOfDay
import com.sapuseven.untis.core.model.timetable.Attachment
import com.sapuseven.untis.core.ui.dialogs.AttachmentsDialog
import com.sapuseven.untis.feature.infocenter.InfoCenterViewModel
import com.sapuseven.untis.feature.infocenter.R
import com.sapuseven.untis.feature.infocenter.pages.CardLoading
import com.sapuseven.untis.feature.infocenter.pages.InfoCenterError
import kotlinx.datetime.LocalDateTime


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun InfoCenterMessages(
	viewModel: InfoCenterViewModel = hiltViewModel(),
	onReply: (ReplyTarget) -> Unit = {},
) {
	val baseState by viewModel.messagesState.collectAsStateWithLifecycle()
	val showSent by viewModel.showSent.collectAsStateWithLifecycle()
	val sentState by viewModel.sentMessagesState.collectAsStateWithLifecycle()
	// Details haben Vorrang, sonst Posteingang oder Gesendet (MEGA Untis)
	val uiState = if (baseState !is MessagesUiState.Details && showSent) sentState else baseState
	var attachmentsDialog by remember { mutableStateOf<List<Attachment>?>(null) }

	BackHandler(enabled = uiState is MessagesUiState.Details) {
		viewModel.onMessageDismiss()
	}

	SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
		AnimatedContent(
			targetState = uiState,
			label = "InfoCenter Messages Content",
			transitionSpec = {
				fadeIn() togetherWith fadeOut() using null
			}
		) { state ->
			when (state) {
				MessagesUiState.Loading -> {
					LazyColumn(
						horizontalAlignment = Alignment.CenterHorizontally,
						contentPadding = PaddingValues(top = LocalUnderHeader.current),
						modifier = Modifier.fillMaxSize().underHeader()
					) {
						item { MailboxChips(showSent) { viewModel.showSent.value = it } }
						items(3) { CardLoading() }
					}
				}

				is MessagesUiState.Success -> {
					LazyColumn(
						horizontalAlignment = Alignment.CenterHorizontally,
						contentPadding = PaddingValues(top = LocalUnderHeader.current),
						modifier = Modifier.fillMaxSize().underHeader()
					) {
						item { MailboxChips(showSent) { viewModel.showSent.value = it } }

						items(state.errors) {
							InfoCenterError(it)
						}

						if (state.messages.isEmpty()) {
							item {
								Text(
									text = stringResource(if (showSent) R.string.feature_infocenter_mega_sent_empty else R.string.feature_infocenter_messages_empty),
									textAlign = TextAlign.Center,
									modifier = Modifier.fillMaxWidth()
								)
							}
						} else {
							items(state.messages) { message ->
								Card(
									colors = megaCardColors(),
									border = megaCardBorder(),
									modifier = Modifier
										.padding(horizontal = 16.dp, vertical = 8.dp)
										.sharedBounds(
											sharedContentState = rememberSharedContentState(key = "${message.id}-bounds"),
											animatedVisibilityScope = this@AnimatedContent,
											clipInOverlayDuringTransition = OverlayClip(
												CardDefaults.shape
											),
											resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds
										)
										.clip(CardDefaults.shape),
									onClick = { viewModel.onMessageClicked(message) }
								) {
									MessagePreview(
										subject = message.subject
											?: stringResource(R.string.feature_infocenter_mega_no_subject),
										body = if (showSent && message is Message.Direct)
											sentToText(message.directMessage) + (message.content?.let { "\n$it" } ?: "")
										else message.content,
										time = message.dateTime,
										unread = message.unread,
										attachments = message.attachments,
									) { attachmentsDialog = message.attachments }
								}
							}
						}
						// Platz für den Knopf "Neue Mitteilung"
						item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 88.dp)) }
					}
				}

				is MessagesUiState.Details -> {
					MessageDetailsCard(
						messageState = state.detailsState,
						canReply = !showSent && replyTarget(state.detailsState.message) != null,
						canDelete = false, // TODO not yet implemented - selectedMessage?.allowMessageDeletion == true,
						onReply = {
							replyTarget(state.detailsState.message)?.let(onReply)
						},
						onDelete = { viewModel.onMessageDelete() },
					)
				}
			}
		}
	}

	attachmentsDialog?.let { attachments ->
		AttachmentsDialog(attachments = attachments, onDismiss = { attachmentsDialog = null })
	}
}

sealed interface Message {
	val id: String
	val subject: String?
	val content: String?
	val attachments: List<Attachment>?
	val dateTime: LocalDateTime?
	val unread: Boolean
		get() = false

	data class Day(val messageOfDay: MessageOfDay) : Message {
		override val id = "day-${messageOfDay.id}"
		override val subject = messageOfDay.subject
		override val content = messageOfDay.body
		override val attachments = messageOfDay.attachments
		override val dateTime = null
	}

	data class Direct(val directMessage: DirectMessage) : Message {
		override val id = "direct-${directMessage.id}"
		override val subject = directMessage.subject
		override val content = directMessage.body
		override val attachments = directMessage.attachments
		override val dateTime = directMessage.timestamp
		override val unread = directMessage.unread
		val sender = directMessage.sender
	}
}

sealed interface MessagesUiState {
	data object Loading : MessagesUiState

	data class Success(
		val errors: List<Throwable>,
		val messages: List<Message>,
	) : MessagesUiState

	data class Details(
		val detailsState: MessageDetailsState,
	) : MessagesUiState
}

sealed interface MessageDetailsState {
	val message: Message

	data class Loading(override val message: Message) : MessageDetailsState
	data class Success(
		override val message: Message,
		val fullContent: String?,
		/** MEGA Untis: Anhänge aus der vollständigen Nachricht (die Liste enthält sie nicht immer) */
		val attachments: List<com.sapuseven.untis.core.model.timetable.Attachment>? = null,
	) : MessageDetailsState

	data class Error(override val message: Message, val error: String) : MessageDetailsState
}

/** Umschalter Posteingang / Gesendet (MEGA Untis) */
@Composable
private fun MailboxChips(showSent: Boolean, onChange: (Boolean) -> Unit) {
	androidx.compose.foundation.layout.Row(
		horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 4.dp)
	) {
		androidx.compose.material3.FilterChip(
			selected = !showSent,
			onClick = { onChange(false) },
			label = { Text(stringResource(R.string.feature_infocenter_mega_inbox)) }
		)
		androidx.compose.material3.FilterChip(
			selected = showSent,
			onClick = { onChange(true) },
			label = { Text(stringResource(R.string.feature_infocenter_mega_sent)) }
		)
	}
}

@Composable
private fun sentToText(message: DirectMessage): String =
	stringResource(
		R.string.feature_infocenter_mega_sent_to,
		message.recipients.orEmpty().mapNotNull { it.name }.joinToString().ifBlank { "–" }
	)

/** Antworten geht, wenn der Absender eine Person mit bekannter ID ist */
private fun replyTarget(message: Message): ReplyTarget? {
	val direct = message as? Message.Direct ?: return null
	val sender = direct.sender as? com.sapuseven.untis.core.model.messages.MessageParticipant.User ?: return null
	if (sender.id <= 0) return null
	val subject = direct.subject.orEmpty().trim()
	val replySubject = if (subject.startsWith("AW:", true) || subject.startsWith("Re:", true)) subject else "AW: $subject"
	return ReplyTarget(sender.id, sender.name ?: "?", replySubject.trim())
}
