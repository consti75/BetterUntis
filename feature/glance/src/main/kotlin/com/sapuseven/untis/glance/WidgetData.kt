package com.sapuseven.untis.glance

import android.content.Context
import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearPayload
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Daten eines Profils für die Startbildschirm-Widgets (MEGA Untis).
 * Die App bereitet sie fertig auf (gleiche Farben und Status wie im Stundenplan) und legt sie als
 * Datei ab; die Widgets lesen nur noch diese Datei – so bleiben sie schnell und brauchen kein Internet.
 */
@Serializable
data class WidgetData(
	val userId: Long,
	val generatedAt: Long,
	val timetable: WearPayload? = null,
	val messages: List<WidgetMessage>? = null,
	/** true = Laden ist fehlgeschlagen, angezeigt werden ältere Daten */
	val stale: Boolean = false,
)

@Serializable
data class WidgetMessage(val subject: String, val body: String)

object WidgetDataStore {
	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

	private fun dir(context: Context) = File(context.filesDir, "widgets").apply { mkdirs() }

	private fun file(context: Context, userId: Long) = File(dir(context), "$userId.json")

	fun read(context: Context, userId: Long): WidgetData? = runCatching {
		json.decodeFromString(WidgetData.serializer(), file(context, userId).readText())
	}.getOrNull()

	fun write(context: Context, data: WidgetData) {
		runCatching {
			val target = file(context, data.userId)
			val tmp = File(target.parentFile, "${target.name}.tmp")
			tmp.writeText(json.encodeToString(WidgetData.serializer(), data))
			if (!tmp.renameTo(target)) {
				target.writeText(tmp.readText())
				tmp.delete()
			}
		}
	}

	/** Daten von Profilen löschen, für die es kein Widget mehr gibt */
	fun retainOnly(context: Context, userIds: Set<Long>) {
		dir(context).listFiles()?.forEach { file ->
			val id = file.nameWithoutExtension.toLongOrNull()
			if (id != null && id !in userIds) file.delete()
		}
	}
}

/** Was das Stundenplan-Widget gerade zeigt */
data class WidgetDay(
	val date: LocalDate,
	val isToday: Boolean,
	val holiday: String?,
	val lessons: List<WidgetLesson>,
)

data class WidgetLesson(val lesson: WearLesson, val isCurrent: Boolean)

object WidgetDaySelector {
	/**
	 * Heute: nur die Stunden, die noch nicht vorbei sind. Ist heute nichts mehr, der nächste Tag mit
	 * Unterricht (oder freier Tag mit Namen, z. B. Ferien).
	 */
	fun select(payload: WearPayload, now: LocalDateTime): WidgetDay? {
		val today = now.date
		val days = payload.days.mapNotNull { day -> runCatching { LocalDate.parse(day.date) to day }.getOrNull() }
			.sortedBy { it.first }

		days.firstOrNull { it.first == today }?.let { (date, day) ->
			val remaining = day.lessons.filter { parseTime(it.end)?.let { end -> end > now.time } ?: true }
			if (day.holiday != null && day.lessons.isEmpty()) return WidgetDay(date, true, day.holiday, emptyList())
			if (remaining.isNotEmpty()) return WidgetDay(date, true, day.holiday, remaining.map { it.toWidget(now.time) })
		}

		return days.firstOrNull { (date, day) -> date > today && (day.lessons.isNotEmpty() || day.holiday != null) }
			?.let { (date, day) -> WidgetDay(date, false, day.holiday, day.lessons.map { WidgetLesson(it, false) }) }
	}

	private fun WearLesson.toWidget(now: LocalTime): WidgetLesson {
		val start = parseTime(start)
		val end = parseTime(end)
		return WidgetLesson(this, start != null && end != null && now >= start && now < end)
	}

	private fun parseTime(text: String): LocalTime? = runCatching { LocalTime.parse(text) }.getOrNull()

	/** Freie Tage der Woche (für die Anzeige „Ferien“ ohne Stunden) */
	fun WearDay.isFree() = holiday != null && lessons.isEmpty()
}
