package com.sapuseven.untis.core.api.rest

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UntisWebSessionAuthTest {
	@Test
	fun obtainToken_sendsSessionAndSchoolCookie() = runBlocking {
		val jwt = "eyJhbGciOiJub25lIn0.eyJleHAiOjF9.c2ln"
		var tokenCookieHeader = ""
		var loginUrl = ""
		val engine = MockEngine { request ->
			if (request.url.encodedPath.endsWith("jsonrpc_intern.do")) {
				loginUrl = request.url.toString()
				respond(
					"""{"result":{}}""", HttpStatusCode.OK,
					headersOf("Set-Cookie", "JSESSIONID=ABC123; Path=/WebUntis; HttpOnly")
				)
			} else {
				tokenCookieHeader = request.headers["Cookie"] ?: ""
				respond(jwt, HttpStatusCode.OK)
			}
		}
		val storage = AcceptAllCookiesStorage()
		val client = HttpClient(engine) {
			expectSuccess = false
			install(HttpCookies) { this.storage = storage }
		}

		val result = UntisWebSessionAuth(client, storage).obtainToken(
			jsonRpcUrl = "https://x.webuntis.com/WebUntis/jsonrpc_intern.do?school=schuldorf",
			baseUrl = "https://x.webuntis.com/WebUntis?school=schuldorf",
			school = "schuldorf",
			user = "u",
			key = "JBSWY3DPEHPK3PXP",
		)

		assertEquals(jwt, result.token)
		assertTrue(loginUrl, loginUrl.contains("m=getUserData2017"))
		assertTrue(tokenCookieHeader, tokenCookieHeader.contains("JSESSIONID=ABC123"))
		assertTrue(tokenCookieHeader, tokenCookieHeader.contains("schoolname=\"_c2NodWxkb3Jm\""))
		assertEquals("https://x.webuntis.com/WebUntis/api/token/new", result.steps[1].url)
	}
}
