package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.api.rest.model.Message
import com.sapuseven.untis.core.api.rest.model.MessagesDraftsResponse
import com.sapuseven.untis.core.api.rest.model.MessagesResponse
import com.sapuseven.untis.core.api.rest.model.MessagesSentResponse
import com.sapuseven.untis.core.data.mapper.toDomain
import com.sapuseven.untis.core.data.service.RestSessionManager
import com.sapuseven.untis.core.data.service.UntisRestException
import com.sapuseven.untis.core.model.messages.MessageRecipient
import com.sapuseven.untis.core.model.messages.MessageRecipientGroup
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.Json
import com.sapuseven.untis.core.domain.repository.DirectMessageRepository
import com.sapuseven.untis.core.model.messages.DirectMessage
import com.sapuseven.untis.core.model.user.User
import crocodile8.universal_cache.time.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import javax.inject.Inject
import javax.inject.Named

/**
 * Nachrichten (Messenger) über die WebUntis-REST-API.
 * Läuft über dieselbe Web-Sitzung wie der Stundenplan ([RestSessionManager]) –
 * das alte Token der Mobile-API wird von vielen Schulen mit "401 Unauthorized" abgelehnt.
 */
class UntisDirectMessageRepository @Inject constructor(
	private val restSessionManager: RestSessionManager,
	@Named("cacheDir") cacheDir: File,
	timeProvider: TimeProvider,
	private val engineFactory: io.ktor.client.engine.HttpClientEngineFactory<*>,
) : BaseCachedRepository(cacheDir, timeProvider), DirectMessageRepository {
	override fun getMessage(user: User, id: Long): Flow<DirectMessage> =
		cached<Long, Message>("messenger/message") { rest(user, listOf("view", "v1", "messages", it.toString())) }
			.invoke(id, user.id)
			.map(Message::toDomain)

	override fun getMessages(user: User): Flow<List<DirectMessage>> =
		cached<MessagesResponse>("messenger/messages") { rest(user, listOf("view", "v1", "messages")) }
			.invoke(user.id)
			.map { result ->
				result.incomingMessages?.map { it.toDomain() } ?: emptyList()
			}

	override fun getMessagesSent(user: User): Flow<List<DirectMessage>> =
		cached<MessagesSentResponse>("messenger/messagesSent") { rest(user, listOf("view", "v1", "messages", "sent")) }
			.invoke(user.id)
			.map { result ->
				result.sentMessages?.map { it.toDomain() } ?: emptyList()
			}

	override fun getMessagesDrafts(user: User): Flow<List<DirectMessage>> =
		cached<MessagesDraftsResponse>("messenger/messagesDrafts") { rest(user, listOf("view", "v1", "messages", "drafts")) }
			.invoke(user.id)
			.map { result ->
				result.draftMessages?.map { it.toDomain() } ?: emptyList()
			}

	override suspend fun getRecipients(user: User): List<MessageRecipientGroup> {
		val body = firstAvailable(listOf("v1", "v2")) { version ->
			restSessionManager.request(user) { client, headers ->
				client.get(listOf("view", version, "messages", "recipients", "static", "persons"), headers = headers)
			}.body
		}
		return parseRecipientGroups(body)
	}

	override suspend fun sendMessage(user: User, subject: String, content: String, recipientIds: List<Long>) {
		require(recipientIds.isNotEmpty()) { "Bitte mindestens einen Empfänger auswählen." }
		require(subject.isNotBlank()) { "Bitte einen Betreff eingeben." }
		require(content.isNotBlank()) { "Bitte einen Text eingeben." }

		val option = runCatching {
			pickRecipientOption(restSessionManager.request(user) { client, headers ->
				client.get(listOf("view", "v1", "messages", "permissions"), headers = headers)
			}.body)
		}.getOrDefault(DEFAULT_RECIPIENT_OPTION)

		val request = buildSendRequest(subject.trim(), content.trim(), recipientIds, option)
		try {
			// Wie die WebUntis-Webseite: zuerst v2, bei älteren Servern v1
			firstAvailable(listOf("v2", "v1")) { version ->
				restSessionManager.request(user) { client, headers ->
					client.postMultipartJson(listOf("view", version, "messages"), mapOf("request" to request), headers)
				}
			}
		} catch (e: UntisRestException) {
			throw Exception(sendErrorText(e), e)
		}
	}

	override suspend fun downloadAttachment(user: User, attachment: com.sapuseven.untis.core.model.timetable.Attachment, target: File) {
		// Speicher-Anhänge: zuerst eine kurz gültige Download-Adresse holen (wie die WebUntis-App)
		val (url, headers) = attachment.storageId?.let { id ->
			val body = restSessionManager.request(user) { client, headers ->
				client.get(listOf("view", "v1", "messages", id, "attachmentstorageurl"), headers = headers)
			}.body
			parseStorageUrl(body) ?: throw Exception("Keine Download-Adresse für ${attachment.name}")
		} ?: (attachment.url to emptyMap())

		require(url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
			"Anhang ${attachment.name} kann nicht geladen werden"
		}

		val engine = engineFactory.create()
		val client = io.ktor.client.HttpClient(engine) {
			expectSuccess = false
			install(io.ktor.client.plugins.HttpTimeout) {
				requestTimeoutMillis = 120_000
				connectTimeoutMillis = 20_000
			}
		}
		try {
			target.parentFile?.mkdirs()
			val tmp = File(target.parentFile, target.name + ".part")
			client.prepareGet(url) { headers.forEach { (k, v) -> header(k, v) } }.execute { response ->
				if (response.status.value !in 200..299)
					throw UntisRestException("HTTP ${response.status.value} beim Laden von ${attachment.name}", response.status.value)
				val channel = response.bodyAsChannel()
				tmp.outputStream().use { out ->
					val buffer = ByteArray(64 * 1024)
					var total = 0L
					while (true) {
						val read = channel.readAvailable(buffer, 0, buffer.size)
						if (read == -1) break
						total += read
						if (total > MAX_ATTACHMENT_BYTES) throw Exception("Anhang ist zu groß")
						out.write(buffer, 0, read)
					}
				}
			}
			if (!tmp.renameTo(target)) {
				tmp.copyTo(target, overwrite = true)
				tmp.delete()
			}
		} finally {
			File(target.parentFile, target.name + ".part").delete()
			client.close()
			engine.close()
		}
	}

	/** Probiert die API-Versionen der Reihe nach – nur bei "gibt es nicht" (404/405) geht es weiter */
	private suspend fun <T> firstAvailable(versions: List<String>, block: suspend (String) -> T): T {
		var last: UntisRestException? = null
		for (version in versions) {
			try {
				return block(version)
			} catch (e: UntisRestException) {
				if (e.status != 404 && e.status != 405) throw e
				last = e
			}
		}
		throw last ?: UntisRestException("Keine API-Version verfügbar")
	}

	private suspend inline fun <reified T> rest(user: User, path: List<String>): T {
		val body = restSessionManager.request(user) { client, headers -> client.get(path, headers = headers) }.body
		return json.decodeFromString(body)
	}

	internal companion object {
		const val DEFAULT_RECIPIENT_OPTION = "TEACHER"
		private const val MAX_ATTACHMENT_BYTES = 100L * 1024 * 1024

		/** Antwort von …/attachmentstorageurl: Adresse und nötige Kopfzeilen */
		fun parseStorageUrl(body: String): Pair<String, Map<String, String>>? {
			val obj = json.parseToJsonElement(body) as? JsonObject ?: return null
			val url = obj.string("downloadUrl")?.takeIf { it.isNotBlank() } ?: return null
			val headers = (obj["additionalHeaders"] as? JsonArray).orEmpty().mapNotNull { h ->
				val o = h as? JsonObject ?: return@mapNotNull null
				val key = o.string("key")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
				key to o.string("value").orEmpty()
			}.toMap()
			return url to headers
		}

		/** Liest die Empfängerliste (Gruppen mit Personen) tolerant aus */
		fun parseRecipientGroups(body: String): List<MessageRecipientGroup> {
			val root = json.parseToJsonElement(body)
			val groups = when (root) {
				is JsonArray -> root
				is JsonObject -> (root["data"] ?: root["groups"]) as? JsonArray ?: JsonArray(emptyList())
				else -> JsonArray(emptyList())
			}
			return groups.mapNotNull { group ->
				val obj = group as? JsonObject ?: return@mapNotNull null
				val type = obj.string("type")?.uppercase() ?: "OTHERS"
				val persons = (obj["persons"] as? JsonArray).orEmpty().mapNotNull { person ->
					val p = person as? JsonObject ?: return@mapNotNull null
					val id = p.long("userId") ?: p.long("id") ?: return@mapNotNull null
					val name = (p.string("displayName") ?: p.string("name"))?.trim()?.takeIf { it.isNotEmpty() }
						?: return@mapNotNull null
					val tags = (p["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
					MessageRecipient(id, name, tags, p.string("imageUrl")?.takeIf { it.isNotBlank() })
				}.distinctBy { it.id }
				if (persons.isEmpty()) null else MessageRecipientGroup(type, persons)
			}
		}

		/** Welche Empfänger-Art beim Senden angegeben wird (bei Schülern: Lehrkräfte) */
		fun pickRecipientOption(body: String): String {
			val options = when (val value = (json.parseToJsonElement(body) as? JsonObject)?.get("recipientOptions")) {
				is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
				is JsonPrimitive -> listOfNotNull(value.contentOrNull)
				else -> emptyList()
			}
			return if (DEFAULT_RECIPIENT_OPTION in options) DEFAULT_RECIPIENT_OPTION else options.firstOrNull() ?: DEFAULT_RECIPIENT_OPTION
		}

		/** Inhalt des Formularteils "request" – gleicher Aufbau wie bei der WebUntis-Webseite */
		fun buildSendRequest(subject: String, content: String, recipientIds: List<Long>, option: String): String =
			buildJsonObject {
				put("subject", subject)
				put("content", content)
				put("recipientOption", option)
				putJsonArray("recipientPersons") { recipientIds.distinct().forEach { id -> addJsonObject { put("id", id) } } }
				putJsonArray("recipientGroups") {}
			}.toString()

		/** Fehlermeldung des Servers verständlich machen */
		fun sendErrorText(e: UntisRestException): String {
			val body = e.message.orEmpty().substringAfter(": ", "")
			val server = runCatching {
				val obj = json.parseToJsonElement(body) as? JsonObject
				obj?.string("errorMessage")
					?: (obj?.get("validationErrors") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.string("errorMessage") }?.joinToString(" ")
			}.getOrNull()?.takeIf { it.isNotBlank() }
			return when (e.status) {
				401, 403 -> "Deine Schule erlaubt dir nicht, Nachrichten zu schreiben."
				404, 405 -> "Dein WebUntis-Server bietet das Senden von Nachrichten nicht an."
				else -> "Nachricht konnte nicht gesendet werden" + (e.status?.let { " (Fehler $it)" } ?: "") + (server?.let { ": $it" } ?: ".")
			}
		}

		private fun JsonObject.string(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
		private fun JsonObject.long(key: String) = (this[key] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }
		private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()

		val json = Json {
			ignoreUnknownKeys = true
			coerceInputValues = true
			explicitNulls = false
			isLenient = true
		}
	}
}
