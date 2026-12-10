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

	/** Verschickt eine neue Nachricht. Wirft eine Ausnahme mit verständlichem Text, wenn es nicht klappt. */
	suspend fun sendMessage(user: User, subject: String, content: String, recipientIds: List<Long>)

	/** Lädt einen Nachrichten-Anhang in die Datei [target] (MEGA Untis) */
	suspend fun downloadAttachment(user: User, attachment: com.sapuseven.untis.core.model.timetable.Attachment, target: java.io.File)
}
