package com.sapuseven.untis.core.domain.repository

import com.sapuseven.untis.core.model.messages.DirectMessage
import com.sapuseven.untis.core.model.messages.MessageRecipientGroup
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow

interface DirectMessageRepository {
	fun getMessage(user: User, id: Long): Flow<DirectMessage>

	fun getMessages(user: User): Flow<List<DirectMessage>>

	fun getMessagesSent(user: User): Flow<List<DirectMessage>>

	fun getMessagesDrafts(user: User): Flow<List<DirectMessage>>

	/** Personen, an die man schreiben darf (z. B. Klassenlehrkraft, eigene Lehrkräfte) */
	suspend fun getRecipients(user: User): List<MessageRecipientGroup>

	/** Verschickt eine neue Nachricht. Wirft [MessageSendException], wenn der Server ablehnt. */
	suspend fun sendMessage(user: User, subject: String, content: String, recipientIds: List<Long>)

	/** Lädt einen Nachrichten-Anhang in die Datei [target] (MEGA Untis) */
	suspend fun downloadAttachment(user: User, attachment: com.sapuseven.untis.core.model.timetable.Attachment, target: java.io.File)
}

/**
 * MEGA Untis: Senden einer Nachricht abgelehnt.
 * [status] = HTTP-Status (falls bekannt), [serverMessage] = Begründung des Servers (falls vorhanden).
 * Den Text für die Anzeige baut die Oberfläche in der App-Sprache.
 */
class MessageSendException(val status: Int?, val serverMessage: String?, cause: Throwable? = null) :
	Exception(serverMessage ?: status?.let { "HTTP $it" } ?: "send failed", cause)
