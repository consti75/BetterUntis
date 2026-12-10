package com.sapuseven.untis.core.model.timetable

import kotlinx.serialization.Serializable

@Serializable
data class Attachment(
	val id: Long,
	val name: String,
	val url: String,
	/** MEGA Untis: Kennung eines Nachrichten-Anhangs im WebUntis-Speicher (Download über die REST-API) */
	val storageId: String? = null,
)
