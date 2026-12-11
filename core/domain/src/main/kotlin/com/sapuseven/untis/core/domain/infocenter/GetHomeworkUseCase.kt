package com.sapuseven.untis.core.domain.infocenter

import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Exam
import com.sapuseven.untis.core.model.timetable.Homework
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.isCompleted
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import javax.inject.Inject


class GetHomeworkUseCase @Inject constructor(
	private val infoCenterRepository: InfoCenterRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase,
	private val completion: HomeworkCompletionRepository,
	private val clock: Clock = Clock.System,
	private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
	/**
	 * @param includeOwnCompletion eigene Haken einmischen. Dann endet der Ablauf nie (er folgt den Haken) –
	 * für einmaliges Laden im Hintergrund daher `false` übergeben.
	 */
	suspend operator fun invoke(user: User, includeOwnCompletion: Boolean = true): Flow<Result<List<Homework>>> = getCurrentSchoolYear(user).let { currentSchoolYear ->
		val today = clock.todayIn(zone)

		infoCenterRepository.getHomework(
			user,
			InfoCenterRepository.EventsParams(
				user.element?.id ?: 0,
				user.element?.type ?: ElementType.STUDENT,
				today,
				currentSchoolYear?.endDate ?: today,
			)
		).let { server ->
			// MEGA Untis: selbst abgehakte Hausaufgaben übernehmen (ändert sich sofort beim Abhaken)
			if (!includeOwnCompletion) server
			else server.combine(completion.observe(user.id)) { list, own ->
				list.map { it.copy(completed = own.isCompleted(it.id, it.completed)) }
			}
		}
			.map(Result.Companion::success)
			.catch { emit(Result.failure(it)) }
	}
}
