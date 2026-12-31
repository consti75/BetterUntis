package com.sapuseven.untis.feature.timetable.mega

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.feature.timetable.weekview.EventStyle
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/*
 * MEGA Untis: Die Kästchen „Jetzt“ und „Nächste“ sollen beim Öffnen der App sofort da sein, auch bevor der
 * Stundenplan geladen ist. Dafür liegen die nächsten Stunden klein im Zwischenspeicher der App (nur auf dem Handy).
 */

@Serializable
data class RememberedLesson(
	val id: Long,
	val title: String,
	val top: String,
	val bottom: String,
	val start: String,
	val end: String,
	val color: Int,
)

@Serializable
data class RememberedGlance(val userId: Long, val lessons: List<RememberedLesson>) {
	/** Kästchen aus den gemerkten Stunden; vergangene fallen von selbst weg */
	fun glanceAt(now: LocalDateTime): LessonGlance? = lessonGlance(
		lessons.map {
			LessonGlanceItem(
				WeekViewEvent(
					id = it.id,
					title = it.title,
					top = it.top,
					bottom = it.bottom,
					eventStyle = EventStyle.Custom(Color(it.color)),
					start = LocalDateTime.parse(it.start),
					end = LocalDateTime.parse(it.end),
				),
				page = 0
			)
		}.filter { it.event.end > now },
		now
	)
}

internal object GlanceMemory {
	private const val FILE = "mega_glance.json"
	private const val MAX_LESSONS = 12
	private val json = Json { ignoreUnknownKeys = true }

	private fun file(context: Context) = File(context.cacheDir, FILE)

	/** Winzige Datei – darf direkt beim ersten Bild gelesen werden */
	fun read(context: Context): RememberedGlance? = runCatching {
		file(context).takeIf { it.exists() }?.let { json.decodeFromString<RememberedGlance>(it.readText()) }
			// kaputte Uhrzeiten gleich hier bemerken
			?.also { saved -> saved.lessons.forEach { LocalDateTime.parse(it.start); LocalDateTime.parse(it.end) } }
	}.getOrNull()

	fun write(context: Context, glance: RememberedGlance?) {
		runCatching {
			val file = file(context)
			if (glance == null || glance.lessons.isEmpty()) file.delete()
			else file.writeText(json.encodeToString(glance))
		}
	}

	fun of(userId: Long, pages: Map<Int, List<WeekViewEvent<Period>>>, now: LocalDateTime, scheme: ColorScheme) = RememberedGlance(
		userId,
		pages.values.flatten()
			.filter { it.data != null && !it.cancelled && it.end > now }
			.sortedBy { it.start }
			.take(MAX_LESSONS)
			.map {
				RememberedLesson(
					id = it.id,
					title = glanceTitle(it),
					top = it.top.toString(),
					bottom = it.bottom.toString(),
					start = it.start.toString(),
					end = it.end.toString(),
					color = it.eventStyle.colorIn(scheme).toArgb(),
				)
			}
	)
}

/** So viele Wochen ab heute müssen geladen sein, damit „keine Stunde mehr“ sicher ist */
internal const val GLANCE_WEEKS = 3

/**
 * Was die Kästchen zeigen: das Geladene, sobald dafür alle Wochen bis zur nächsten Stunde da sind,
 * bis dahin das Gemerkte.
 */
internal fun chooseGlance(live: LessonGlance?, loadedPages: Set<Int>, remembered: LessonGlance?): LessonGlance? {
	fun loadedUntil(page: Int) = (0..page).all { it in loadedPages }
	val certain = live?.next?.let { loadedUntil(it.page) } ?: loadedUntil(GLANCE_WEEKS)
	return if (certain) live else remembered ?: live
}
