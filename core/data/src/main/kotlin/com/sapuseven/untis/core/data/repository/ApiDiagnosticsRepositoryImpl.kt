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
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import com.sapuseven.untis.core.api.rest.UntisWebSessionAuth
import kotlinx.serialization.json.JsonArray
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
					appendLine("Basis: ${user.school.api.base}")
					appendLine("REST-Basis: ${user.school.api.rest}")
					appendLine("JSON-RPC: ${user.school.api.jsonRpc}")
					appendLine("Benutzer: ${user.credentials?.user ?: "(anonym)"}")
					appendLine("Element (alte API): ${user.element?.type} id=${user.element?.id}")
				}
			)
		)

		// Token A über getAuthToken holen
		tokenProvider.invalidate(user)
		val token = try {
			tokenProvider.getValidToken(user)
		} catch (e: Exception) {
			onStep(DiagnosticStep("A: Token (getAuthToken)", body = e.stackTraceToString().take(4000), isError = true))
			return
		}
		onStep(
			DiagnosticStep(
				title = "A: Token-Inhalt (JWT-Payload, ohne Signatur)",
				body = Jwt.payload(token)?.let { prettyJson.encodeToString(JsonObject.serializer(), it) }
					?: "Token ist kein lesbares JWT (Länge ${token.length})",
			)
		)

		val engine = engineFactory.create()
		val cookies = AcceptAllCookiesStorage()
		val httpClient = HttpClient(engine) {
			expectSuccess = false
			install(HttpTimeout) {
				requestTimeoutMillis = 30_000
			}
			install(HttpCookies) {
				storage = cookies
			}
		}

		try {
			// ===== Weg A: Token aus getAuthToken (Mobile-API) =====
			val clientA = UntisRestRawClient(httpClient, user.school.api.rest) { token }

			// App-Daten (Mandant, Schuljahr); lange Listen werden für die Anzeige gekürzt
			val appData = call("A: App-Daten (gekürzt)", onStep, shorten = SHORTEN_APP_DATA_KEYS) { clientA.getAppData() }
			val appDataJson = appData?.body?.let(::parseOrNull)
			val tenantId = appDataJson?.path("tenant", "id")
			val schoolYearId = appDataJson?.path("currentSchoolYear", "id")
			val headers = buildMap {
				tenantId?.let { put(UntisRestEndpoints.Headers.TENANT_ID, it) }
				schoolYearId?.let { put(UntisRestEndpoints.Headers.SCHOOL_YEAR_ID, it) }
			}
			onStep(DiagnosticStep("Erkannte Header", body = headers.ifEmpty { mapOf("-" to "keine") }.entries.joinToString("\n") { "${it.key}: ${it.value}" }))

			val resourceId = resourceIdOverride ?: user.element?.id
			val formatParam = format.trim().ifEmpty { null }

			timetableCalls("A", clientA, headers, start, end, resourceId, formatParam, onStep)

			// ===== Weg B: Web-Sitzung + /api/token/new =====
			val session = try {
				UntisWebSessionAuth(httpClient, cookies).obtainToken(
					jsonRpcUrl = user.school.api.jsonRpc,
					baseUrl = user.school.api.base,
					school = user.school.name,
					user = user.credentials?.user,
					key = user.credentials?.key,
				)
			} catch (e: Exception) {
				onStep(DiagnosticStep("B: Web-Sitzung", body = e.stackTraceToString().take(4000), isError = true))
				null
			}
			session?.steps?.forEachIndexed { i, r ->
				onStep(
					DiagnosticStep(
						title = if (i == 0) "B: Sitzung öffnen (getUserData2017)" else "B: Token holen (/api/token/new)",
						url = r.url, status = r.status, body = r.body, isError = !r.isSuccess
					)
				)
			}
			val tokenB = session?.token
			if (tokenB != null) {
				onStep(
					DiagnosticStep(
						title = "B: Token-Inhalt (JWT-Payload, ohne Signatur)",
						body = Jwt.payload(tokenB)?.let { prettyJson.encodeToString(JsonObject.serializer(), it) } ?: "nicht lesbar",
					)
				)
				val clientB = UntisRestRawClient(httpClient, user.school.api.rest) { tokenB }
				timetableCalls("B", clientB, headers, start, end, resourceId, formatParam, onStep)
			}
		} finally {
			httpClient.close()
			engine.close()
		}
	}

	private suspend fun timetableCalls(
		label: String,
		client: UntisRestRawClient,
		headers: Map<String, String>,
		start: String,
		end: String,
		resourceId: Long?,
		formatParam: String?,
		onStep: (DiagnosticStep) -> Unit,
	) {
		// Filter (enthält vermutlich die eigene studentId)
		call("$label: Stundenplan-Filter", onStep) { client.getTimetableFilter(headers = headers) }

		if (resourceId == null) {
			onStep(DiagnosticStep("$label: Stundenplan", body = "Keine studentId bekannt – bitte oben manuell eintragen.", isError = true))
			return
		}
		val entries = call("$label: Stundenplan-Einträge (studentId=$resourceId, format=${formatParam ?: "-"})", onStep) {
			client.getTimetableEntries(start, end, resourceId, format = formatParam, headers = headers)
		}
		if (entries != null && !entries.isSuccess && formatParam != null) {
			call("$label: Stundenplan-Einträge ohne format-Parameter", onStep) {
				client.getTimetableEntries(start, end, resourceId, format = null, headers = headers)
			}
		}
	}

	private suspend fun call(
		title: String,
		onStep: (DiagnosticStep) -> Unit,
		shorten: Set<String> = emptySet(),
		block: suspend () -> RawRestResponse,
	): RawRestResponse? = try {
		block().also { response ->
			onStep(
				DiagnosticStep(
					title = title,
					url = response.url,
					status = response.status,
					body = pretty(response.body, shorten),
					isError = !response.isSuccess,
				)
			)
		}
	} catch (e: Exception) {
		onStep(DiagnosticStep(title, body = e.stackTraceToString().take(4000), isError = true))
		null
	}

	private fun parseOrNull(text: String): JsonElement? = runCatching { Json.parseToJsonElement(text) }.getOrNull()

	/** Formatiert JSON lesbar; Felder aus [shorten] werden durch eine Zusammenfassung ersetzt. */
	private fun pretty(text: String, shorten: Set<String> = emptySet()): String {
		val json = parseOrNull(text) ?: return text
		val shortened = if (json is JsonObject && shorten.isNotEmpty()) {
			JsonObject(json.mapValues { (key, value) ->
				when {
					key !in shorten -> value
					// Bei Listen die ersten zwei Einträge zeigen, damit das Format erkennbar ist
					value is JsonArray && value.size > 2 ->
						JsonArray(value.take(2) + JsonPrimitive("… gekürzt (${value.size} Einträge insgesamt)"))
					value is JsonArray -> value
					else -> JsonPrimitive("… gekürzt")
				}
			})
		} else json
		return prettyJson.encodeToString(JsonElement.serializer(), shortened)
	}

	private companion object {
		val SHORTEN_APP_DATA_KEYS = setOf("holidays", "oneDriveData", "settings")
	}

	/** Liest einen verschachtelten Wert als Text, z. B. path("tenant", "id"). */
	private fun JsonElement.path(vararg keys: String): String? {
		var current: JsonElement = this
		for (key in keys) {
			current = (current as? JsonObject)?.get(key) ?: return null
		}
		return (current as? JsonPrimitive)?.let { it.longOrNull?.toString() ?: it.content }
	}
}
