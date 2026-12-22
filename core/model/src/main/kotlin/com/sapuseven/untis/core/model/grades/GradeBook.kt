package com.sapuseven.untis.core.model.grades

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Art einer Note oder Prüfung (MEGA Untis).
 *
 * @property written true = zählt zu den schriftlichen Noten, false = zu den mündlichen
 */
@Serializable
enum class GradeType(val written: Boolean) {
	/** Mündliche Note, Abfrage, Mitarbeit */
	ORAL(false),

	/** Vokabeltest */
	VOCAB(false),

	/** Kurztest, Stegreifaufgabe, Ex */
	SHORT_TEST(false),

	/** Referat, Präsentation */
	PRESENTATION(false),

	/** Schulaufgabe, Klassenarbeit, Klausur */
	WRITTEN(true),

	/** Alles andere */
	OTHER(false),
}

/**
 * Eine selbst eingetragene Note. Wird nur auf dem Handy gespeichert.
 *
 * @property subject Kurzname des Fachs (wie im Stundenplan)
 * @property subjectLong Langname des Fachs
 * @property value Note als Zahl: 1 = sehr gut … 6 = ungenügend, 2+ = 1.75, 2- = 2.25, 2–3 = 2.5
 */
@Serializable
data class Grade(
	val id: Long,
	val subject: String,
	val subjectLong: String = "",
	val type: GradeType,
	val value: Double,
	val date: LocalDate,
	val note: String = "",
)

/**
 * Eine selbst eingetragene Prüfung. Wird nur auf dem Handy gespeichert.
 */
@Serializable
data class OwnExam(
	val id: Long,
	val subject: String,
	val subjectLong: String = "",
	val type: GradeType,
	val date: LocalDate,
	val note: String = "",
)

/**
 * Eine selbst eingetragene Hausaufgabe. Wird nur auf dem Handy gespeichert.
 */
@Serializable
data class OwnHomework(
	val id: Long,
	val subject: String,
	val subjectLong: String = "",
	val due: LocalDate,
	val text: String,
	val done: Boolean = false,
)

/**
 * Alles, was der Nutzer zu Noten, eigenen Prüfungen und eigenen Hausaufgaben gespeichert hat.
 *
 * @property mainSubjects Selbst festgelegt: Fach (Kurzname) → Hauptfach ja/nein.
 * Fehlt ein Fach, wird automatisch geschätzt.
 */
@Serializable
data class GradeBook(
	val grades: List<Grade> = emptyList(),
	val mainSubjects: Map<String, Boolean> = emptyMap(),
	val ownExams: List<OwnExam> = emptyList(),
	val ownHomework: List<OwnHomework> = emptyList(),
)
