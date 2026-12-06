package com.sapuseven.untis.feature.infocenter.pages.messages

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.repository.DirectMessageRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.messages.MessageRecipient
import com.sapuseven.untis.core.model.messages.MessageRecipientGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Neue Nachricht an Lehrkräfte schreiben (MEGA Untis) */
@HiltViewModel
class ComposeMessageViewModel @Inject constructor(
	private val userRepository: UserRepository,
	private val repository: DirectMessageRepository,
) : ViewModel() {
	sealed interface RecipientsState {
		data object Loading : RecipientsState
		data class Error(val message: String) : RecipientsState
		data class Success(val groups: List<MessageRecipientGroup>) : RecipientsState
	}

	sealed interface SendState {
		data object Idle : SendState
		data object Sending : SendState
		data object Sent : SendState
		data class Error(val message: String) : SendState
	}

	var recipients by mutableStateOf<RecipientsState>(RecipientsState.Loading)
		private set
	var selected by mutableStateOf<List<MessageRecipient>>(emptyList())
		private set
	var subject by mutableStateOf("")
	var content by mutableStateOf("")
	var sendState by mutableStateOf<SendState>(SendState.Idle)
		private set

	/** true = Schreib-Ansicht, false = Empfänger auswählen */
	var writing by mutableStateOf(false)

	private var started = false

	/** Einmal pro geöffnetem Fenster aufrufen; bei einer Antwort ist der Empfänger schon gewählt */
	fun start(reply: ReplyTarget?) {
		if (started) return
		started = true
		if (reply != null) {
			selected = listOf(MessageRecipient(reply.recipientId, reply.name))
			subject = reply.subject
			writing = true
		}
		loadRecipients()
	}

	fun loadRecipients() {
		recipients = RecipientsState.Loading
		viewModelScope.launch {
			recipients = try {
				val user = userRepository.observeActiveUser().filterNotNull().first()
				RecipientsState.Success(repository.getRecipients(user))
			} catch (e: Exception) {
				RecipientsState.Error(friendly(e))
			}
		}
	}

	fun toggle(person: MessageRecipient) {
		selected = if (selected.any { it.id == person.id }) selected.filter { it.id != person.id } else selected + person
	}

	fun isSelected(person: MessageRecipient) = selected.any { it.id == person.id }

	val canSend: Boolean
		get() = selected.isNotEmpty() && subject.isNotBlank() && content.isNotBlank() && sendState != SendState.Sending

	fun send() {
		if (!canSend) return
		sendState = SendState.Sending
		viewModelScope.launch {
			sendState = try {
				val user = userRepository.observeActiveUser().filterNotNull().first()
				repository.sendMessage(user, subject, content, selected.map { it.id })
				SendState.Sent
			} catch (e: Exception) {
				SendState.Error(e.message ?: "Nachricht konnte nicht gesendet werden.")
			}
		}
	}

	fun clearError() {
		if (sendState is SendState.Error) sendState = SendState.Idle
	}

	private fun friendly(e: Exception): String {
		val text = e.message.orEmpty()
		return when {
			"HTTP 401" in text || "HTTP 403" in text -> "Deine Schule erlaubt dir nicht, Nachrichten zu schreiben."
			"HTTP 404" in text -> "Dein WebUntis-Server bietet das Schreiben von Nachrichten nicht an."
			else -> "Empfänger konnten nicht geladen werden. Bitte Internetverbindung prüfen."
		}
	}
}

/** Antwort auf eine empfangene Nachricht */
data class ReplyTarget(val recipientId: Long, val name: String, val subject: String)
