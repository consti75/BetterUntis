package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.data.service.UntisRestException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectMessageSendTest {
	private val companion = UntisDirectMessageRepository.Companion

	@Test
	fun parsesRecipientGroups() {
		val body = """
			[
			  {"type":"CLASS_TEACHERS","persons":[{"userId":11,"displayName":"Feldt-Caesar Nora","tags":["M"]}]},
			  {"type":"TEACHERS","persons":[
			    {"userId":12,"displayName":"Pospischil Annika","tags":["POWI 3","D"],"imageUrl":""},
			    {"userId":12,"displayName":"Pospischil Annika","tags":[]},
			    {"displayName":"ohne ID"}
			  ]},
			  {"type":"OTHERS","persons":[]}
			]
		""".trimIndent()
		val groups = companion.parseRecipientGroups(body)
		assertEquals(listOf("CLASS_TEACHERS", "TEACHERS"), groups.map { it.type })
		assertEquals(11L, groups[0].persons.single().id)
		assertEquals(listOf("POWI 3", "D"), groups[1].persons.single().tags)
		assertEquals(null, groups[1].persons.single().imageUrl)
	}

	@Test
	fun picksTeacherOption() {
		assertEquals("TEACHER", companion.pickRecipientOption("""{"recipientOptions":["STUDENTS","TEACHER"]}"""))
		assertEquals("TEACHER", companion.pickRecipientOption("""{"recipientOptions":"TEACHER"}"""))
		assertEquals("CUSTOM", companion.pickRecipientOption("""{"recipientOptions":["CUSTOM"]}"""))
		assertEquals("TEACHER", companion.pickRecipientOption("""{}"""))
	}

	@Test
	fun buildsRequestLikeWebUntis() {
		val request = Json.parseToJsonElement(companion.buildSendRequest("Frage", "Hallo \"Frau\" M.", listOf(11, 12, 11), "TEACHER")).jsonObject
		assertEquals("Frage", request["subject"]!!.jsonPrimitive.content)
		assertEquals("Hallo \"Frau\" M.", request["content"]!!.jsonPrimitive.content)
		assertEquals("TEACHER", request["recipientOption"]!!.jsonPrimitive.content)
		assertEquals(listOf("11", "12"), request["recipientPersons"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content })
		assertEquals(0, request["recipientGroups"]!!.jsonArray.size)
	}

	@Test
	fun explainsErrors() {
		val e = UntisRestException("HTTP 400 bei https://x.webuntis.com/WebUntis/api/rest/view/v2/messages: {\"errorMessage\":\"Betreff fehlt\"}", 400)
		assertTrue(companion.sendErrorText(e), companion.sendErrorText(e).endsWith("Betreff fehlt"))
		assertTrue(companion.sendErrorText(UntisRestException("x", 403)).contains("erlaubt"))
	}
}
