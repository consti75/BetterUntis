package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.grades.GradeType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Beispielnoten für den Demo-Modus (MEGA Untis), damit die Notenseite nicht leer ist.
 * Die Fächer passen zur erfundenen Demo-Schule.
 */
object DemoGradeBook {
	fun create(today: LocalDate, english: Boolean = java.util.Locale.getDefault().language != "de"): GradeBook {
		var id = 1L
		fun t(de: String, en: String) = if (english) en else de
		fun g(subject: String, long: String, type: GradeType, value: Double, daysAgo: Int, note: String = "") =
			Grade(id++, subject, long, type, value, today.minus(DatePeriod(days = daysAgo)), note)

		return GradeBook(
			grades = listOf(
				g("D", t("Deutsch", "German"), GradeType.WRITTEN, 2.0, 40, t("Inhaltsangabe", "Summary")),
				g("D", t("Deutsch", "German"), GradeType.ORAL, 1.75, 25),
				g("D", t("Deutsch", "German"), GradeType.PRESENTATION, 1.0, 12, t("Buchvorstellung", "Book presentation")),
				g("M", t("Mathematik", "Maths"), GradeType.WRITTEN, 3.0, 35, t("Prozentrechnung", "Percentages")),
				g("M", t("Mathematik", "Maths"), GradeType.SHORT_TEST, 2.25, 18),
				g("M", t("Mathematik", "Maths"), GradeType.ORAL, 2.0, 6),
				g("E", t("Englisch", "English"), GradeType.WRITTEN, 2.25, 30, t("Test Unit 2", "Test Unit 2")),
				g("E", t("Englisch", "English"), GradeType.VOCAB, 1.0, 20),
				g("E", t("Englisch", "English"), GradeType.VOCAB, 1.75, 8),
				g("F", t("Französisch", "French"), GradeType.WRITTEN, 2.75, 28),
				g("F", t("Französisch", "French"), GradeType.ORAL, 2.0, 10),
				g("BIO", t("Biologie", "Biology"), GradeType.SHORT_TEST, 1.75, 22),
				g("BIO", t("Biologie", "Biology"), GradeType.ORAL, 2.0, 9),
				g("G", t("Geschichte", "History"), GradeType.ORAL, 2.25, 15),
				g("G", t("Geschichte", "History"), GradeType.PRESENTATION, 1.25, 5, t("Referat Weimarer Republik", "Talk on the Weimar Republic")),
				g("PH", t("Physik", "Physics"), GradeType.SHORT_TEST, 2.75, 16),
			),
		)
	}
}
