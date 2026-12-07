package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.isCompleted
import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Homework
import com.sapuseven.untis.core.model.timetable.LessonDetails
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import javax.inject.Inject

/**
 * Lehrstoff, Notiz und Hausaufgaben einer oder mehrerer Stunden (MEGA Untis).
 * Wird von den Stunden-Details am Handy und von der Uhr benutzt.
 *
 * Quellen: WebUntis (REST + Mobile-API) und die Hausaufgaben-Liste (passend nach Fach und Datum).
 * Es bleiben nur Hausaufgaben, die in dieser Stunde aufgegeben wurden oder fällig sind.
 * Selbst gesetzte Haken werden übernommen.
 */
class GetLessonDetailsUseCase @Inject constructor(
	private val timetableRepository: TimetableRepository,
	private val infoCenterRepository: InfoCenterRepository,
	private val completion: HomeworkCompletionRepository,
) {
	private companion object {
		const val HOMEWORK_RANGE_DAYS = 31
	}

	/** Ergebnis je Stunden-ID; `null` = konnte nicht geladen werden */
	suspend operator fun invoke(user: User, periods: List<Period>): Map<Long, LessonDetails?> = coroutineScope {
		if (periods.isEmpty()) return@coroutineScope emptyMap()
		val homeworkList = async { loadHomework(user, periods) }
		periods.map { period ->
			async { period.id to load(user, period, homeworkList.await()) }
		}.awaitAll().toMap()
	}

	suspend operator fun invoke(user: User, period: Period): LessonDetails? = invoke(user, listOf(period))[period.id]

	private suspend fun load(user: User, period: Period, homeworkList: List<Homework>): LessonDetails? {
		val result = timetableRepository.getLessonDetails(user, period)
		val fromList = homeworkList
			.filter { it.matches(period) }
			.map { LessonHomework(it.id, it.text, it.remark, it.startDate, it.endDate, it.completed) }
		val own = runCatching { completion.observe(user.id).first() }.getOrDefault(emptyMap())
		fun List<LessonHomework>.finish() = onlyFor(period).map { it.copy(completed = own.isCompleted(it.id, it.completed)) }

		return result.fold(
			onSuccess = { details -> details.copy(homeworks = merge(details.homeworks, fromList).finish()) },
			onFailure = { if (fromList.isNotEmpty()) LessonDetails(homeworks = fromList.finish()) else null }
		)
	}

	private suspend fun loadHomework(user: User, periods: List<Period>): List<Homework> {
		val element = user.element ?: return emptyList()
		val dates = periods.map { it.startDateTime.date }
		return runCatching {
			withTimeoutOrNull(15_000) {
				infoCenterRepository.getHomework(
					user,
					InfoCenterRepository.EventsParams(
						element.id,
						element.type,
						dates.min().minus(HOMEWORK_RANGE_DAYS, DateTimeUnit.DAY),
						dates.max().plus(HOMEWORK_RANGE_DAYS, DateTimeUnit.DAY),
					)
				).first()
			}
		}.getOrNull().orEmpty()
	}

	private fun Homework.matches(period: Period): Boolean {
		val date = period.startDateTime.date
		if (startDate != date && endDate != date) return false
		val subject = subject ?: return false
		return period.elements.any {
			it.type == ElementType.SUBJECT && (it.id == subject.id || it.shortName == subject.shortName)
		}
	}

	/** Untis liefert teils alle Hausaufgaben der ganzen Kurs-Reihe mit */
	private fun List<LessonHomework>.onlyFor(period: Period): List<LessonHomework> {
		val date = period.startDateTime.date
		return filter { it.due == date || it.assigned == date || (it.due == null && it.assigned == null) }
	}

	private fun merge(a: List<LessonHomework>, b: List<LessonHomework>): List<LessonHomework> =
		(a + b).distinctBy { it.id }.distinctBy { it.text.trim() to it.due }
}
