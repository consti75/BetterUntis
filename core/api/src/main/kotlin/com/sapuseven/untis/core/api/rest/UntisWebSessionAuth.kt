package com.sapuseven.untis.core.api.rest

import com.sapuseven.untis.core.api.mobile.model.untis.Auth
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.cookies
import io.ktor.http.Cookie
import io.ktor.http.CookieEncoding
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.takeFrom
import io.ktor.util.encodeBase64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Zweiter Anmeldeweg: Web-Sitzung über die Mobile-API (Einmal-Code aus dem App-Schlüssel)
 * und danach ein vollwertiges Bearer-Token über `/WebUntis/api/token/new` – so wie im Browser.
 *
 * Hintergrund: Das Token aus `getAuthToken` hat bei manchen Schulen nur den Scope `mg:r`
 * (Nachrichten lesen) und reicht nicht für den Stundenplan.
 *
 * Der [httpClient] MUSS das Ktor-Plugin `HttpCookies` mit [cookiesStorage] installiert haben
 * und `expectSuccess = false` gesetzt sein.
 */
class UntisWebSessionAuth(
	private val httpClient: HttpClient,
	private val cookiesStorage: CookiesStorage,
) {

	data class Result(
		val token: String?,
		val steps: List<RawRestResponse>,
	)

	/**
	 * @param jsonRpcUrl z. B. `https://xyz.webuntis.com/WebUntis/jsonrpc_intern.do?school=abc`
	 * @param baseUrl z. B. `https://xyz.webuntis.com/WebUntis` (ggf. mit `?school=abc`)
	 */
	suspend fun obtainToken(
		jsonRpcUrl: String,
		baseUrl: String,
		school: String,
		user: String?,
		key: String?,
	): Result = withContext(Dispatchers.IO) {
		val steps = mutableListOf<RawRestResponse>()

		// 1) Sitzung über die Mobile-API öffnen (setzt das Cookie JSESSIONID)
		val loginUrl = URLBuilder().apply {
			takeFrom(jsonRpcUrl)
			parameters.append("m", METHOD)
			parameters.append("v", "i2.2")
		}.buildString()
		val auth = Json.encodeToJsonElement(Auth.serializer(), Auth(user, key))
		val body = buildJsonObject {
			put("id", "untis-mobile-android")
			put("jsonrpc", "2.0")
			put("method", METHOD)
			put("params", buildJsonArray {
				add(buildJsonObject {
					put("elementId", 0)
					put("deviceOs", "AND")
					put("deviceOsVersion", "")
					put("auth", auth)
				})
			})
		}
		val loginResponse = httpClient.post(loginUrl) {
			contentType(ContentType.Application.Json)
			setBody(body.toString())
		}
		val sessionCookies = httpClient.cookies(loginUrl).map { it.name }
		steps += RawRestResponse(
			loginUrl,
			loginResponse.status.value,
			"Cookies danach: ${sessionCookies.ifEmpty { listOf("keine") }}\n\n" + loginResponse.bodyAsText().take(MAX_LOGIN_BODY)
		)

		// 2) Token holen; der Browser schickt zusätzlich das Cookie schoolname="_<base64(schule)>"
		val tokenUrl = URLBuilder().apply {
			takeFrom(baseUrl)
			appendPathSegments("api", "token", "new")
			parameters.clear()
		}.buildString()
		cookiesStorage.addCookie(
			Url(tokenUrl),
			Cookie(
				name = "schoolname",
				value = "\"_${school.encodeToByteArray().encodeBase64()}\"",
				encoding = CookieEncoding.RAW,
				path = "/",
			)
		)
		val tokenResponse = httpClient.get(tokenUrl) {
			header(HttpHeaders.Accept, "text/plain, application/json, */*")
		}
		val text = tokenResponse.bodyAsText().trim().trim('"')
		val isJwt = tokenResponse.status.value in 200..299 && text.count { it == '.' } == 2 && text.startsWith("ey")
		steps += RawRestResponse(
			tokenUrl,
			tokenResponse.status.value,
			if (isJwt) "(JWT erhalten, ${text.length} Zeichen)" else text.take(MAX_LOGIN_BODY)
		)

		Result(if (isJwt) text else null, steps)
	}

	private companion object {
		const val METHOD = "getUserData2017"
		const val MAX_LOGIN_BODY = 1500
	}
}
