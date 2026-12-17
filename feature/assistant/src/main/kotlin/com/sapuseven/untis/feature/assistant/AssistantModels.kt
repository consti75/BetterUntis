package com.sapuseven.untis.feature.assistant

import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.domain.assistant.SubjectRef
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** Eine bestimmte Stunde, an die eine Notiz gehängt wird */
data class LessonSlot(
	val start: LocalDateTime,
	val end: LocalDateTime,
	val subject: SubjectRef,
	/** Stundennummer(n) laut Raster, z. B. 5..6; null = unbekannt */
	val periods: IntRange?,
)

/** Was einer Karte noch fehlt, bevor gespeichert werden kann */
enum class Problem { NO_SUBJECT, NO_DATE, NO_LESSON, NO_GRADE, NO_TEXT }

/** Ein Vorschlag zum Speichern – wird erst nach „Speichern“ übernommen */
sealed interface Proposal {
	val subject: SubjectRef?
	val problem: Problem?

	/** Notiz (oder eigene Hausaufgabe, [homework]) an einer Stunde */
	data class Note(
		override val subject: SubjectRef?,
		val date: LocalDate?,
		val periods: IntRange?,
		val text: String,
		val homework: Boolean,
		val lesson: LessonSlot?,
		override val problem: Problem?,
	) : Proposal

	data class GradeEntry(
		override val subject: SubjectRef?,
		val value: Double?,
		val type: GradeType,
		val date: LocalDate,
		override val problem: Problem?,
	) : Proposal

	data class Exam(
		override val subject: SubjectRef?,
		val type: GradeType,
		val date: LocalDate?,
		override val problem: Problem?,
	) : Proposal
}

enum class ProposalState { OPEN, SAVED, CANCELLED }

enum class ResultKind { HOMEWORK, EXAMS, TIMETABLE, GRADES, NOTES }

/** Eine Zeile in einer Ergebnis-Karte */
data class ResultRow(
	val title: String,
	val text: String? = null,
	val date: LocalDate? = null,
	/** Rechts: Uhrzeit, Note, Schnitt … */
	val trailing: String? = null,
	val done: Boolean = false,
	val cancelled: Boolean = false,
	/** Für Noten: Farbe nach Wert */
	val gradeValue: Double? = null,
	val gradeType: GradeType? = null,
)

enum class InfoKind { OUT_OF_SCOPE, NOT_UNDERSTOOD, ERROR, MODEL_MISSING, NO_USER }

sealed interface ChatItem {
	val id: Long

	data class User(override val id: Long, val text: String) : ChatItem
	data class Info(override val id: Long, val kind: InfoKind) : ChatItem
	data class ProposalCard(override val id: Long, val proposal: Proposal, val state: ProposalState = ProposalState.OPEN) : ChatItem
	data class Result(
		override val id: Long,
		val kind: ResultKind,
		val range: ClosedRange<LocalDate>?,
		val subject: String?,
		val rows: List<ResultRow>,
	) : ChatItem
}
