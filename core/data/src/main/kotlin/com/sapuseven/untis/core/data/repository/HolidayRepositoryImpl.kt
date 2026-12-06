package com.sapuseven.untis.core.data.repository

import android.util.Log
import com.sapuseven.untis.core.data.service.RestSessionManager
import com.sapuseven.untis.core.database.dao.UserDao
import com.sapuseven.untis.core.domain.holiday.HessenHolidays
import com.sapuseven.untis.core.domain.holiday.HolidayRepository
import com.sapuseven.untis.core.model.timetable.SchoolHoliday
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Ferien und Feiertage. Quellen (zusammengeführt):
 * 1. Stammdaten der alten Untis-API (beim Login gespeichert)
 * 2. `app/data` der neuen REST-API (einmal täglich geladen und gespeichert)
 * 3. gesetzliche Feiertage in Hessen (berechnet) – nur, wenn Untis den Tag nicht schon abdeckt
 */
@Singleton
class HolidayRepositoryImpl @Inject constructor(
	@Named("cacheDir") private val cacheDir: File,
	private val userDao: UserDao,
	private val restSessionManager: RestSessionManager,
) : HolidayRepository {
	companion object {
		private const val TAG = "Holidays"
		private const val REST_MAX_AGE_MS = 24 * 60 * 60 * 1000L
		private val json = Json { ignoreUnknownKeys = true }

		/**
		 * Liest die Ferienliste aus der REST-Antwort `app/data`.
		 * Absichtlich tolerant, weil das Format nicht offiziell dokumentiert ist.
		 */
		fun parseAppDataHolidays(body: String): List<SchoolHoliday> {
			val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
			val list = root["holidays"] as? JsonArray ?: return emptyList()
			return list.mapNotNull { item ->
				val o = item as? JsonObject ?: return@mapNotNull null
				fun str(vararg keys: String) = keys.firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" } }
				fun date(vararg keys: String) = str(*keys)?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
				val start = date("start", "startDate", "from", "dateFrom") ?: return@mapNotNull null
				val end = date("end", "endDate", "to", "dateTo") ?: start
				SchoolHoliday(str("longName", "name", "displayName") ?: "Ferien", start, maxOf(start, end))
			}
		}
	}

	private val mutex = Mutex()
	private val memory = mutableMapOf<Long, Pair<Long, List<SchoolHoliday>>>()

	override suspend fun getHolidays(user: User): List<SchoolHoliday> = mutex.withLock {
		val now = System.currentTimeMillis()
		memory[user.id]?.let { (time, list) -> if (now - time < 60 * 60 * 1000L) return list }

		val fromDb = runCatching {
			userDao.getByIdWithData(user.id)?.holidays.orEmpty().mapNotNull { h ->
				val start = h.startDate ?: return@mapNotNull null
				SchoolHoliday(h.longName.ifBlank { h.name }.ifBlank { "Ferien" }, start, h.endDate ?: start)
			}
		}.getOrDefault(emptyList())

		val fromRest = if (user.isAnonymous) emptyList() else restHolidays(user)

		val untis = (fromDb + fromRest).distinctBy { Triple(it.start, it.end, it.name) }

		val year = Clock.System.todayIn(TimeZone.currentSystemDefault()).year
		val legal = (year - 1..year + 1).flatMap { HessenHolidays.forYear(it) }
			.filter { holiday -> untis.none { holiday.start in it } }

		val result = (untis + legal).sortedBy { it.start }
		memory[user.id] = now to result
		result
	}

	private suspend fun restHolidays(user: User): List<SchoolHoliday> {
		val file = File(cacheDir, "holidays_rest/${user.id}.json").apply { parentFile?.mkdirs() }
		val serializer = ListSerializer(SchoolHoliday.serializer())
		val cached = file.takeIf { it.exists() }?.let { runCatching { json.decodeFromString(serializer, it.readText()) }.getOrNull() }

		if (cached != null && System.currentTimeMillis() - file.lastModified() < REST_MAX_AGE_MS) return cached

		return try {
			val body = restSessionManager.request(user) { client, _ -> client.getAppData() }.body
			val parsed = parseAppDataHolidays(body)
			if (parsed.isNotEmpty()) file.writeText(json.encodeToString(serializer, parsed))
			parsed.ifEmpty { cached.orEmpty() }
		} catch (e: Exception) {
			Log.w(TAG, "Ferien konnten nicht geladen werden", e)
			cached.orEmpty()
		}
	}
}
