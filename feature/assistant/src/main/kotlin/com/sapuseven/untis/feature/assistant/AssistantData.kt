package com.sapuseven.untis.feature.assistant

import com.sapuseven.untis.core.ai.assistant.AssistantCall
import com.sapuseven.untis.core.ai.assistant.AssistantTools
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.grades.GradeBookRepository
import com.sapuseven.untis.core.domain.grades.GradeCalculator
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.infocenter.GetExamsUseCase
import com.sapuseven.untis.core.domain.infocenter.GetHomeworkUseCase
import com.sapuseven.untis.core.domain.notes.LessonNoteReminderController
import com.sapuseven.untis.core.domain.notes.LessonNoteRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.timetable.GetOwnSubjectsUseCase
import com.sapuseven.untis.core.domain.timetable.GetTimetableUseCase
import com.sapuseven.untis.core.domain.timetable.WeekLogicService
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.model.grades.Grade
import com.sapuseven.untis.core.model.grades.GradeType
import com.sapuseven.untis.core.model.grades.OwnExam
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.model.timetable.TimeGrid
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.core.domain.assistant.GermanDates
import com.sapuseven.untis.core.domain.assistant.GradeParser
import com.sapuseven.untis.core.domain.assistant.SubjectMatcher
import com.sapuseven.untis.core.domain.assistant.SubjectRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import javax.inject.Inject

/**
 * Alles, was der Assistent nachschlägt und speichert. Gespeichert wird nur auf dem Handy
 * (Notizen, eigene Noten und Prüfungen) – nie auf dem Schulserver.
 */
class AssistantData @Inject constructor(
	private val userRepository: UserRepository,
	private val getTimetable: GetTimetableUseCase,
	private val getOwnSubjects: GetOwnSubjectsUseCase,
	private val weekLogic: WeekLogicService,
	private val gradeBook: GradeBookRepository,
	private val notes: LessonNoteRepository,
	private val noteReminders: LessonNoteReminderController,
	private val examReminders: HomeworkReminderController,
	private val getHomework: GetHomeworkUseCase,
	private val getExams: GetExamsUseCase,
) {
	private val zone = TimeZone.currentSystemDefault()
	private fun today() = Clock.System.todayIn(zone)
	private fun now() = Clock.System.now().toLocalDateTime(zone)

	private var subjectCache: Pair<Long, List<SubjectRef>>? = null

	suspend fun user(): User? = userRepository.observeActiveUser().first()

	suspend fun subjects(user: User): List<SubjectRef> {
		subjectCache?.takeIf { it.first == user.id }?.let { return it.second }
		val list = getOwnSubjects(user).map { SubjectRef(it.shortName, it.longName) }.sortedBy { it.name.lowercase() }
		if (list.isNotEmpty()) subjectCache = user.id to list
		return list
	}

	// ------------------------------------------------------------------ Stundenplan

	private suspend fun periodsOn(user: User, date: LocalDate): List<Period> {
		val element = user.element ?: return emptyList()
		val page = weekLogic.pageIndexForDate(date)
		suspend fun load(from: FromCache) = runCatching {
			withTimeoutOrNull(15_000) { getTimetable(user, element, page, from).firstOrNull() }?.periods
		}.getOrNull().orEmpty()
		val all = load(FromCache.IF_HAVE).ifEmpty { load(FromCache.CACHED_THEN_LOAD) }
		return all.filter { it.startDateTime.date == date }.sortedBy { it.startDateTime }
	}

	private fun subjectOf(period: Period): SubjectRef? =
		(period.elements.filter { it.type == ElementType.SUBJECT && !it.replaced }
			.ifEmpty { period.elements.filter { it.type == ElementType.SUBJECT } })
			.firstOrNull()?.let { SubjectRef(it.shortName, it.longName) }

	private fun periodNumber(grid: TimeGrid, time: LocalTime, end: Boolean = false): Int? {
		val units = grid.days.maxByOrNull { it.units.size }?.units.orEmpty()
		val i = if (end) units.indexOfLast { time > it.startTime && time <= it.endTime }
		else units.indexOfFirst { it.startTime == time }.takeIf { it >= 0 }
			?: units.indexOfFirst { time >= it.startTime && time < it.endTime }
		if (i < 0) return null
		return units[i].label.trim().toIntOrNull() ?: (i + 1)
	}

	private fun slotOf(user: User, period: Period): LessonSlot? {
		val subject = subjectOf(period) ?: return null
		val from = periodNumber(user.timeGrid, period.startDateTime.time)
		val to = periodNumber(user.timeGrid, period.endDateTime.time, end = true)
		return LessonSlot(period.startDateTime, period.endDateTime, subject, from?.let { it..maxOf(it, to ?: it) })
	}

	/** Passende Stunde: am Tag (und zur Stunde) – ohne Tag die nächste Stunde des Fachs */
	private suspend fun findLesson(user: User, subject: SubjectRef?, date: LocalDate?, periods: IntRange?): LessonSlot? {
		fun matches(slot: LessonSlot) = subject == null || slot.subject.short == subject.short
		if (date != null) {
			val slots = periodsOn(user, date).sortedBy { it.isCancelled() }.mapNotNull { slotOf(user, it) }
			if (periods != null) {
				val atPeriod = slots.filter { s -> s.periods?.let { periods.first in it } == true }
				atPeriod.firstOrNull { matches(it) }?.let { return it }
				if (subject == null) atPeriod.firstOrNull()?.let { return it }
			}
			return slots.filter { matches(it) }.minByOrNull { it.start }
		}
		if (subject == null) return null
		val now = now()
		for (week in 0..3) {
			val day = today().plus(week * 7, DateTimeUnit.DAY)
			val (start, end) = weekLogic.dateRangeForPageIndex(weekLogic.pageIndexForDate(day))
			var d = maxOf(start, today())
			while (d <= end) {
				periodsOn(user, d).filterNot { it.isCancelled() }.mapNotNull { slotOf(user, it) }
					.firstOrNull { matches(it) && it.start > now }?.let { return it }
				d = d.plus(1, DateTimeUnit.DAY)
			}
		}
		return null
	}

	// ------------------------------------------------------------------ Befehl → Vorschlag

	suspend fun propose(user: User, call: AssistantCall): Proposal? {
		val subjects = subjects(user)
		val subject = SubjectMatcher.match(call.arg("fach"), subjects)
		val today = today()
		return when (call.name) {
			AssistantTools.NOTE_ADD, AssistantTools.HOMEWORK_ADD -> {
				val homework = call.name == AssistantTools.HOMEWORK_ADD
				val text = (if (homework) call.arg("aufgabe") else call.arg("text")).orEmpty()
				val date = GermanDates.parseDay(call.arg(if (homework) "bis" else "wann"), today)
				val periods = if (homework) null else GermanDates.parsePeriods(call.arg("stunde"))
				resolveNote(user, Proposal.Note(subject, date, periods, text, homework, null, null))
			}
			AssistantTools.GRADE_ADD -> {
				val value = GradeParser.parseValue(call.arg("note"))
				val date = GermanDates.parseDay(call.arg("wann"), today, preferPast = true)?.takeIf { it <= today } ?: today
				val type = GradeParser.parseType(call.arg("art"), GradeType.ORAL)
				validate(Proposal.GradeEntry(subject, value, type, date, null))
			}
			AssistantTools.EXAM_ADD -> {
				val date = GermanDates.parseDay(call.arg("wann"), today)
				val type = GradeParser.parseType(call.arg("art"), GradeType.WRITTEN)
				validate(Proposal.Exam(subject, type, date, null))
			}
			else -> null
		}
	}

	/** Stunde zur Notiz neu suchen (nach dem Bearbeiten) und prüfen */
	suspend fun resolveNote(user: User, note: Proposal.Note): Proposal.Note {
		val lesson = if (note.subject == null && note.date == null) null
		else findLesson(user, note.subject, note.date, note.periods)
		val subject = note.subject ?: lesson?.subject
		val problem = when {
			note.text.isBlank() -> Problem.NO_TEXT
			subject == null && note.date == null -> Problem.NO_SUBJECT
			lesson == null -> Problem.NO_LESSON
			else -> null
		}
		return note.copy(subject = subject, lesson = lesson, date = lesson?.start?.date ?: note.date, problem = problem)
	}

	fun validate(p: Proposal): Proposal = when (p) {
		is Proposal.GradeEntry -> p.copy(problem = when {
			p.subject == null -> Problem.NO_SUBJECT
			p.value == null -> Problem.NO_GRADE
			else -> null
		})
		is Proposal.Exam -> p.copy(problem = when {
			p.subject == null -> Problem.NO_SUBJECT
			p.date == null -> Problem.NO_DATE
			else -> null
		})
		is Proposal.Note -> p
	}

	// ------------------------------------------------------------------ Speichern

	/** @param homeworkPrefix z. B. „Hausaufgabe: “ (übersetzt) */
	suspend fun save(user: User, p: Proposal, homeworkPrefix: String): Boolean {
		if (p.problem != null) return false
		val subject = p.subject ?: return false
		when (p) {
			is Proposal.Note -> {
				val lesson = p.lesson ?: return false
				val key = "${lesson.start}|${lesson.subject.short}"
				val text = (if (p.homework) homeworkPrefix else "") + p.text.trim()
				val existing = notes.get(user.id).firstOrNull { it.key == key }
				val merged = existing?.let { it.copy(text = it.text.trimEnd() + "\n" + text) }
					?: LessonNote(key, lesson.start, lesson.end, lesson.subject.short, lesson.subject.long, text)
				notes.save(user.id, merged)
				noteReminders.refresh()
			}
			is Proposal.GradeEntry -> {
				val value = p.value ?: return false
				gradeBook.update(user.id) { book ->
					book.copy(grades = book.grades + Grade(System.currentTimeMillis(), subject.short, subject.long, p.type, value, p.date))
				}
			}
			is Proposal.Exam -> {
				val date = p.date ?: return false
				gradeBook.update(user.id) { book ->
					book.copy(ownExams = book.ownExams + OwnExam(System.currentTimeMillis(), subject.short, subject.long, p.type, date))
				}
				examReminders.refresh()
			}
		}
		return true
	}

	// ------------------------------------------------------------------ Anzeigen

	suspend fun query(user: User, call: AssistantCall): ChatItem.Result? {
		val today = today()
		val subjects = subjects(user)
		val subject = SubjectMatcher.match(call.arg("fach"), subjects)
		val subjectName = subject?.name ?: call.arg("fach")
		fun subjectOk(short: String?, long: String?) = subject == null ||
				short.equals(subject.short, ignoreCase = true) || (long != null && long.equals(subject.long, ignoreCase = true))
		val id = System.nanoTime()

		return when (call.name) {
			AssistantTools.SHOW_HOMEWORK -> {
				val range = GermanDates.parseRange(call.arg("zeitraum"), today) ?: (today..today.plus(7, DateTimeUnit.DAY))
				val server = runCatching { withTimeoutOrNull(20_000) { getHomework(user).first() }?.getOrNull() }.getOrNull().orEmpty()
					.filter { it.endDate in range && subjectOk(it.subject?.shortName, it.subject?.longName) }
					.map { ResultRow(it.subject?.let { s -> s.longName.ifBlank { s.shortName } } ?: "", it.text, it.endDate, done = it.completed) }
				val own = notes.get(user.id)
					.filter { it.start.date in range && subjectOk(it.subject, it.subjectLong) }
					.map { ResultRow(it.subjectName, it.text, it.start.date, trailing = "📝") }
				ChatItem.Result(id, ResultKind.HOMEWORK, range, subject?.name, (server + own).sortedBy { it.date })
			}
			AssistantTools.SHOW_EXAMS -> {
				val range = GermanDates.parseRange(call.arg("zeitraum"), today) ?: (today..today.plus(28, DateTimeUnit.DAY))
				val server = runCatching { withTimeoutOrNull(20_000) { getExams(user).first() }?.getOrNull() }.getOrNull().orEmpty()
					.filter { it.startDateTime.date in range && subjectOk(it.subject?.shortName, it.subject?.longName) }
					.map { ResultRow(it.subject?.let { s -> s.longName.ifBlank { s.shortName } } ?: it.name.orEmpty(), it.name ?: it.type, it.startDateTime.date) }
				val own = gradeBook.observe(user.id).first().ownExams
					.filter { it.date in range && subjectOk(it.subject, it.subjectLong) }
					.map { ResultRow(it.subjectLong.ifBlank { it.subject }, it.note.ifBlank { null }, it.date, trailing = "📝") }
				ChatItem.Result(id, ResultKind.EXAMS, range, subject?.name, (server + own).sortedBy { it.date })
			}
			AssistantTools.SHOW_TIMETABLE -> {
				val day = GermanDates.parseDay(call.arg("wann"), today) ?: today
				val rows = periodsOn(user, day).mapNotNull { p ->
					val slot = slotOf(user, p) ?: return@mapNotNull null
					val room = p.elements.filter { it.type == ElementType.ROOM && !it.replaced }.joinToString { it.shortName }
					val number = slot.periods?.let { if (it.first == it.last) "${it.first}." else "${it.first}.–${it.last}." }
					ResultRow(
						title = listOfNotNull(number, slot.subject.name).joinToString(" "),
						text = room.ifBlank { null },
						trailing = "%02d:%02d".format(p.startDateTime.hour, p.startDateTime.minute),
						cancelled = p.isCancelled(),
					)
				}
				ChatItem.Result(id, ResultKind.TIMETABLE, day..day, null, rows)
			}
			AssistantTools.SHOW_GRADES -> {
				val book = gradeBook.observe(user.id).first()
				val grades = book.grades.filter { subjectOk(it.subject, it.subjectLong) }
				val rows = if (subject != null) {
					val main = GradeCalculator.isMainSubject(book, subject.short, subject.long)
					grades.sortedByDescending { it.date }.map {
						ResultRow(GradeCalculator.format(it.value), it.note.ifBlank { null }, it.date, gradeValue = it.value, gradeType = it.type)
					} + listOfNotNull(GradeCalculator.average(grades, main).total?.let {
						ResultRow("Ø", null, trailing = GradeCalculator.formatAverage(it), gradeValue = it)
					})
				} else {
					grades.groupBy { it.subject }.mapNotNull { (short, list) ->
						val long = list.first().subjectLong
						val avg = GradeCalculator.average(list, GradeCalculator.isMainSubject(book, short, long)).total ?: return@mapNotNull null
						ResultRow(long.ifBlank { short }, list.joinToString(", ") { GradeCalculator.format(it.value) },
							trailing = GradeCalculator.formatAverage(avg), gradeValue = avg)
					}.sortedBy { it.title.lowercase() }
				}
				ChatItem.Result(id, ResultKind.GRADES, null, subjectName, rows)
			}
			AssistantTools.SHOW_NOTES -> {
				val range = GermanDates.parseRange(call.arg("zeitraum"), today) ?: (today..today.plus(60, DateTimeUnit.DAY))
				val rows = notes.get(user.id)
					.filter { it.start.date in range && subjectOk(it.subject, it.subjectLong) }
					.sortedBy { it.start }
					.map { ResultRow(it.subjectName, it.text, it.start.date, trailing = "%02d:%02d".format(it.start.hour, it.start.minute)) }
				ChatItem.Result(id, ResultKind.NOTES, range, subject?.name, rows)
			}
			else -> null
		}
	}

	fun todayDate(): LocalDate = today()
}
