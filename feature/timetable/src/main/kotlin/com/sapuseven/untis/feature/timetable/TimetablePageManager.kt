package com.sapuseven.untis.feature.timetable

import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.util.Log
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.timetable.mapper.TimetableMapper
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Instant

class TimetablePageManager(
	private val getTimetable: GetTimetableUseCase,
	private val timetableMapper: TimetableMapper,
	private val user: User,
) {
	val pagerState = MutableStateFlow(
		PagerState(
			events = emptyMap(),
			lastRefresh = emptyMap(),
			isLoading = true,
			error = null
		)
	)

	private suspend fun loadPage(page: Int, element: Element, fromCache: FromCache) {
		getTimetable(user, element, page, fromCache)
			.catch { e ->
				val message = "Error"//if (throwable is UntisApiException) "API error" else "other error"
				pagerState.update { it.copy(error = message) }
				Log.e("TimetablePageManager", "Page load failed", e)
				// TODO: Show in UI
			}
			.collect { timetable ->
				val events = timetable.periods.map {
					timetableMapper.mapPeriodToWeekViewEvent(it, element.type)
				}

				pagerState.update {
					it.copy(
						lastRefresh = it.lastRefresh + (page to timetable.timestamp),
						events = it.events + (page to events),
					)
				}
			}
	}

	suspend fun loadPage(page: Int, element: Element, skipCache: Boolean = false) {
		pagerState.update { it.copy(isLoading = true, error = null) }

		loadPage(page, element, if (skipCache) FromCache.NEVER else FromCache.CACHED_THEN_LOAD)

		pagerState.update { it.copy(isLoading = false) }
	}

	/** Wochen, die in dieser Sitzung schon richtig geladen (nicht nur aus dem Speicher gezeigt) wurden */
	private val refreshed = java.util.Collections.synchronizedSet(mutableSetOf<Int>())

	/** Wochen, die gerade geladen werden (damit schnelles Wischen nichts doppelt lädt) */
	private val inFlight = java.util.Collections.synchronizedSet(mutableSetOf<Int>())

	/**
	 * MEGA Untis: aktuelle Woche zuerst, danach im Hintergrund [radius] Wochen vor und zurück –
	 * die nächsten zuerst. Schon geladene Wochen bleiben im Zwischenspeicher und werden beim
	 * Wischen nicht erneut geladen (Aktualisieren per Herunterziehen geht weiterhin).
	 */
	suspend fun preloadPages(page: Int, element: Element, radius: Int = PRELOAD_RADIUS) {
		suspend fun loadOnce(target: Int) {
			if (target in refreshed || !inFlight.add(target)) return
			try {
				loadPage(target, element, FromCache.CACHED_THEN_LOAD)
				if (target in pagerState.value.events.keys) refreshed.add(target)
			} finally {
				inFlight.remove(target)
			}
		}

		coroutineScope {
			// Gespeicherte Wochen sofort zeigen, ohne auf das Internet zu warten
			launch { showCached((page..page + radius).toList(), element) }

			// Nur für die sichtbare Woche den Lade-Balken zeigen
			if (page !in refreshed) {
				pagerState.update { it.copy(isLoading = true, error = null) }
				loadOnce(page)
				pagerState.update { it.copy(isLoading = false) }
			}

			for (distance in 1..radius) {
				listOf(page + distance, page - distance)
					.map { target -> async { loadOnce(target) } }
					.awaitAll()
			}
		}
	}

	/** Zeigt [pages] so, wie sie zuletzt auf dem Handy gespeichert wurden (alle auf einmal, damit nichts mehrfach neu aufbaut) */
	private suspend fun showCached(pages: List<Int>, element: Element) {
		val missing = pages.filter { it !in pagerState.value.events.keys }
		if (missing.isEmpty()) return
		val cached = withContext(Dispatchers.Default) {
			missing.map { page ->
				async {
					getTimetable(user, element, page, FromCache.ONLY)
						.catch { } // noch nie geladen
						.firstOrNull()
						?.let { timetable -> page to (timetable.timestamp to timetable.periods.map { timetableMapper.mapPeriodToWeekViewEvent(it, element.type) }) }
				}
			}.awaitAll().filterNotNull()
		}
		pagerState.update { state ->
			// inzwischen frisch geladene Wochen nicht überschreiben
			val new = cached.filter { (page, _) -> page !in state.events.keys }
			state.copy(
				lastRefresh = state.lastRefresh + new.map { (page, value) -> page to value.first },
				events = state.events + new.map { (page, value) -> page to value.second },
			)
		}
	}

	companion object {
		/** So viele Wochen vor und zurück werden im Voraus geladen */
		const val PRELOAD_RADIUS = 3
	}

	data class PagerState(
		val events: Map<Int, List<WeekViewEvent<Period>>> = emptyMap(),
		val lastRefresh: Map<Int, Instant> = emptyMap(),
		val isLoading: Boolean = false,
		val error: String? = null
	)
}
