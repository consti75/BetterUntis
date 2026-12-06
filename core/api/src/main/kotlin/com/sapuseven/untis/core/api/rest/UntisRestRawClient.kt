package com.sapuseven.untis.core.api.rest

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.Headers
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.takeFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Antwort eines REST-Aufrufs im Rohformat – für Diagnose und um unbekannte Felder nicht zu verlieren.
 */
data class RawRestResponse(
	val url: String,
	val status: Int,
	val body: String,
) {
	val isSuccess: Boolean get() = status in 200..299
}

/**
 * Sehr einfacher Client für die WebUntis-REST-API, der die Antworten unverändert als Text zurückgibt.
 *
 * Der übergebene [httpClient] darf KEIN `expectSuccess = true` gesetzt haben,
 * damit auch Fehlerantworten (401, 404, ...) als Text sichtbar werden.
 *
 * @param restBaseUrl z. B. `https://xyz.webuntis.com/WebUntis/api/rest`
 * @param tokenProvider liefert ein gültiges Bearer-Token (JWT)
 */
class UntisRestRawClient(
	private val httpClient: HttpClient,
	private val restBaseUrl: String,
	private val tokenProvider: suspend () -> String,
) {
	suspend fun get(
		path: List<String>,
		params: Map<String, String> = emptyMap(),
		headers: Map<String, String> = emptyMap(),
	): RawRestResponse = withContext(Dispatchers.IO) {
		val url = URLBuilder().apply {
			takeFrom(restBaseUrl)
			appendPathSegments(path)
			params.forEach { (k, v) -> parameters.append(k, v) }
		}.buildString()

		val token = tokenProvider()
		val response = httpClient.get(url) {
			header(HttpHeaders.Authorization, "Bearer $token")
			header(HttpHeaders.Accept, "application/json, text/plain, */*")
			headers.forEach { (k, v) -> header(k, v) }
		}
		RawRestResponse(url, response.status.value, response.bodyAsText())
	}

	/**
	 * Sendet ein Formular (multipart/form-data) mit JSON-Teilen – so wie die WebUntis-Webseite
	 * z. B. beim Verschicken einer Nachricht (Teil "request" mit JSON).
	 */
	suspend fun postMultipartJson(
		path: List<String>,
		jsonParts: Map<String, String>,
		headers: Map<String, String> = emptyMap(),
	): RawRestResponse = withContext(Dispatchers.IO) {
		val url = URLBuilder().apply {
			takeFrom(restBaseUrl)
			appendPathSegments(path)
		}.buildString()

		val token = tokenProvider()
		val response = httpClient.post(url) {
			header(HttpHeaders.Authorization, "Bearer $token")
			header(HttpHeaders.Accept, "application/json, text/plain, */*")
			headers.forEach { (k, v) -> header(k, v) }
			setBody(MultiPartFormDataContent(formData {
				jsonParts.forEach { (name, json) ->
					append(name, json, Headers.build {
						append(HttpHeaders.ContentType, "application/json; charset=utf-8")
					})
				}
			}))
		}
		RawRestResponse(url, response.status.value, response.bodyAsText())
	}

	suspend fun getAppData() = get(UntisRestEndpoints.APP_DATA)

	suspend fun getTimetableFilter(
		resourceType: String = UntisRestEndpoints.Values.RESOURCE_TYPE_STUDENT,
		headers: Map<String, String> = emptyMap(),
	) = get(
		UntisRestEndpoints.TIMETABLE_FILTER,
		mapOf(
			UntisRestEndpoints.Params.RESOURCE_TYPE to resourceType,
			UntisRestEndpoints.Params.TIMETABLE_TYPE to UntisRestEndpoints.Values.TIMETABLE_TYPE_MY,
		),
		headers
	)

	/**
	 * Lädt die Stundenplan-Einträge.
	 *
	 * @param start Datum im Format YYYY-MM-DD
	 * @param end Datum im Format YYYY-MM-DD
	 * @param resourceId numerische ID der Ressource (bei Schülern die studentId, NICHT die personId)
	 * @param format Format-ID der Schule; `null` lässt den Parameter weg
	 */
	suspend fun getTimetableEntries(
		start: String,
		end: String,
		resourceId: Long,
		resourceType: String = UntisRestEndpoints.Values.RESOURCE_TYPE_STUDENT,
		format: String? = UntisRestEndpoints.Values.DEFAULT_FORMAT,
		headers: Map<String, String> = emptyMap(),
	) = get(
		UntisRestEndpoints.TIMETABLE_ENTRIES,
		buildMap {
			put(UntisRestEndpoints.Params.START, start)
			put(UntisRestEndpoints.Params.END, end)
			format?.let { put(UntisRestEndpoints.Params.FORMAT, it) }
			put(UntisRestEndpoints.Params.RESOURCE_TYPE, resourceType)
			put(UntisRestEndpoints.Params.RESOURCES, resourceId.toString())
			put(UntisRestEndpoints.Params.TIMETABLE_TYPE, UntisRestEndpoints.Values.TIMETABLE_TYPE_MY)
			put(UntisRestEndpoints.Params.LAYOUT, UntisRestEndpoints.Values.LAYOUT_START_TIME)
		},
		headers
	)
}
