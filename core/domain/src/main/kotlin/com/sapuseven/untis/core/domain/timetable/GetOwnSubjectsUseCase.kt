package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Die eigenen Fächer aus dem Stundenplan der letzten und nächsten Wochen (MEGA Untis).
 * Vertretungsfächer anderer Klassen gehören nicht dazu.
 *
 * Mit [ElementType.TEACHER] statt der Fächer die eigenen Lehrkräfte (ohne Vertretungen).
 */
class GetOwnSubjectsUseCase @Inject constructor(
	private val getTimetable: GetTimetableUseCase,
) {
	suspend operator fun invoke(user: User, type: ElementType = ElementType.SUBJECT): List<Element> = runCatching {
		val element = user.element ?: return@runCatching emptyList()
		suspend fun load(page: Int, from: FromCache) = runCatching {
			withTimeoutOrNull(20_000) { getTimetable(user, element, page, from).firstOrNull() }?.periods
		}.getOrNull().orEmpty()

		var periods = (-4..4).flatMap { load(it, FromCache.IF_HAVE) }
		if (periods.isEmpty()) {
			periods = (0..1).flatMap { load(it, FromCache.CACHED_THEN_LOAD) }
		}
		val regular = periods.filterNot { it.isIrregular() || it.isCancelled() }
		val source = regular.ifEmpty { periods }
		source.flatMap { period -> period.elements.filter { it.type == type && !it.replaced } }
			.distinctBy { if (type == ElementType.SUBJECT) it.shortName else it.id.toString() }
	}.getOrDefault(emptyList())
}
