package com.sapuseven.untis.core.api.rest

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.client.engine.mock.toByteArray
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UntisRestRawClientTest {
	@Test
	fun jwt_readsExpiry() {
		// {"alg":"none"} . {"exp":1700000000,"tenant_id":"123"} . sig
		val token = "eyJhbGciOiJub25lIn0.eyJleHAiOjE3MDAwMDAwMDAsInRlbmFudF9pZCI6IjEyMyJ9.c2ln"
		assertEquals(1700000000L, Jwt.expiresAtEpochSeconds(token))
		assertNull(Jwt.expiresAtEpochSeconds("kein-token"))
	}

	@Test
	fun entries_buildsUrlAndHeaders() = runBlocking {
		var seenUrl = ""
		var seenAuth: String? = null
		var seenTenant: String? = null
		val engine = MockEngine { request ->
			seenUrl = request.url.toString()
			seenAuth = request.headers["Authorization"]
			seenTenant = request.headers["Tenant-Id"]
			respond("{}", HttpStatusCode.OK)
		}
		val client = UntisRestRawClient(HttpClient(engine), "https://example.webuntis.com/WebUntis/api/rest?school=test") { "TOKEN" }

		val response = client.getTimetableEntries("2026-12-07", "2026-12-13", 4711, headers = mapOf("Tenant-Id" to "99"))

		assertEquals(200, response.status)
		assertEquals(
			"https://example.webuntis.com/WebUntis/api/rest/view/v1/timetable/entries?school=test&start=2026-12-07&end=2026-12-13&format=1&resourceType=STUDENT&resources=4711&timetableType=MY_TIMETABLE&layout=START_TIME",
			seenUrl
		)
		assertEquals("Bearer TOKEN", seenAuth)
		assertEquals("99", seenTenant)
	}

	@Test
	fun multipart_sendsJsonRequestPart() = runBlocking {
		var seenUrl = ""
		var seenMethod = ""
		var seenType = ""
		var seenBody = ""
		val engine = MockEngine { request ->
			seenUrl = request.url.toString()
			seenMethod = request.method.value
			seenType = request.body.contentType.toString()
			seenBody = String(request.body.toByteArray())
			respond("{}", HttpStatusCode.Created)
		}
		val client = UntisRestRawClient(HttpClient(engine), "https://example.webuntis.com/WebUntis/api/rest") { "TOKEN" }

		val response = client.postMultipartJson(listOf("view", "v2", "messages"), mapOf("request" to "{\"subject\":\"Hallo\"}"))

		assertEquals(201, response.status)
		assertEquals("POST", seenMethod)
		assertEquals("https://example.webuntis.com/WebUntis/api/rest/view/v2/messages", seenUrl)
		org.junit.Assert.assertTrue(seenType, seenType.startsWith("multipart/form-data"))
		org.junit.Assert.assertTrue(seenBody, seenBody.contains("name=request") || seenBody.contains("name=\"request\""))
		org.junit.Assert.assertTrue(seenBody, seenBody.contains("{\"subject\":\"Hallo\"}"))
		org.junit.Assert.assertTrue(seenBody, seenBody.contains("application/json"))
	}
}
