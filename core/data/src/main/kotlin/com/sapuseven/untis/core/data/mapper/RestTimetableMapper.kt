package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.rest.model.GridEntry
import com.sapuseven.untis.core.api.rest.model.PositionElement
import com.sapuseven.untis.core.api.rest.model.TimetableEntriesResponse
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.InfoTextType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.PeriodInfoText
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlinx.datetime.LocalDateTime

/**
 * Übersetzt die Antwort der neuen REST-API (timetable/entries) in das Datenmodell der App.
 *
 * Zuordnung der Status (siehe auch [toStates]):
 *  - status CANCELLED                         → Ausfall (rot, durchgestrichen)
 *  - type EXAM                                → Prüfung (orange)
 *  - Lehrkraft entfernt, aber keine neue      → Lehrkraft fehlt (grün)
 *  - status CHANGED / ADDITIONAL              → Vertretung, Raumänderung, Zusatzstunde (lila)
 */
internal object RestTimetableMapper {
	private const val DEFAULT_BACK_COLOR = "#bfc8cf"
	private const val DEFAULT_FORE_COLOR = "#000000"

	/**
	 * @param knownElements bekannte Elemente aus den Stammdaten, um IDs und Farben zuzuordnen
	 */
	fun toPeriods(response: TimetableEntriesResponse, knownElements: Collection<Element>): List<Period> {
		val lookup = knownElements.associateBy { it.type to it.shortName }
		return response.days.flatMap { day -> day.gridEntries + day.dayEntries }
			.mapNotNull { entry -> runCatching { entry.toPeriod(lookup) }.getOrNull() }
	}

	private fun GridEntry.toPeriod(lookup: Map<Pair<ElementType, String>, Element>): Period {
		val elements = allPositions.flatMap { position ->
			listOfNotNull(
				position.current?.toElement(lookup, replaced = false),
				position.removed?.toElement(lookup, replaced = true),
			)
		}
		val id = ids.firstOrNull() ?: (duration.start + elements.joinToString { it.shortName }).hashCode().toLong()
		val backColor = color?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("#")) it else "#$it" } ?: DEFAULT_BACK_COLOR

		return Period(
			id = id,
			lessonId = id,
			startDateTime = LocalDateTime.parse(duration.start),
			endDateTime = LocalDateTime.parse(duration.end),
			foreColor = DEFAULT_FORE_COLOR,
			backColor = backColor,
			innerForeColor = DEFAULT_FORE_COLOR,
			innerBackColor = backColor,
			infoTexts = toInfoTexts(),
			elements = elements,
			states = toStates(),
		)
	}

	fun GridEntry.toStates(): List<PeriodState> = buildList {
		val status = status?.uppercase()
		val type = type?.uppercase()

		if (status == "CANCELLED") add(PeriodState.CANCELLED)
		if (type == "EXAM") add(PeriodState.EXAM)

		// Lehrkraft fehlt: eine Lehrkraft wurde entfernt und keine neue eingetragen
		val teacherPositions = allPositions.filter {
			(it.current?.type ?: it.removed?.type).equals("TEACHER", ignoreCase = true)
		}
		val teacherRemovedWithoutSubstitute = teacherPositions.isNotEmpty() &&
				teacherPositions.any { it.removed != null && it.current == null } &&
				teacherPositions.none { it.current?.let { c -> !c.isRemoved() } == true }
		val detailSaysAbsent = statusDetail?.contains("ABSENT", ignoreCase = true) == true ||
				teacherPositions.any { it.current?.status.equals("ABSENT", ignoreCase = true) }
		if (status != "CANCELLED" && (teacherRemovedWithoutSubstitute || detailSaysAbsent)) {
			add(PeriodState.TEACHER_ABSENT)
		}

		if (status == "CHANGED" || status == "ADDITIONAL") add(PeriodState.IRREGULAR)
	}

	private fun PositionElement.isRemoved() = status.equals("REMOVED", ignoreCase = true)

	private fun GridEntry.toInfoTexts(): List<PeriodInfoText> {
		val result = mutableListOf<PeriodInfoText>()
		fun addText(type: InfoTextType, text: String?) {
			val t = text?.trim()
			if (!t.isNullOrEmpty() && result.none { it.text == t }) result += PeriodInfoText(type, t)
		}
		addText(InfoTextType.SUBSTITUTION_INFO, substitutionText)
		addText(InfoTextType.LESSON_INFO, lessonInfo)
		addText(InfoTextType.PERIOD_INFO, lessonText)
		addText(InfoTextType.PERIOD_INFO, notesAll)
		addText(InfoTextType.PERIOD_INFO, name)
		texts.forEach { text ->
			val type = when (text.type?.uppercase()) {
				"SUBSTITUTION_INFO", "SUBSTITUTION_TEXT" -> InfoTextType.SUBSTITUTION_INFO
				"LESSON_INFO" -> InfoTextType.LESSON_INFO
				else -> InfoTextType.PERIOD_INFO
			}
			addText(type, text.text)
		}
		// Elemente vom Typ INFO (z. B. Veranstaltungen ohne Fach) als Text übernehmen
		allPositions.mapNotNull { it.current }.filter { it.type.equals("INFO", ignoreCase = true) }
			.forEach { addText(InfoTextType.PERIOD_INFO, it.longName ?: it.displayName) }
		return result
	}

	private fun PositionElement.toElement(
		lookup: Map<Pair<ElementType, String>, Element>,
		replaced: Boolean,
	): Element? {
		val elementType = when (type?.uppercase()) {
			"TEACHER" -> ElementType.TEACHER
			"SUBJECT" -> ElementType.SUBJECT
			"ROOM" -> ElementType.ROOM
			"CLASS" -> ElementType.CLASS
			"STUDENT" -> ElementType.STUDENT
			else -> return null
		}
		val short = shortName ?: displayName ?: return null
		val known = lookup[elementType to short]
		return known?.copy(replaced = replaced) ?: Element(
			// Unbekanntes Element: stabile negative Ersatz-ID, damit es nicht mit echten IDs kollidiert
			id = -(elementType.name + short).hashCode().toLong().let { if (it == 0L) 1L else kotlin.math.abs(it) },
			type = elementType,
			shortName = short,
			longName = longName ?: short,
			replaced = replaced,
			timetableAllowed = false,
		)
	}
}
