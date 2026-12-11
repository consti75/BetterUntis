package com.sapuseven.untis.core.data.repository

import android.content.Context
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.domain.notes.LessonNoteRepository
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Speichert die eigenen Notizen zu Stunden pro Profil als kleine JSON-Datei
 * im App-Speicher (MEGA Untis). Nichts davon wird an die Schule geschickt.
 */
@Singleton
class LessonNoteRepositoryImpl @Inject constructor(
	@ApplicationContext private val context: Context,
) : LessonNoteRepository {
	@Serializable
	internal data class Stored(
		val version: Int = 1,
		val notes: List<LessonNote> = emptyList(),
	)

	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
	private val mutex = Mutex()
	private val state = MutableStateFlow<Map<Long, List<LessonNote>>>(emptyMap())

	private fun file(userId: Long) = File(File(context.filesDir, "lesson_notes").apply { mkdirs() }, "$userId.json")

	private suspend fun ensureLoaded(userId: Long) = mutex.withLock {
		if (userId in state.value) return@withLock
		val loaded = withContext(Dispatchers.IO) {
			runCatching { json.decodeFromString<Stored>(file(userId).readText()).notes }.getOrDefault(emptyList())
		}
		state.update { it + (userId to loaded) }
	}

	override fun observe(userId: Long): Flow<List<LessonNote>> =
		state.onStart { ensureLoaded(userId) }.map { it[userId].orEmpty() }

	override suspend fun get(userId: Long): List<LessonNote> {
		ensureLoaded(userId)
		return state.value[userId].orEmpty()
	}

	private suspend fun change(userId: Long, block: (List<LessonNote>) -> List<LessonNote>) {
		ensureLoaded(userId)
		mutex.withLock {
			val updated = block(state.value[userId].orEmpty())
			state.update { it + (userId to updated) }
			withContext(Dispatchers.IO) {
				runCatching {
					val target = file(userId)
					val tmp = File(target.parentFile, target.name + ".tmp")
					tmp.writeText(json.encodeToString(Stored.serializer(), Stored(notes = updated)))
					tmp.renameTo(target)
				}
			}
		}
	}

	override suspend fun save(userId: Long, note: LessonNote) = change(userId) { notes ->
		notes.filterNot { it.key == note.key } + note
	}

	override suspend fun delete(userId: Long, key: String) = change(userId) { notes ->
		notes.filterNot { it.key == key }
	}

	override suspend fun exportJson(userId: Long): String? {
		val notes = get(userId)
		if (notes.isEmpty()) return null
		return json.encodeToString(Stored.serializer(), Stored(notes = notes))
	}

	override suspend fun importJson(userId: Long, json: String, replace: Boolean) {
		val backup = this.json.decodeFromString<Stored>(json).notes
		change(userId) { current ->
			if (replace) backup
			else current.filterNot { c -> backup.any { it.key == c.key } } + backup
		}
	}
}
