package com.sapuseven.untis.core.data.repository

import android.util.Log
import com.sapuseven.untis.core.data.service.RestSessionManager
import com.sapuseven.untis.core.database.dao.UserDao
import com.sapuseven.untis.core.domain.region.SchoolRegionRepository
import com.sapuseven.untis.core.domain.region.StateHolidays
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
 * 3. gesetzliche Feiertage des Bundeslands der Schule (berechnet) – nur, wenn Untis den Tag nicht schon abdeckt
 */
@Singleton
class HolidayRepositoryImpl @Inject constructor(
	@Named("cacheDir") private val cacheDir: File,
	private val userDao: UserDao,
	private val restSessionManager: RestSessionManager,
	private val schoolRegion: SchoolRegionRepository,
) : HolidayRepository {
	companion object {
		private const val TAG = "Holidays"
		private const val REST_MAX_AGE_MS = 24 * 60 * 60 * 1000L
		private val json = Json { ignoreUnknownKeys = true }

		/**
		 * Führt Ferien zusammen, die denselben Zeitraum haben (z. B. aus beiden Untis-Quellen,
		 * einmal mit vollem Namen und einmal mit dem auf 20 Zeichen gekürzten Kurznamen).
		 * Bevorzugt wird der volle Name ([NamedHoliday.isLongName]), sonst der längere.
		 */
		fun mergeDuplicates(list: List<NamedHoliday>): List<SchoolHoliday> {
			val better = compareByDescending<NamedHoliday> { it.isLongName }.thenByDescending { it.holiday.name.length }
			val merged = mutableListOf<NamedHoliday>()
			list.sortedWith(compareBy<NamedHoliday> { it.holiday.start }.then(better)).forEach { item ->
				val index = merged.indexOfFirst { it.overlaps(item) && (it.holiday.start == item.holiday.start && it.holiday.end == item.holiday.end || similarNames(it.holiday.name, item.holiday.name)) }
				if (index < 0) {
					merged += item
				} else {
					val existing = merged[index]
					val best = listOf(existing, item).sortedWith(better).first()
					merged[index] = best.copy(
						holiday = best.holiday.copy(
							start = minOf(existing.holiday.start, item.holiday.start),
							end = maxOf(existing.holiday.end, item.holiday.end)
						)
					)
				}
			}
			return merged.map { it.holiday }
		}

		private fun NamedHoliday.overlaps(other: NamedHoliday) =
			holiday.start <= other.holiday.end && other.holiday.start <= holiday.end

		/** "Osterferien"/"Osterferiern", "Tag nach Christi Himmelfahrt"/"Tag nach Christi Him" */
		fun similarNames(a: String, b: String): Boolean {
			val x = a.lowercase().filter { it.isLetterOrDigit() }
			val y = b.lowercase().filter { it.isLetterOrDigit() }
			if (x.isEmpty() || y.isEmpty()) return false
			if (x.startsWith(y) || y.startsWith(x)) return true
			val common = x.zip(y).takeWhile { (c1, c2) -> c1 == c2 }.size
			return common >= 6 && common >= minOf(x.length, y.length) * 0.7
		}

		/**
		 * Liest die Ferienliste aus der REST-Antwort `app/data`.
		 * Absichtlich tolerant, weil das Format nicht offiziell dokumentiert ist.
		 */
		fun parseAppDataHolidays(body: String): List<SchoolHoliday> = parseAppDataHolidaysNamed(body).map { it.holiday }

		fun parseAppDataHolidaysNamed(body: String): List<NamedHoliday> {
			val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
			val list = root["holidays"] as? JsonArray ?: return emptyList()
			return list.mapNotNull { item ->
				val o = item as? JsonObject ?: return@mapNotNull null
				fun str(vararg keys: String) = keys.firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" } }
				fun date(vararg keys: String) = str(*keys)?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
				val start = date("start", "startDate", "from", "dateFrom") ?: return@mapNotNull null
				val end = date("end", "endDate", "to", "dateTo") ?: start
				val long = str("longName", "displayName")
				NamedHoliday(SchoolHoliday((long ?: str("name"))?.trim() ?: "Ferien", start, maxOf(start, end)), isLongName = long != null)
			}
		}
	}

	private val mutex = Mutex()
	private val memory = mutableMapOf<Long, Triple<Long, String?, List<SchoolHoliday>>>()

	override suspend fun getHolidays(user: User): List<SchoolHoliday> {
		// Bundesland vorab bestimmen (kann einmalig die Schulsuche fragen)
		val state = runCatching { schoolRegion.state(user) }.getOrNull()
		return getHolidays(user, state)
	}

	private suspend fun getHolidays(user: User, state: com.sapuseven.untis.core.model.region.GermanState?): List<SchoolHoliday> = mutex.withLock {
		val now = System.currentTimeMillis()
		memory[user.id]?.let { (time, code, list) -> if (now - time < 60 * 60 * 1000L && code == state?.code) return list }

		val fromDb = runCatching {
			userDao.getByIdWithData(user.id)?.holidays.orEmpty().mapNotNull { h ->
				val start = h.startDate ?: return@mapNotNull null
				NamedHoliday(
					SchoolHoliday(h.longName.ifBlank { h.name }.ifBlank { "Ferien" }.trim(), start, maxOf(start, h.endDate ?: start)),
					isLongName = h.longName.isNotBlank()
				)
			}
		}.getOrDefault(emptyList())

		val fromRest = if (user.isAnonymous) emptyList() else restHolidays(user)

		val untis = mergeDuplicates(fromDb + fromRest)

		val year = Clock.System.todayIn(TimeZone.currentSystemDefault()).year
		val legal = if (state == null) emptyList() else (year - 1..year + 1).flatMap { StateHolidays.forYear(state, it) }
			.filter { holiday -> untis.none { holiday.start in it } }

		val result = (untis + legal).sortedBy { it.start }
		memory[user.id] = Triple(now, state?.code, result)
		result
	}

	private suspend fun restHolidays(user: User): List<NamedHoliday> {
		val file = File(cacheDir, "holidays_rest/${user.id}.v2.json").apply { parentFile?.mkdirs() }
		val serializer = ListSerializer(NamedHoliday.serializer())
		val cached = file.takeIf { it.exists() }?.let { runCatching { json.decodeFromString(serializer, it.readText()) }.getOrNull() }

		if (cached != null && System.currentTimeMillis() - file.lastModified() < REST_MAX_AGE_MS) return cached

		return try {
			val body = restSessionManager.request(user) { client, _ -> client.getAppData() }.body
			val parsed = parseAppDataHolidaysNamed(body)
			if (parsed.isNotEmpty()) file.writeText(json.encodeToString(serializer, parsed))
			parsed.ifEmpty { cached.orEmpty() }
		} catch (e: Exception) {
			Log.w(TAG, "Ferien konnten nicht geladen werden", e)
			cached.orEmpty()
		}
	}
}

/** Ferien plus die Info, ob der Name der volle Name (longName) ist oder nur der Kurzname */
@kotlinx.serialization.Serializable
data class NamedHoliday(val holiday: SchoolHoliday, val isLongName: Boolean)
