package com.sapuseven.untis.core.data.service

import com.sapuseven.untis.core.api.rest.Jwt
import com.sapuseven.untis.core.api.rest.RawRestResponse
import com.sapuseven.untis.core.api.rest.UntisRestEndpoints
import com.sapuseven.untis.core.api.rest.UntisRestRawClient
import com.sapuseven.untis.core.api.rest.UntisWebSessionAuth
import com.sapuseven.untis.core.model.user.User
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Fehler beim Zugriff auf die REST-API (inkl. HTTP-Status, falls vorhanden). */
class UntisRestException(message: String, val status: Int? = null) : Exception(message)

/**
 * Verwaltet pro Benutzerprofil eine Web-Sitzung (Cookies + Bearer-Token) für die WebUntis-REST-API.
 *
 * Ablauf: Sitzung über die Mobile-API mit dem App-Schlüssel öffnen → Token über /api/token/new.
 * Die Sitzung wird bei Ablauf des Tokens oder bei einer 401-Antwort automatisch erneuert.
 */
@Singleton
class RestSessionManager @Inject constructor(
	private val engineFactory: HttpClientEngineFactory<*>,
	private val clock: Clock,
) {
	private class Session(
		val engine: HttpClientEngine,
		val httpClient: HttpClient,
		val token: String,
		val headers: Map<String, String>,
	) {
		fun close() {
			httpClient.close()
			engine.close()
		}
	}

	private val sessions = ConcurrentHashMap<Long, Session>()
	private val mutex = Mutex()

	/**
	 * Führt [block] mit einem angemeldeten Client aus. Bei 401/403 wird einmal neu angemeldet.
	 * @return die erfolgreiche Antwort
	 * @throws UntisRestException wenn der Aufruf fehlschlägt
	 */
	suspend fun request(
		user: User,
		block: suspend (client: UntisRestRawClient, headers: Map<String, String>) -> RawRestResponse,
	): RawRestResponse {
		var response = run(user, block)
		if (response.status == 401 || response.status == 403) {
			invalidate(user)
			response = run(user, block)
		}
		if (!response.isSuccess) {
			throw UntisRestException("HTTP ${response.status} bei ${response.url}: ${response.body.take(300)}", response.status)
		}
		return response
	}

	fun invalidate(user: User) {
		sessions.remove(user.id)?.close()
	}

	private suspend fun run(
		user: User,
		block: suspend (UntisRestRawClient, Map<String, String>) -> RawRestResponse,
	): RawRestResponse {
		val session = getSession(user)
		val client = UntisRestRawClient(session.httpClient, user.school.api.rest) { session.token }
		return block(client, session.headers)
	}

	private suspend fun getSession(user: User): Session = mutex.withLock {
		sessions[user.id]?.takeIf { !isExpiringSoon(it.token) }?.let { return@withLock it }
		sessions.remove(user.id)?.close()
		login(user).also { sessions[user.id] = it }
	}

	private suspend fun login(user: User): Session {
		val engine = engineFactory.create()
		val cookies = AcceptAllCookiesStorage()
		val httpClient = HttpClient(engine) {
			expectSuccess = false
			install(HttpTimeout) { requestTimeoutMillis = 30_000 }
			install(HttpCookies) { storage = cookies }
		}

		try {
			val result = UntisWebSessionAuth(httpClient, cookies).obtainToken(
				jsonRpcUrl = user.school.api.jsonRpc,
				baseUrl = user.school.api.base,
				school = user.school.name,
				user = user.credentials?.user,
				key = user.credentials?.key,
			)
			val token = result.token ?: throw UntisRestException(
				"Anmeldung fehlgeschlagen: " + result.steps.joinToString(" | ") { "HTTP ${it.status}: ${it.body.take(200)}" }
			)

			val headers = buildMap {
				Jwt.payload(token)?.get("tenant_id")?.jsonPrimitive?.content?.let {
					put(UntisRestEndpoints.Headers.TENANT_ID, it)
				}
				loadSchoolYearId(httpClient, user, token)?.let {
					put(UntisRestEndpoints.Headers.SCHOOL_YEAR_ID, it)
				}
			}
			return Session(engine, httpClient, token, headers)
		} catch (e: Exception) {
			httpClient.close()
			engine.close()
			throw e
		}
	}

	/** Liest die ID des aktuellen Schuljahres aus app/data (optional, Fehler werden ignoriert). */
	private suspend fun loadSchoolYearId(httpClient: HttpClient, user: User, token: String): String? = runCatching {
		val response = UntisRestRawClient(httpClient, user.school.api.rest) { token }.getAppData()
		if (!response.isSuccess) return null
		val year = Json.parseToJsonElement(response.body).jsonObject["currentSchoolYear"] as? JsonObject
		(year?.get("id") as? JsonPrimitive)?.content
	}.getOrNull()

	private fun isExpiringSoon(token: String): Boolean {
		val exp = Jwt.expiresAtEpochSeconds(token) ?: return true
		return clock.now().epochSeconds >= exp - 60
	}
}
