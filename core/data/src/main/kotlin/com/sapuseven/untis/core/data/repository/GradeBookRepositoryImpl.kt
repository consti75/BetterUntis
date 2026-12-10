package com.sapuseven.untis.core.data.repository

import android.content.Context
import com.sapuseven.untis.core.domain.grades.GradeBookRepository
import com.sapuseven.untis.core.model.grades.GradeBook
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
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Speichert Noten und eigene Prüfungen als Datei pro Profil (MEGA Untis) */
@Singleton
class GradeBookRepositoryImpl @Inject constructor(
	@ApplicationContext private val context: Context,
) : GradeBookRepository {
	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
	private val mutex = Mutex()
	private val state = MutableStateFlow<Map<Long, GradeBook>>(emptyMap())

	private fun file(userId: Long) = File(File(context.filesDir, "grades").apply { mkdirs() }, "$userId.json")

	private suspend fun ensureLoaded(userId: Long) = mutex.withLock {
		if (userId in state.value) return@withLock
		val loaded = withContext(Dispatchers.IO) {
			runCatching { json.decodeFromString(GradeBook.serializer(), file(userId).readText()) }.getOrDefault(GradeBook())
		}
		state.update { it + (userId to loaded) }
	}

	override fun observe(userId: Long): Flow<GradeBook> =
		state.onStart { ensureLoaded(userId) }.map { it[userId] ?: GradeBook() }

	override suspend fun update(userId: Long, transform: (GradeBook) -> GradeBook) {
		ensureLoaded(userId)
		mutex.withLock {
			val updated = transform(state.value[userId] ?: GradeBook())
			state.update { it + (userId to updated) }
			withContext(Dispatchers.IO) {
				runCatching {
					// Erst in eine Hilfsdatei schreiben, dann umbenennen – so geht bei einem Absturz nichts verloren
					val target = file(userId)
					val tmp = File(target.parentFile, "${target.name}.tmp")
					tmp.writeText(json.encodeToString(GradeBook.serializer(), updated))
					if (!tmp.renameTo(target)) {
						target.writeText(tmp.readText())
						tmp.delete()
					}
				}
			}
		}
	}
}
