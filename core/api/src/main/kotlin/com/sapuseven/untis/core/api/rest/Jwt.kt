package com.sapuseven.untis.core.api.rest

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import io.ktor.util.decodeBase64Bytes

/**
 * Hilfsfunktionen für JWTs (Bearer-Tokens). Die Signatur wird NICHT geprüft –
 * wir lesen nur Informationen wie das Ablaufdatum aus dem eigenen Token.
 */
object Jwt {
	fun payload(token: String): JsonObject? = runCatching {
		val part = token.trim().split('.')[1]
		val standard = part.replace('-', '+').replace('_', '/')
		val decoded = standard.padEnd((standard.length + 3) / 4 * 4, '=').decodeBase64Bytes()
		Json.parseToJsonElement(decoded.decodeToString()).jsonObject
	}.getOrNull()

	/** Ablaufzeitpunkt (Sekunden seit 1970) oder `null`, wenn unbekannt. */
	fun expiresAtEpochSeconds(token: String): Long? =
		payload(token)?.get("exp")?.jsonPrimitive?.longOrNull
}
