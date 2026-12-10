package com.sapuseven.untis.core.data.demo

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import java.util.Locale

/**
 * Erfundene Daten für den Demo-Modus (MEGA Untis).
 *
 * Alle Namen sind frei erfunden. Die Daten werden immer relativ zum heutigen Tag erzeugt,
 * damit die Demo zu jedem Zeitpunkt „aktuell“ aussieht (Hausaufgaben in den nächsten Tagen,
 * Prüfungen demnächst, Ferien-Countdown usw.).
 */
internal class DemoData(
	val today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
	/** Englische Texte, wenn die App nicht auf Deutsch läuft */
	val english: Boolean = Locale.getDefault().language != "de",
) {
	/** Text auf Deutsch oder Englisch */
	fun t(de: String, en: String) = if (english) en else de

	fun longName(subject: DemoSubject) = t(subject.long, subject.longEn)
	fun longName(room: DemoRoom) = t(room.long, room.longEn)


	data class DemoSubject(val id: Long, val short: String, val long: String, val longEn: String, val color: String, val teacher: String, val room: String)
	data class DemoTeacher(val id: Long, val short: String, val firstName: String, val lastName: String)
	data class DemoRoom(val id: Long, val short: String, val long: String, val longEn: String)
	data class DemoUnit(val label: String, val start: LocalTime, val end: LocalTime)
	data class DemoHoliday(val id: Long, val short: String, val long: String, val start: LocalDate, val end: LocalDate)

	enum class Change { NONE, CANCELLED, SUBSTITUTION, ROOM_CHANGE, EXAM, TEACHER_ABSENT }

	/** Eine konkrete Stunde an einem Tag (nach Anwendung von Ausfall, Vertretung usw.). */
	data class DemoLesson(
		val id: Long,
		val date: LocalDate,
		val unitIndex: Int,
		val subject: DemoSubject,
		val change: Change,
		val text: String? = null,
	) {
		val unit get() = UNITS[unitIndex]
	}

	data class DemoHomework(val id: Long, val subject: DemoSubject, val assigned: LocalDate, val due: LocalDate, val text: String, val completed: Boolean = false)
	data class DemoExam(val id: Long, val subject: DemoSubject, val type: String, val date: LocalDate, val firstUnit: Int, val lastUnit: Int, val text: String)
	data class DemoAbsence(
		val id: Long,
		val date: LocalDate,
		val start: LocalTime,
		val end: LocalTime,
		val reasonId: Long,
		val excused: Boolean,
		val excuseStatusId: Long?,
		val text: String,
	)

	companion object {
		const val STUDENT_ID = 4711L
		const val STUDENT_FIRST_NAME = "Max"
		const val STUDENT_LAST_NAME = "Muster"
		const val CLASS_ID = 1L
		const val CLASS_NAME = "9b"
		const val DEPARTMENT_ID = 1L
		const val SCHOOL_YEAR_ID = 1L

		val TEACHERS = listOf(
			DemoTeacher(1, "BEC", "Jonas", "Becker"),
			DemoTeacher(2, "SCZ", "Laura", "Schulz"),
			DemoTeacher(3, "WAG", "Sophie", "Wagner"),
			DemoTeacher(4, "KOC", "Claire", "Koch"),
			DemoTeacher(5, "HOF", "Tobias", "Hoffmann"),
			DemoTeacher(6, "RIC", "Anna", "Richter"),
			DemoTeacher(7, "KLE", "Felix", "Klein"),
			DemoTeacher(8, "WOL", "Lena", "Wolf"),
			DemoTeacher(9, "NEU", "Paul", "Neumann"),
			DemoTeacher(10, "BRA", "Mia", "Braun"),
		)

		val ROOMS = listOf(
			DemoRoom(1, "R204", "Klassenzimmer 204", "Classroom 204"),
			DemoRoom(2, "NW1", "Naturwissenschaften 1", "Science lab 1"),
			DemoRoom(3, "BIO", "Biologiesaal", "Biology lab"),
			DemoRoom(4, "PC2", "Computerraum 2", "Computer room 2"),
			DemoRoom(5, "PC1", "Computerraum 1", "Computer room 1"),
			DemoRoom(6, "TH", "Turnhalle", "Gym"),
			DemoRoom(7, "MU", "Musiksaal", "Music room"),
			DemoRoom(8, "KU", "Kunstraum", "Art room"),
			DemoRoom(9, "R105", "Raum 105", "Room 105"),
		)

		val SUBJECTS = listOf(
			DemoSubject(1, "D", "Deutsch", "German", "#f28b82", "BEC", "R204"),
			DemoSubject(2, "M", "Mathematik", "Maths", "#8ab4f8", "SCZ", "R204"),
			DemoSubject(3, "E", "Englisch", "English", "#fdd663", "WAG", "R204"),
			DemoSubject(4, "F", "Französisch", "French", "#c58af9", "KOC", "R204"),
			DemoSubject(5, "BIO", "Biologie", "Biology", "#81c995", "HOF", "BIO"),
			DemoSubject(6, "G", "Geschichte", "History", "#fcad70", "RIC", "R204"),
			DemoSubject(7, "PH", "Physik", "Physics", "#78d9ec", "KLE", "NW1"),
			DemoSubject(8, "CH", "Chemie", "Chemistry", "#a7d6a0", "KLE", "NW1"),
			DemoSubject(9, "SP", "Sport", "PE", "#ff8bcb", "WOL", "TH"),
			DemoSubject(10, "INF", "Informatik", "Computer Science", "#9fa8da", "NEU", "PC2"),
			DemoSubject(11, "MU", "Musik", "Music", "#e6c9a8", "BRA", "MU"),
			DemoSubject(12, "KU", "Kunst", "Art", "#f6aea9", "BRA", "KU"),
			DemoSubject(13, "GEO", "Geografie", "Geography", "#aecbfa", "RIC", "R204"),
		)

		val UNITS = listOf(
			DemoUnit("1", LocalTime(8, 0), LocalTime(8, 45)),
			DemoUnit("2", LocalTime(8, 45), LocalTime(9, 30)),
			DemoUnit("3", LocalTime(9, 50), LocalTime(10, 35)),
			DemoUnit("4", LocalTime(10, 35), LocalTime(11, 20)),
			DemoUnit("5", LocalTime(11, 35), LocalTime(12, 20)),
			DemoUnit("6", LocalTime(12, 20), LocalTime(13, 5)),
			DemoUnit("7", LocalTime(14, 0), LocalTime(14, 45)),
			DemoUnit("8", LocalTime(14, 45), LocalTime(15, 30)),
		)

		/** Wochenplan der 9b: Kurznamen der Fächer pro Stunde, `null` = frei. */
		private val WEEK: Map<DayOfWeek, List<String?>> = mapOf(
			DayOfWeek.MONDAY to listOf("D", "D", "M", "E", "BIO", "G"),
			DayOfWeek.TUESDAY to listOf("M", "M", "E", "F", "PH", "GEO", "SP", "SP"),
			DayOfWeek.WEDNESDAY to listOf("F", "E", "D", "INF", "INF", "MU"),
			DayOfWeek.THURSDAY to listOf("CH", "M", "D", "D", "G", "BIO", "KU", "KU"),
			DayOfWeek.FRIDAY to listOf("E", "BIO", "M", "F", "D", "PH"),
		)

		fun subject(short: String) = SUBJECTS.first { it.short == short }
		fun teacher(short: String) = TEACHERS.first { it.short == short }
		fun room(short: String) = ROOMS.first { it.short == short }

		/** Stabile ID einer Stunde aus Datum und Stunden-Nummer. */
		fun lessonId(date: LocalDate, unitIndex: Int): Long = date.toEpochDays() * 100L + unitIndex + 1

		fun lessonIdToDate(id: Long): Pair<LocalDate, Int> =
			LocalDate.fromEpochDays((id / 100L).toInt()) to ((id % 100L).toInt() - 1)
	}

	/** Montag der Woche, die in der Demo „besondere“ Ereignisse zeigt (am Wochenende die nächste Woche). */
	val referenceMonday: LocalDate = when (today.dayOfWeek) {
		DayOfWeek.SATURDAY -> today.plus(DatePeriod(days = 2))
		DayOfWeek.SUNDAY -> today.plus(DatePeriod(days = 1))
		else -> today.minus(DatePeriod(days = today.dayOfWeek.isoDayNumber - 1))
	}

	private val schoolYearStartYear = if (today.monthNumber >= 8) today.year else today.year - 1

	val schoolYearStart = LocalDate(schoolYearStartYear, 9, 1)
	val schoolYearEnd = LocalDate(schoolYearStartYear + 1, 7, 31)

	val holidays: List<DemoHoliday> = schoolYearStartYear.let { y ->
		listOf(
			DemoHoliday(1, "Herbst", t("Herbstferien", "Autumn break"), LocalDate(y, 10, 26), LocalDate(y, 10, 30)),
			DemoHoliday(2, "Weihn", t("Weihnachtsferien", "Christmas holidays"), LocalDate(y, 12, 23), LocalDate(y + 1, 1, 6)),
			DemoHoliday(3, "Winter", t("Winterferien", "Winter break"), LocalDate(y + 1, 2, 15), LocalDate(y + 1, 2, 19)),
			DemoHoliday(4, "Ostern", t("Osterferien", "Easter holidays"), LocalDate(y + 1, 3, 29), LocalDate(y + 1, 4, 9)),
			DemoHoliday(5, "Pfingst", t("Pfingstferien", "Whitsun break"), LocalDate(y + 1, 5, 25), LocalDate(y + 1, 6, 4)),
			DemoHoliday(6, "Sommer", t("Sommerferien", "Summer holidays"), LocalDate(y + 1, 7, 29), LocalDate(y + 1, 9, 8)),
		)
	}

	fun isHoliday(date: LocalDate) = holidays.any { date >= it.start && date <= it.end }

	private fun ref(dayOffset: Int) = referenceMonday.plus(DatePeriod(days = dayOffset))

	/** Besondere Ereignisse in der Referenzwoche: (Datum, Stunde) → Änderung + Text. */
	private val changes: Map<Pair<LocalDate, Int>, Pair<Change, String?>> = mapOf(
		(ref(0) to 5) to (Change.CANCELLED to t("Exkursion der Lehrkraft", "Teacher on a field trip")),
		(ref(1) to 0) to (Change.SUBSTITUTION to t("Vertretung für Fr. Schulz", "Substitute for Ms Schulz")),
		(ref(2) to 3) to (Change.ROOM_CHANGE to t("Raumänderung: heute im PC1", "Room change: today in PC1")),
		(ref(2) to 4) to (Change.ROOM_CHANGE to t("Raumänderung: heute im PC1", "Room change: today in PC1")),
		(ref(3) to 2) to (Change.EXAM to t("Klassenarbeit Deutsch", "German class test")),
		(ref(3) to 3) to (Change.EXAM to t("Klassenarbeit Deutsch", "German class test")),
		(ref(4) to 0) to (Change.TEACHER_ABSENT to t("Bitte Aufgaben im Buch S. 54 bearbeiten", "Please work on the exercises on page 54")),
	)

	fun lessonsOn(date: LocalDate): List<DemoLesson> {
		if (isHoliday(date)) return emptyList()
		val plan = WEEK[date.dayOfWeek] ?: return emptyList()
		return plan.mapIndexedNotNull { index, short ->
			short ?: return@mapIndexedNotNull null
			val (change, text) = changes[date to index] ?: (Change.NONE to null)
			DemoLesson(lessonId(date, index), date, index, subject(short), change, text)
		}
	}

	fun lessonsBetween(start: LocalDate, end: LocalDate): List<DemoLesson> {
		val result = mutableListOf<DemoLesson>()
		var d = start
		while (d <= end) {
			result += lessonsOn(d)
			d = d.plus(DatePeriod(days = 1))
		}
		return result
	}

	/** Nächster Schultag ab [from] (einschließlich), an dem [subjectShort] Unterricht hat. */
	fun nextDayWith(subjectShort: String, from: LocalDate): LocalDate {
		var d = from
		repeat(120) {
			if (lessonsOn(d).any { it.subject.short == subjectShort && it.change != Change.CANCELLED }) return d
			d = d.plus(DatePeriod(days = 1))
		}
		return from
	}

	private val tomorrow = today.plus(DatePeriod(days = 1))

	val homework: List<DemoHomework> = listOf(
		DemoHomework(101, subject("M"), today.minus(DatePeriod(days = 2)), nextDayWith("M", tomorrow), t("Buch S. 84, Nr. 3 a–d und Nr. 5 (lineare Funktionen)", "Book p. 84, no. 3 a–d and no. 5 (linear functions)")),
		DemoHomework(102, subject("E"), today.minus(DatePeriod(days = 1)), nextDayWith("E", tomorrow), t("Vokabeln Unit 3 lernen (S. 210–212)", "Learn the Unit 3 vocabulary (p. 210–212)")),
		DemoHomework(103, subject("D"), today.minus(DatePeriod(days = 3)), nextDayWith("D", today.plus(DatePeriod(days = 3))), t("Erörterung „Sollten Handys an Schulen verboten werden?“ fertig schreiben", "Finish the essay “Should phones be banned at school?”")),
		DemoHomework(104, subject("BIO"), today.minus(DatePeriod(days = 1)), nextDayWith("BIO", tomorrow), t("Arbeitsblatt Zellatmung ausfüllen", "Complete the worksheet on cellular respiration")),
		DemoHomework(105, subject("F"), today.minus(DatePeriod(days = 4)), nextDayWith("F", today), t("Cahier S. 31, Übung 4", "Workbook p. 31, exercise 4"), completed = true),
		DemoHomework(106, subject("G"), today, nextDayWith("G", today.plus(DatePeriod(days = 5))), t("Referat über die Industrialisierung vorbereiten (5 Minuten)", "Prepare a 5-minute talk on the Industrial Revolution")),
	)

	val exams: List<DemoExam> = listOf(
		DemoExam(201, subject("D"), t("Klassenarbeit", "Class test"), ref(3), 2, 3, t("Erörterung", "Argumentative essay")),
		DemoExam(202, subject("E"), t("Vokabeltest", "Vocabulary test"), nextDayWith("E", today.plus(DatePeriod(days = 4))), 0, 0, "Unit 3"),
		DemoExam(203, subject("BIO"), t("Kurztest", "Quiz"), nextDayWith("BIO", today.plus(DatePeriod(days = 8))), 1, 1, t("Zellatmung und Fotosynthese", "Cellular respiration and photosynthesis")),
		DemoExam(204, subject("M"), t("Klassenarbeit", "Class test"), nextDayWith("M", today.plus(DatePeriod(days = 13))), 1, 2, t("Lineare Funktionen", "Linear functions")),
	).filter { exam -> lessonsOn(exam.date).any { it.unitIndex == exam.firstUnit } }

	/** Lehrstoff („Lehrstoff“ in den Stunden-Details) pro Fach. */
	val topics: Map<String, String> = mapOf(
		"D" to t("Argumentieren: Aufbau einer Erörterung", "Argumentation: structuring an essay"),
		"M" to t("Lineare Funktionen – Steigung und y-Achsenabschnitt", "Linear functions – slope and y-intercept"),
		"E" to "Unit 3: The digital world – reading comprehension",
		"F" to "Le passé composé avec être",
		"BIO" to t("Zellatmung: Glykolyse und Citratzyklus", "Cellular respiration: glycolysis and the citric acid cycle"),
		"G" to t("Die Industrialisierung in Deutschland", "The Industrial Revolution"),
		"PH" to t("Elektrischer Widerstand und Ohmsches Gesetz", "Electrical resistance and Ohm’s law"),
		"CH" to t("Säuren und Basen im Alltag", "Acids and bases in everyday life"),
		"INF" to t("Programmieren mit Python: Schleifen", "Programming in Python: loops"),
		"GEO" to t("Klimazonen der Erde", "Climate zones of the earth"),
		"MU" to t("Filmmusik analysieren", "Analysing film music"),
		"KU" to t("Perspektivisches Zeichnen", "Drawing in perspective"),
		"SP" to t("Basketball: Korbleger", "Basketball: lay-ups"),
	)

	val absences: List<DemoAbsence> = run {
		fun day(offset: Int) = referenceMonday.plus(DatePeriod(days = offset))
		listOf(
			DemoAbsence(301, day(-28), LocalTime(8, 0), LocalTime(13, 5), 1, true, 1, t("Erkältung", "Cold")),
			DemoAbsence(302, day(-27), LocalTime(8, 0), LocalTime(15, 30), 1, true, 1, t("Erkältung", "Cold")),
			DemoAbsence(303, day(-12), LocalTime(9, 50), LocalTime(11, 20), 2, true, 1, t("Zahnarzt", "Dentist")),
			DemoAbsence(304, day(-6), LocalTime(8, 0), LocalTime(8, 12), 3, false, 2, t("Bus hatte Verspätung", "Bus was late")),
		).filter { it.date < today && !isHoliday(it.date) }
	}

	val messagesOfDay: List<Pair<String, String>> = listOf(
		t("Weihnachtskonzert", "Christmas concert") to t(
			"Am letzten Schultag vor den Ferien findet um 11:00 Uhr das Weihnachtskonzert in der Aula statt. Alle Klassen sind herzlich eingeladen!",
			"On the last day before the holidays, the Christmas concert takes place in the assembly hall at 11 am. All classes are welcome!"
		),
		t("Mensa", "Canteen") to t(
			"Ab Montag gibt es in der Mensa jeden Tag zusätzlich ein vegetarisches Gericht.",
			"From Monday on, the canteen offers an additional vegetarian dish every day."
		),
	)

	data class DemoMessage(val id: Long, val sender: String, val subject: String, val content: String, val daysAgo: Int, val read: Boolean)

	val messages: List<DemoMessage> = listOf(
		DemoMessage(
			401, "Sophie Wagner", t("Vokabeltest Unit 3", "Vocabulary test Unit 3"),
			t(
				"Liebe 9b,\n\nden Vokabeltest schreiben wir wie besprochen in der nächsten Woche. Lernt bitte die Seiten 210–212.\n\nViele Grüße\nS. Wagner",
				"Dear 9b,\n\nas discussed, we will write the vocabulary test next week. Please learn pages 210–212.\n\nBest wishes\nS. Wagner"
			), 1, false
		),
		DemoMessage(
			402, t("Sekretariat", "School office"), t("Wandertag", "School trip day"),
			t(
				"Liebe Schülerinnen und Schüler,\n\nder Wandertag findet am Freitag nach den Ferien statt. Genauere Infos bekommt ihr von euren Klassenleitungen.",
				"Dear students,\n\nthe school trip day takes place on the Friday after the holidays. Your form teachers will give you more details."
			), 3, true
		),
		DemoMessage(
			403, "Jonas Becker", t("Klassenarbeit Deutsch", "German class test"),
			t(
				"Hallo zusammen,\n\ndenkt bitte an euer Wörterbuch für die Klassenarbeit. Viel Erfolg!\n\nJ. Becker",
				"Hello everyone,\n\nplease remember to bring your dictionary to the class test. Good luck!\n\nJ. Becker"
			), 6, true
		),
	)
}
