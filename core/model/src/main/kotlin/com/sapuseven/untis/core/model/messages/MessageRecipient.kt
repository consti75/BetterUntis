package com.sapuseven.untis.core.model.messages

import kotlinx.serialization.Serializable

/** Mögliche Empfänger einer neuen Nachricht, gruppiert wie in der Untis-App (MEGA Untis) */
@Serializable
data class MessageRecipientGroup(
	/** z. B. CLASS_TEACHERS, TEACHERS, OTHERS (Werte von WebUntis) */
	val type: String,
	val persons: List<MessageRecipient>,
)

@Serializable
data class MessageRecipient(
	/** Benutzer-ID bei WebUntis (wird beim Senden als Empfänger-ID verwendet) */
	val id: Long,
	val name: String,
	/** z. B. Fächer der Lehrkraft ("M", "SPA 3") */
	val tags: List<String> = emptyList(),
	val imageUrl: String? = null,
)
