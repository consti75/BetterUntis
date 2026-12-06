package com.sapuseven.untis.core.api.serializer

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.Assert
import org.junit.Test

class LocalDateTimeSerializerTest {
	@Test
	fun serialize() {
		Assert.assertEquals("\"2024-05-25T16:05:00Z\"", Json.encodeToString(LocalDateTimeSerializer, LocalDateTime(2024, 5, 25, 16, 5)))
	}

	@Test
	fun deserialize() {
		Assert.assertEquals(LocalDateTime(2024, 5, 25, 16, 5), Json.decodeFromString(LocalDateTimeSerializer, "\"2024-05-25T16:05Z\""))
	}

	@Test
	fun deserializeEmpty_returnsDefaultValue() {
		Assert.assertEquals(LocalDateTime(1970, 1, 1, 0, 0), Json.decodeFromString(LocalDateTimeSerializer, "\"\""))
	}

	@Test
	fun deserializeWithoutZone() {
		Assert.assertEquals(LocalDateTime(2025, 12, 19, 10, 47, 6), Json.decodeFromString(LocalDateTimeSerializer, "\"2025-12-19T10:47:06\""))
		Assert.assertEquals(LocalDateTime(2025, 12, 19, 10, 47, 6, 123_000_000), Json.decodeFromString(LocalDateTimeSerializer, "\"2025-12-19T10:47:06.123\""))
	}

	@Test
	fun deserializeWithOffset() {
		val expected = java.time.OffsetDateTime.parse("2025-12-19T10:47:06+01:00")
			.atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime()
		Assert.assertEquals(expected.toString(), Json.decodeFromString(LocalDateTimeSerializer, "\"2025-12-19T10:47:06+01:00\"").toString())
	}
}
