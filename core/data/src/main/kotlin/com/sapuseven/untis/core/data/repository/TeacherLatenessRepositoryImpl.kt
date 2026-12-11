package com.sapuseven.untis.core.data.repository

import android.content.Context
import com.sapuseven.untis.core.domain.lateness.TeacherLateness
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository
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
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Speichert die erfassten Verspätungen der Lehrkräfte pro Profil als kleine JSON-Datei
 * im App-Speicher (MEGA Untis). Nichts davon wird an die Schule geschickt.
 */
@Singleton
class TeacherLatenessRepositoryImpl @Inject constructor(
	@ApplicationContext private val context: Context,
) : TeacherLatenessRepository {
	@Serializable
	internal data class StoredEntry(
		val periodId: Long,
		val teacherId: Long,
		val teacherName: String,
		val subject: String = "",
		val lessonStart: String,
		val minutesLate: Int,
	)

	@Serializable
	internal data class Stored(
		val version: Int = 1,
		val entries: List<StoredEntry> = emptyList(),
		val askTeachers: List<Long> = emptyList(),
	)

	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
	private val mutex = Mutex()
	private val state = MutableStateFlow<Map<Long, TeacherLatenessData>>(emptyMap())

	private fun file(userId: Long) = File(File(context.filesDir, "teacher_lateness").apply { mkdirs() }, "$userId.json")

	private suspend fun ensureLoaded(userId: Long) = mutex.withLock {
		if (userId in state.value) return@withLock
		val loaded = withContext(Dispatchers.IO) {
			runCatching { decode(file(userId).readText()) }.getOrDefault(TeacherLatenessData())
		}
		state.update { it + (userId to loaded) }
	}

	override fun observe(userId: Long): Flow<TeacherLatenessData> =
		state.onStart { ensureLoaded(userId) }.map { it[userId] ?: TeacherLatenessData() }

	private suspend fun change(userId: Long, block: (TeacherLatenessData) -> TeacherLatenessData) {
		ensureLoaded(userId)
		mutex.withLock {
			val updated = block(state.value[userId] ?: TeacherLatenessData())
			state.update { it + (userId to updated) }
			withContext(Dispatchers.IO) {
				runCatching {
					val target = file(userId)
					val tmp = File(target.parentFile, target.name + ".tmp")
					tmp.writeText(encode(updated))
					tmp.renameTo(target)
				}
			}
		}
	}

	override suspend fun record(userId: Long, entries: List<TeacherLateness>) = change(userId) { data ->
		val keys = entries.map { it.periodId to it.teacherId }.toSet()
		data.copy(entries = data.entries.filterNot { (it.periodId to it.teacherId) in keys } + entries)
	}

	override suspend fun removeLesson(userId: Long, periodId: Long) = change(userId) { data ->
		data.copy(entries = data.entries.filterNot { it.periodId == periodId })
	}

	override suspend fun removeTeacher(userId: Long, teacherId: Long) = change(userId) { data ->
		data.copy(entries = data.entries.filterNot { it.teacherId == teacherId }, askTeachers = data.askTeachers - teacherId)
	}

	override suspend fun setAsk(userId: Long, teacherIds: Collection<Long>, ask: Boolean) = change(userId) { data ->
		data.copy(askTeachers = if (ask) data.askTeachers + teacherIds else data.askTeachers - teacherIds.toSet())
	}

	override suspend fun exportJson(userId: Long): String? {
		ensureLoaded(userId)
		val data = state.value[userId] ?: return null
		if (data.entries.isEmpty() && data.askTeachers.isEmpty()) return null
		return encode(data)
	}

	override suspend fun importJson(userId: Long, json: String, replace: Boolean) {
		val backup = decode(json)
		change(userId) { current ->
			if (replace) backup
			else TeacherLatenessData(
				entries = (current.entries + backup.entries).associateBy { it.periodId to it.teacherId }.values.toList(),
				askTeachers = current.askTeachers + backup.askTeachers,
			)
		}
	}

	private fun encode(data: TeacherLatenessData): String = json.encodeToString(
		Stored.serializer(),
		Stored(
			entries = data.entries.map {
				StoredEntry(it.periodId, it.teacherId, it.teacherName, it.subject, it.lessonStart.toString(), it.minutesLate)
			},
			askTeachers = data.askTeachers.toList(),
		)
	)

	internal fun decode(text: String): TeacherLatenessData {
		val stored = json.decodeFromString(Stored.serializer(), text)
		return TeacherLatenessData(
			entries = stored.entries.mapNotNull { e ->
				val start = runCatching { LocalDateTime.parse(e.lessonStart) }.getOrNull() ?: return@mapNotNull null
				TeacherLateness(e.periodId, e.teacherId, e.teacherName, e.subject, start, e.minutesLate)
			},
			askTeachers = stored.askTeachers.toSet(),
		)
	}
}
