package com.sapuseven.untis.core.domain.infocenter

import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import javax.inject.Inject

/**
 * Alle Fehlzeiten des aktuellen Schuljahres – entschuldigte und nicht entschuldigte,
 * neueste zuerst (MEGA Untis).
 */
class GetSchoolYearAbsencesUseCase @Inject constructor(
	private val infoCenterRepository: InfoCenterRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase,
	private val clock: Clock = Clock.System,
	private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
	operator fun invoke(user: User): Flow<Result<List<Absence>>> = flow {
		val today = clock.todayIn(zone)
		val schoolYear = runCatching { getCurrentSchoolYear(user) }.getOrNull()
		val start = schoolYear?.startDate ?: today.minus(1, DateTimeUnit.YEAR)
		val end = schoolYear?.endDate ?: today

		emitAll(
			infoCenterRepository
				.getAbsences(user, InfoCenterRepository.AbsencesParams(start, end, includeExcused = true, includeUnExcused = true))
				.map { list -> Result.success(list.sortedByDescending { it.startDateTime }) }
		)
	}.catch { emit(Result.failure(it)) }
}
