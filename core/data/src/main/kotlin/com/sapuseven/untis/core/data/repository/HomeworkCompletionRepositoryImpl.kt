package com.sapuseven.untis.core.data.repository

import android.content.Context
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Speichert die Haken pro Benutzer als kleine JSON-Datei im App-Speicher (MEGA Untis) */
@Singleton
class HomeworkCompletionRepositoryImpl @Inject constructor(
	@ApplicationContext private val context: Context,
) : HomeworkCompletionRepository {
	private val json = Json { ignoreUnknownKeys = true }
	private val serializer = MapSerializer(Long.serializer(), Boolean.serializer())
	private val mutex = Mutex()
	private val state = MutableStateFlow<Map<Long, Map<Long, Boolean>>>(emptyMap())

	private fun file(userId: Long) = File(File(context.filesDir, "homework_done").apply { mkdirs() }, "$userId.json")

	private suspend fun ensureLoaded(userId: Long) = mutex.withLock {
		if (userId in state.value) return@withLock
		val loaded = withContext(Dispatchers.IO) {
			runCatching { json.decodeFromString(serializer, file(userId).readText()) }.getOrDefault(emptyMap())
		}
		state.update { it + (userId to loaded) }
	}

	override fun observe(userId: Long): Flow<Map<Long, Boolean>> =
		state.onStart { ensureLoaded(userId) }.map { it[userId].orEmpty() }

	override suspend fun setCompleted(userId: Long, homeworkId: Long, completed: Boolean) {
		ensureLoaded(userId)
		mutex.withLock {
			val updated = state.value[userId].orEmpty() + (homeworkId to completed)
			state.update { it + (userId to updated) }
			withContext(Dispatchers.IO) {
				runCatching { file(userId).writeText(json.encodeToString(serializer, updated)) }
			}
		}
	}

	override suspend fun replaceAll(userId: Long, values: Map<Long, Boolean>) {
		ensureLoaded(userId)
		mutex.withLock {
			state.update { it + (userId to values) }
			withContext(Dispatchers.IO) {
				runCatching { file(userId).writeText(json.encodeToString(serializer, values)) }
			}
		}
	}
}
