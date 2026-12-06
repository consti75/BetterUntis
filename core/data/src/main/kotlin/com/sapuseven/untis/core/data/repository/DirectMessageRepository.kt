package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.api.rest.model.Message
import com.sapuseven.untis.core.api.rest.model.MessagesDraftsResponse
import com.sapuseven.untis.core.api.rest.model.MessagesResponse
import com.sapuseven.untis.core.api.rest.model.MessagesSentResponse
import com.sapuseven.untis.core.data.mapper.toDomain
import com.sapuseven.untis.core.data.service.RestSessionManager
import kotlinx.serialization.json.Json
import com.sapuseven.untis.core.domain.repository.DirectMessageRepository
import com.sapuseven.untis.core.model.messages.DirectMessage
import com.sapuseven.untis.core.model.user.User
import crocodile8.universal_cache.time.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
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

	private suspend inline fun <reified T> rest(user: User, path: List<String>): T {
		val body = restSessionManager.request(user) { client, headers -> client.get(path, headers = headers) }.body
		return json.decodeFromString(body)
	}

	private companion object {
		val json = Json {
			ignoreUnknownKeys = true
			coerceInputValues = true
			explicitNulls = false
			isLenient = true
		}
	}
}
