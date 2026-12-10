package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.rest.model.Message
import com.sapuseven.untis.core.api.rest.model.Recipient
import com.sapuseven.untis.core.api.rest.model.Sender
import com.sapuseven.untis.core.model.messages.DirectMessage as DomainDirectMessage
import com.sapuseven.untis.core.model.messages.MessageParticipant as DomainMessageParticipant

internal fun Message.toDomain() = DomainDirectMessage(
	id = id,
	timestamp = sentDateTime?.takeIf { it.year > 1970 }, // 1970 = unlesbares Datum
	subject = subject,
	body = content ?: contentPreview,
	attachments = attachmentsToDomain(),
	unread = isMessageRead == false,
	sender = sender?.toDomain(),
	recipients = recipients?.map { it.toDomain() } ?: emptyList(),
)

/**
 * MEGA Untis: Anhänge einer Nachricht (alle drei Listen der API zusammen).
 * Der Inhalt wird erst beim Öffnen über die Speicher-Adresse geladen.
 */
internal fun Message.attachmentsToDomain(): List<com.sapuseven.untis.core.model.timetable.Attachment> =
	(attachments.orEmpty() + listOfNotNull(blobAttachment) + storageAttachments.orEmpty())
		.filter { it.downloadable != false }
		.distinctBy { it.id ?: it.downloadUrl ?: it.fileName ?: it.name }
		.mapIndexed { index, a ->
			val oneDrive = a.attachmentType == com.sapuseven.untis.core.api.rest.model.MessageAttachmentType.ONE_DRIVE
			com.sapuseven.untis.core.model.timetable.Attachment(
				id = (a.id ?: "$index").hashCode().toLong(),
				name = (a.fileName ?: a.name)?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() }
					?: "Anhang ${index + 1}",
				url = a.downloadUrl.orEmpty(),
				storageId = a.id?.takeIf { it.isNotBlank() && !oneDrive },
			)
		}

internal fun Sender.toDomain() = DomainMessageParticipant.User(
	id = userId ?: -1,
	name = displayName,
	avatarUrl = imageUrl,
)

internal fun Recipient.toDomain() = when (type) {
	Recipient.Type.GROUP -> DomainMessageParticipant.Group(
		id = groupId ?: -1,
		name = displayName,
		avatarUrl = imageUrl,
	)
	else -> DomainMessageParticipant.User(
		id = userId ?: -1,
		name = displayName,
		avatarUrl = imageUrl,
	)
}
