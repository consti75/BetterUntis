package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.api.mobile.client.jsonrpc.TimetableJsonrpcApi
import com.sapuseven.untis.core.api.mobile.exception.UntisApiException
import com.sapuseven.untis.core.api.mobile.model.response.PeriodDataResult
import com.sapuseven.untis.core.api.mobile.model.response.TimetableResult
import com.sapuseven.untis.core.api.mobile.model.response.UntisErrorCode
import com.sapuseven.untis.core.api.rest.model.TimetableEntriesResponse
import com.sapuseven.untis.core.data.cache.DiskCache
import com.sapuseven.untis.core.data.mapper.RestTimetableMapper
import com.sapuseven.untis.core.data.service.RestSessionManager
import com.sapuseven.untis.core.data.service.UntisRestException
import com.sapuseven.untis.core.data.mapper.CalendarEntryDetailParser
import com.sapuseven.untis.core.model.timetable.LessonDetails
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.sapuseven.untis.core.model.timetable.ElementType
import kotlinx.serialization.builtins.serializer
import com.sapuseven.untis.core.data.mapper.toData
import com.sapuseven.untis.core.data.mapper.toDomain
import com.sapuseven.untis.core.database.dao.UserDao
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodDetails
import com.sapuseven.untis.core.model.timetable.Timetable
import com.sapuseven.untis.core.model.user.User
import crocodile8.universal_cache.CachedSource
import crocodile8.universal_cache.time.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.serialization.serializer
import java.io.File
import javax.inject.Inject
import javax.inject.Named

class UntisTimetableRepository @Inject constructor(
	@Named("cacheDir") private val cacheDir: File,
	private val api: TimetableJsonrpcApi,
	private val timeProvider: TimeProvider,
	private val userDao: UserDao,
	private val elementRepository: ElementRepository,
	private val restSessionManager: RestSessionManager,
) : TimetableRepository {
	override fun getTimetable(
		user: User,
		params: TimetableRepository.TimetableParams,
		fromCache: FromCache,
		maxAge: Long?,
	): Flow<Timetable> {
		return if (isOwnStudentTimetable(user, params))
			getRestTimetable(user, params, fromCache, maxAge)
		else
			getLegacyTimetable(user, params, fromCache, maxAge)
	}

	/**
	 * Der eigene Schüler-Stundenplan wird über die neue REST-API geladen,
	 * weil die alte Mobile-API viele Status-Informationen nicht (mehr) liefert.
	 */
	private fun isOwnStudentTimetable(user: User, params: TimetableRepository.TimetableParams): Boolean =
		!user.isAnonymous &&
				params.elementType == ElementType.STUDENT &&
				user.element?.type == ElementType.STUDENT &&
				user.element?.id == params.elementId

	/**
	 * Lädt den Stundenplan über die REST-API. Die Rohantwort (JSON) wird auf dem Gerät gespeichert,
	 * damit der zuletzt geladene Plan auch offline angezeigt werden kann.
	 */
	private fun getRestTimetable(
		user: User,
		params: TimetableRepository.TimetableParams,
		fromCache: FromCache,
		maxAge: Long?,
	): Flow<Timetable> {
		return CachedSource<TimetableRepository.TimetableParams, String>(
			source = { p ->
				restSessionManager.request(user) { client, headers ->
					client.getTimetableEntries(
						start = p.startDate.toString(),
						end = p.endDate.toString(),
						resourceId = p.elementId,
						headers = headers,
					)
				}.body
			},
			cache = DiskCache(File(cacheDir, "timetable_rest"), String.serializer()),
			timeProvider = timeProvider
		).getRaw(
			params = params,
			fromCache = fromCache.toData(),
			maxAge = maxAge,
			additionalKey = user.id
		).map { result ->
			val response = TimetableEntriesResponse.parse(result.value)
			Timetable(
				startDate = params.startDate,
				endDate = params.endDate,
				timestamp = result.originTimeStamp?.let(Instant::fromEpochMilliseconds) ?: Clock.System.now(),
				periods = RestTimetableMapper.toPeriods(response, elementRepository.getAllElements()),
			)
		}
	}

	private fun getLegacyTimetable(
		user: User,
		params: TimetableRepository.TimetableParams,
		fromCache: FromCache,
		maxAge: Long?,
	): Flow<Timetable> {
		return CachedSource<TimetableRepository.TimetableParams, TimetableResult>(
			source = { params ->
				api.getTimetable(
					id = params.elementId,
					type = params.elementType.toData(),
					startDate = params.startDate,
					endDate = params.endDate,
					masterDataTimestamp = 0L,//TODO user.masterData.timestamp,
					apiUrl = user.school.api.jsonRpc,
					user = user.credentials?.user,
					key = user.credentials?.key
				)
			},
			cache = DiskCache(File(cacheDir, "timetable"), serializer()),
			timeProvider = timeProvider
		).getRaw(
			params = params,
			fromCache = fromCache.toData(),
			maxAge = maxAge,
			additionalKey = user.id
		).map { result ->
			if (!result.fromCache) {
				userDao.upsertMasterData(user.id, result.value.masterData)
			}
			val allElements = elementRepository.getAllElements().associateBy { ElementKey(it.id, it.type) }
			result.value.timetable.toDomain(allElements).copy(
				timestamp = result.originTimeStamp?.let(Instant::fromEpochMilliseconds) ?: Clock.System.now()
			)
		}
	}

	override fun isAccessDenied(error: Throwable): Boolean =
		generateSequence(error) { it.cause }.take(5)
			.any { (it as? UntisApiException)?.error?.code in ACCESS_DENIED_CODES }

	private companion object {
		/** Antworten des Servers, wenn das Konto diesen Stundenplan nicht sehen darf */
		val ACCESS_DENIED_CODES = setOf(
			UntisErrorCode.NO_RIGHT,
			UntisErrorCode.LOCKED_ACCESS,
			UntisErrorCode.INVALID_TIME_TABLE_TYPE,
			UntisErrorCode.INVALID_ELEMENT_ID,
		)
	}

	override suspend fun getPeriodData(user: User, periods: Set<Period>): Result<Map<Long, PeriodDetails>> {
		return runCatching {
			CachedSource<Set<Period>, PeriodDataResult>(
				source = { params ->
					api.getPeriodData(
						periodIds = params.map { it.id }.toSet(),
						apiUrl = user.school.api.jsonRpc,
						user = user.credentials?.user,
						key = user.credentials?.key
					)
				},
				cache = DiskCache(File(cacheDir, "periodData"), serializer()),
				timeProvider = timeProvider
			)
				.get(periods, FromCache.IF_FAILED.toData(), additionalKey = user.id)
				.map { result ->
					// TODO block is untested
					val allElements = elementRepository.getAllElements().associateBy { ElementKey(it.id, it.type) }
					val students = user.element?.let { mapOf(it.id to it) } ?: emptyMap()
					result.dataByTTId.mapValues { it.value.toDomain(allElements, students) }
				}
				.last()
		}
	}

	/**
	 * Lehrstoff + Hausaufgaben einer Stunde (MEGA Untis).
	 *
	 * 1. Wie die WebUntis-Webseite: REST calendar-entry/detail (v2, sonst v1)
	 * 2. Zusätzlich die Mobile-API (getPeriodData) – manche Schulen liefern nur dort etwas
	 * Beides wird zusammengeführt; nur wenn beides scheitert, gibt es einen Fehler.
	 */
	override suspend fun getLessonDetails(user: User, period: Period): Result<LessonDetails> = coroutineScope {
		val rest = async { runCatching { loadRestLessonDetails(user, period) } }
		val mobile = async {
			getPeriodData(user, setOf(period)).map { it[period.id] }
		}
		val restResult = rest.await()
		val mobileResult = mobile.await()
		val restDetails = restResult.getOrNull()
		val mobileDetails = mobileResult.getOrNull()

		if (restDetails == null && mobileDetails == null)
			return@coroutineScope Result.failure(restResult.exceptionOrNull() ?: mobileResult.exceptionOrNull() ?: Exception())

		val homeworks = (restDetails?.homeworks.orEmpty() + mobileDetails?.homeworks.orEmpty())
			.distinctBy { it.id }
		Result.success(
			LessonDetails(
				topic = restDetails?.topic ?: mobileDetails?.topic,
				notes = restDetails?.notes,
				homeworks = homeworks,
			)
		)
	}

	private suspend fun loadRestLessonDetails(user: User, period: Period): LessonDetails? {
		val element = user.element?.takeIf { it.type == ElementType.STUDENT && !user.isAnonymous } ?: return null
		val params = mapOf(
			"elementId" to element.id.toString(),
			"elementType" to "5",
			"startDateTime" to restDateTime(period.startDateTime),
			"endDateTime" to restDateTime(period.endDateTime),
			"homeworkOption" to "DUE",
		)
		var last: UntisRestException? = null
		for (version in listOf("v2", "v1")) {
			try {
				val body = restSessionManager.request(user) { client, headers ->
					client.get(listOf("view", version, "calendar-entry", "detail"), params, headers)
				}.body
				return CalendarEntryDetailParser.parse(
					body = body,
					periodId = period.id,
					start = period.startDateTime,
					end = period.endDateTime,
					subjectShortNames = period.elements.filter { it.type == ElementType.SUBJECT }.map { it.shortName }.toSet(),
				)
			} catch (e: UntisRestException) {
				last = e
				if (e.status != 404 && e.status != 405) throw e
			}
		}
		throw last ?: UntisRestException("calendar-entry/detail nicht verfügbar")
	}

	/** z. B. 2026-12-01T08:00:00 (lokale Zeit, ohne Zeitzone – wie die Webseite) */
	private fun restDateTime(dt: kotlinx.datetime.LocalDateTime): String =
		String.format(java.util.Locale.ROOT, "%sT%02d:%02d:00", dt.date, dt.hour, dt.minute)

	override suspend fun postLessonTopic(user: User, periodId: Long, lessonTopic: String): Result<Boolean> {
		return runCatching {
			api.postLessonTopic(
				periodId = periodId,
				lessonTopic = lessonTopic,
				apiUrl = user.school.api.jsonRpc,
				user = user.credentials?.user,
				key = user.credentials?.key
			)
		}
	}

	override suspend fun postAbsence(
		user: User,
		periodId: Long,
		studentId: Long,
		startTime: LocalTime,
		endTime: LocalTime
	): Result<List<Absence>> {
		// TODO block is untested
		val allElements = elementRepository.getAllElements().associateBy { ElementKey(it.id, it.type) }
		val students = user.element?.let { mapOf(it.id to it) } ?: emptyMap()
		return runCatching {
			api.postAbsence(
				periodId = periodId,
				studentId = studentId,
				startTime = startTime,
				endTime = endTime,
				apiUrl = user.school.api.jsonRpc,
				user = user.credentials?.user,
				key = user.credentials?.key
			).map { it.toDomain(allElements, students) }
		}
	}

	override suspend fun deleteAbsence(user: User,absenceId: Long): Result<Boolean> {
		return runCatching {
			api.deleteAbsence(
				absenceId = absenceId,
				apiUrl = user.school.api.jsonRpc,
				user = user.credentials?.user,
				key = user.credentials?.key
			)
		}
	}

	override suspend fun postAbsencesChecked(user: User,periodIds: Set<Long>): Result<Unit> {
		return runCatching {
			api.postAbsencesChecked(
				periodIds = periodIds,
				apiUrl = user.school.api.jsonRpc,
				user = user.credentials?.user,
				key = user.credentials?.key
			)
		}
	}
}
