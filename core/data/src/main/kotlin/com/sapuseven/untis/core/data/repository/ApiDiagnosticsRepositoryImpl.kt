package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.api.rest.Jwt
import com.sapuseven.untis.core.api.rest.RawRestResponse
import com.sapuseven.untis.core.api.rest.UntisRestEndpoints
import com.sapuseven.untis.core.api.rest.UntisRestRawClient
import com.sapuseven.untis.core.domain.auth.TokenProvider
import com.sapuseven.untis.core.domain.debug.ApiDiagnosticsRepository
import com.sapuseven.untis.core.domain.debug.DiagnosticStep
import com.sapuseven.untis.core.model.user.User
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject

class ApiDiagnosticsRepositoryImpl @Inject constructor(
	private val engineFactory: HttpClientEngineFactory<*>,
	private val tokenProvider: TokenProvider,
) : ApiDiagnosticsRepository {

	private val prettyJson = Json { prettyPrint = true }

	override suspend fun run(
		user: User,
		start: String,
		end: String,
		resourceIdOverride: Long?,
		format: String,
		onStep: (DiagnosticStep) -> Unit,
	) {
		onStep(
			DiagnosticStep(
				title = "Profil",
				body = buildString {
					appendLine("Schule: ${user.school.name} (${user.school.displayName})")
					appendLine("REST-Basis: ${user.school.api.rest}")
					appendLine("JSON-RPC: ${user.school.api.jsonRpc}")
					appendLine("Benutzer: ${user.credentials?.user ?: "(anonym)"}")
					appendLine("Element (alte API): ${user.element?.type} id=${user.element?.id}")
				}
			)
		)

		// 1) Token holen
		tokenProvider.invalidate(user)
		val token = try {
			tokenProvider.getValidToken(user)
		} catch (e: Exception) {
			onStep(DiagnosticStep("Token (getAuthToken)", body = e.stackTraceToString().take(4000), isError = true))
			return
		}
		onStep(
			DiagnosticStep(
				title = "Token-Inhalt (JWT-Payload, ohne Signatur)",
				body = Jwt.payload(token)?.let { prettyJson.encodeToString(JsonObject.serializer(), it) }
					?: "Token ist kein lesbares JWT (Länge ${token.length})",
			)
		)

		val engine = engineFactory.create()
		val httpClient = HttpClient(engine) {
			expectSuccess = false
			install(HttpTimeout) {
				requestTimeoutMillis = 30_000
			}
		}

		try {
			val client = UntisRestRawClient(httpClient, user.school.api.rest) { token }

			// 2) App-Daten (Mandant, Schuljahr)
			val appData = call("App-Daten", onStep) { client.getAppData() }
			val appDataJson = appData?.body?.let(::parseOrNull)
			val tenantId = appDataJson?.path("tenant", "id")
			val schoolYearId = appDataJson?.path("currentSchoolYear", "id")
			val headers = buildMap {
				tenantId?.let { put(UntisRestEndpoints.Headers.TENANT_ID, it) }
				schoolYearId?.let { put(UntisRestEndpoints.Headers.SCHOOL_YEAR_ID, it) }
			}
			onStep(DiagnosticStep("Erkannte Header", body = headers.ifEmpty { mapOf("-" to "keine") }.entries.joinToString("\n") { "${it.key}: ${it.value}" }))

			// 3) Filter (enthält vermutlich die eigene studentId)
			call("Stundenplan-Filter", onStep) { client.getTimetableFilter(headers = headers) }

			// 4) Stundenplan-Einträge
			val resourceId = resourceIdOverride ?: user.element?.id
			if (resourceId == null) {
				onStep(DiagnosticStep("Stundenplan", body = "Keine studentId bekannt – bitte oben manuell eintragen.", isError = true))
				return
			}
			val formatParam = format.trim().ifEmpty { null }
			val entries = call("Stundenplan-Einträge (studentId=$resourceId, format=${formatParam ?: "-"})", onStep) {
				client.getTimetableEntries(start, end, resourceId, format = formatParam, headers = headers)
			}
			if (entries != null && !entries.isSuccess && formatParam != null) {
				call("Stundenplan-Einträge erneut ohne format-Parameter", onStep) {
					client.getTimetableEntries(start, end, resourceId, format = null, headers = headers)
				}
			}
		} finally {
			httpClient.close()
			engine.close()
		}
	}

	private suspend fun call(
		title: String,
		onStep: (DiagnosticStep) -> Unit,
		block: suspend () -> RawRestResponse,
	): RawRestResponse? = try {
		block().also { response ->
			onStep(
				DiagnosticStep(
					title = title,
					url = response.url,
					status = response.status,
					body = pretty(response.body),
					isError = !response.isSuccess,
				)
			)
		}
	} catch (e: Exception) {
		onStep(DiagnosticStep(title, body = e.stackTraceToString().take(4000), isError = true))
		null
	}

	private fun parseOrNull(text: String): JsonElement? = runCatching { Json.parseToJsonElement(text) }.getOrNull()

	private fun pretty(text: String): String =
		parseOrNull(text)?.let { prettyJson.encodeToString(JsonElement.serializer(), it) } ?: text

	/** Liest einen verschachtelten Wert als Text, z. B. path("tenant", "id"). */
	private fun JsonElement.path(vararg keys: String): String? {
		var current: JsonElement = this
		for (key in keys) {
			current = (current as? JsonObject)?.get(key) ?: return null
		}
		return (current as? JsonPrimitive)?.let { it.longOrNull?.toString() ?: it.content }
	}
}
