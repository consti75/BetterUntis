package com.sapuseven.untis.core.domain.timetable

import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.ElementRepository
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Lohnt es sich, den Stundenplan einer Lehrkraft, einer Klasse oder eines Raums zu öffnen? */
enum class TimetableAccess {
	/** Zugriff vorhanden (oder gerade nicht feststellbar) – einfach öffnen */
	OPEN,

	/** Die Schule hat diesen Stundenplan für das Konto nicht freigegeben */
	LOCKED,

	/** Laut Schule freigegeben, aber es kommen keine Stunden an */
	EMPTY,
}

/**
 * MEGA Untis: prüft vor dem Öffnen aus den Stunden-Details, ob der Stundenplan überhaupt etwas zeigt.
 *
 * Zuerst zählt die Freigabe aus den Stammdaten der Schule. Manche Schulen melden dort „erlaubt“ und
 * liefern trotzdem nichts – deshalb wird zusätzlich die Woche der Stunde geladen: Dort müsste
 * mindestens diese eine Stunde stehen. Ist sie leer, ist der Plan in Wirklichkeit gesperrt.
 */
class CheckTimetableAccessUseCase @Inject constructor(
	private val elementRepository: ElementRepository,
	private val timetableRepository: TimetableRepository,
	private val weekLogicService: WeekLogicService,
	private val getTimetable: GetTimetableUseCase,
) {
	private companion object {
		/** Länger soll niemand auf das Öffnen warten */
		const val TIMEOUT_MILLIS = 3_000L
	}

	/** @param page Woche, in der die angetippte Stunde liegt */
	suspend operator fun invoke(user: User, element: Element, page: Int): TimetableAccess {
		// der eigene Stundenplan ist immer erlaubt
		if (user.element?.let { it.id == element.id && it.type == element.type } == true) return TimetableAccess.OPEN

		val known = elementRepository.getElement(ElementKey(element.id, element.type)) ?: element
		if (!known.timetableAllowed) {
			// Schon einmal geladen und es standen Stunden darin? Dann stimmt die Angabe der Schule nicht.
			return if (hasStoredLessons(user, known, page)) TimetableAccess.OPEN else TimetableAccess.LOCKED
		}

		val timetable = try {
			withTimeoutOrNull(TIMEOUT_MILLIS) { getTimetable(user, known, page, FromCache.IF_HAVE).firstOrNull() }
		} catch (e: CancellationException) {
			throw e
		} catch (e: Throwable) {
			// z. B. offline: wie bisher öffnen, dort steht dann die Fehlermeldung
			return if (timetableRepository.isAccessDenied(e)) TimetableAccess.LOCKED else TimetableAccess.OPEN
		} ?: return TimetableAccess.OPEN

		return if (timetable.periods.isEmpty()) TimetableAccess.EMPTY else TimetableAccess.OPEN
	}

	private suspend fun hasStoredLessons(user: User, element: Element, page: Int): Boolean {
		val (start, end) = weekLogicService.dateRangeForPageIndex(page)
		return try {
			timetableRepository.getTimetable(
				user,
				TimetableRepository.TimetableParams(element.id, element.type, start, end),
				FromCache.ONLY
			).firstOrNull()?.periods.orEmpty().isNotEmpty()
		} catch (e: CancellationException) {
			throw e
		} catch (_: Throwable) {
			false
		}
	}
}
