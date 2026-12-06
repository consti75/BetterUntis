package com.sapuseven.untis.core.api.serializer

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.toKotlinLocalDateTime
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object LocalDateTimeSerializer : KSerializer<LocalDateTime> {
	private val format = LocalDateTime.Format {
		dateTime(LocalDateTime.Formats.ISO)
		char('Z')
	}

	override val descriptor: SerialDescriptor =
		PrimitiveSerialDescriptor("kotlinx.datetime.LocalDateTime", PrimitiveKind.STRING)

	override fun serialize(encoder: Encoder, value: LocalDateTime) {
		val string = value.format(format)
		encoder.encodeString(string)
	}

	override fun deserialize(decoder: Decoder): LocalDateTime =
		parseOrNull(decoder.decodeString())
			?: Instant.fromEpochMilliseconds(0).toLocalDateTime(TimeZone.currentSystemDefault())

	/**
	 * Liest verschiedene Schreibweisen (MEGA Untis):
	 * - `2024-05-25T16:05Z` (Mobile-API: Ortszeit mit angehängtem "Z")
	 * - `2024-05-25T16:05:00` (REST-API, z. B. Nachrichten: ohne Zeitzone)
	 * - `2024-05-25T16:05:00+01:00` / `…[Europe/Berlin]` (mit Zeitzone → in Ortszeit umgerechnet)
	 * - `1716645900000` (Millisekunden seit 1970)
	 */
	fun parseOrNull(raw: String): LocalDateTime? {
		val string = raw.trim()
		if (string.isEmpty()) return null
		runCatching { return LocalDateTime.parse(string, format) }
		runCatching { return LocalDateTime.parse(string) }
		runCatching {
			val parsed = java.time.format.DateTimeFormatter.ISO_DATE_TIME.parse(string)
			val local = java.time.LocalDateTime.from(parsed)
			val zone = runCatching { java.time.ZoneId.from(parsed) }.getOrNull()
			val result = if (zone != null) local.atZone(zone).withZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime() else local
			return result.toKotlinLocalDateTime()
		}
		string.toLongOrNull()?.let { millis ->
			return Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
		}
		return null
	}
}
