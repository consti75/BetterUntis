package com.sapuseven.untis.core.data.demo

import com.sapuseven.untis.core.api.mobile.model.response.ExamsResult
import com.sapuseven.untis.core.api.mobile.model.response.HomeworkResult
import com.sapuseven.untis.core.api.mobile.model.response.MessagesOfDayResult
import com.sapuseven.untis.core.api.mobile.model.response.OfficeHoursResult
import com.sapuseven.untis.core.api.mobile.model.response.PeriodDataResult
import com.sapuseven.untis.core.api.mobile.model.response.StudentAbsencesResult
import com.sapuseven.untis.core.api.mobile.model.response.UserDataResult
import com.sapuseven.untis.core.api.mobile.model.untis.MasterData
import com.sapuseven.untis.core.api.mobile.model.untis.MessageOfDay
import com.sapuseven.untis.core.api.mobile.model.untis.Settings
import com.sapuseven.untis.core.api.mobile.model.untis.UserData
import com.sapuseven.untis.core.api.mobile.model.untis.absence.Excuse
import com.sapuseven.untis.core.api.mobile.model.untis.absence.StudentAbsence
import com.sapuseven.untis.core.api.mobile.model.untis.classreg.Exam
import com.sapuseven.untis.core.api.mobile.model.untis.classreg.HomeWork
import com.sapuseven.untis.core.api.mobile.model.untis.enumeration.ElementType
import com.sapuseven.untis.core.api.mobile.model.untis.enumeration.Right
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.AbsenceReason
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Department
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.ExcuseStatus
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Holiday
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Klasse
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Room
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.SchoolYear
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Subject
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.Teacher
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.TimeGrid
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.timegrid.Day
import com.sapuseven.untis.core.api.mobile.model.untis.timetable.Lesson
import com.sapuseven.untis.core.api.mobile.model.untis.timetable.LessonTopic
import com.sapuseven.untis.core.api.mobile.model.untis.timetable.PeriodData
import com.sapuseven.untis.core.api.mobile.model.untis.timetable.PeriodText
import com.sapuseven.untis.core.api.rest.model.EntryDuration
import com.sapuseven.untis.core.api.rest.model.GridEntry
import com.sapuseven.untis.core.api.rest.model.PositionElement
import com.sapuseven.untis.core.api.rest.model.PositionEntry
import com.sapuseven.untis.core.api.rest.model.TimetableDay
import com.sapuseven.untis.core.api.rest.model.TimetableEntriesResponse
import com.sapuseven.untis.core.model.demo.DemoMode
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.atTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.Base64
import com.sapuseven.untis.core.api.mobile.model.untis.masterdata.timegrid.Unit as GridUnit

/**
 * Eingebauter „WebUntis-Server“ für den Demo-Modus (MEGA Untis).
 *
 * Beantwortet dieselben Anfragen wie ein echter WebUntis-Server (Mobile-API per JSON-RPC und
 * REST-API), aber komplett offline mit den erfundenen Daten aus [DemoData]. Dadurch läuft die
 * echte App ganz normal – nur eben mit einer Demo-Schule.
 */
internal object DemoServer {

	data class Response(val status: Int, val body: String, val contentType: String = "application/json")

	private val json = Json {
		encodeDefaults = true
		ignoreUnknownKeys = true
		isLenient = true
	}

	/**
	 * @param method HTTP-Methode (GET, POST, …)
	 * @param path Pfad der URL, z. B. `/WebUntis/api/rest/view/v1/timetable/entries`
	 * @param query Query-Parameter der URL
	 * @param body Text des Anfrage-Inhalts (bei JSON-RPC das JSON)
	 */
	fun handle(method: String, path: String, query: Map<String, String>, body: String): Response {
		val data = DemoData()
		return try {
			when {
				path.endsWith("/jsonrpc_intern.do") -> jsonRpc(data, body)
				path.endsWith("/api/token/new") -> Response(200, demoJwt(), "text/plain")
				path.contains("/api/rest/") -> rest(data, method, path.substringAfter("/api/rest/"), query)
				else -> notFound()
			}
		} catch (e: Exception) {
			Response(500, """{"error":"Demo: ${e.javaClass.simpleName}"}""")
		}
	}

	private fun notFound() = Response(404, """{"errorCode":"NOT_FOUND","errorMessage":"Im Demo-Modus nicht verfügbar"}""")

	// region JSON-RPC (Mobile-API)

	private fun jsonRpc(data: DemoData, body: String): Response {
		val request = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: JsonObject(emptyMap())
		val id = request["id"] ?: JsonPrimitive("demo")
		val methodName = (request["method"] as? JsonPrimitive)?.contentOrNull
		val params = (request["params"] as? JsonArray)?.firstOrNull() as? JsonObject ?: JsonObject(emptyMap())

		val result: JsonElement = when (methodName) {
			"getAppSharedSecret" -> JsonPrimitive("DEMOSECRET")
			"getAuthToken" -> buildJsonObject { put("token", demoJwt()) }
			"getUserData2017" -> encode(UserDataResult.serializer(), userData(data))
			"getHomeWork2017" -> encode(HomeworkResult.serializer(), homework(data, params))
			"getExams2017" -> encode(ExamsResult.serializer(), exams(data))
			"getStudentAbsences2017" -> encode(StudentAbsencesResult.serializer(), absences(data))
			"getMessagesOfDay2017" -> encode(MessagesOfDayResult.serializer(), messagesOfDay(data))
			"getOfficeHours2017" -> encode(OfficeHoursResult.serializer(), OfficeHoursResult(emptyList()))
			"getPeriodData2017" -> encode(PeriodDataResult.serializer(), periodData(data, params))
			else -> return rpcError(id, methodName)
		}

		return Response(200, buildJsonObject {
			put("id", id)
			put("jsonrpc", "2.0")
			put("result", result)
		}.toString())
	}

	private fun rpcError(id: JsonElement, method: String?) = Response(200, buildJsonObject {
		put("id", id)
		put("jsonrpc", "2.0")
		putJsonObject("error") {
			put("code", -32601)
			put("message", "Im Demo-Modus nicht verfügbar: $method")
		}
	}.toString())

	private fun <T> encode(serializer: KSerializer<T>, value: T) = json.encodeToJsonElement(serializer, value)

	private fun userData(data: DemoData) = UserDataResult(
		masterData = masterData(data),
		userData = UserData(
			elemId = DemoData.STUDENT_ID,
			elemType = ElementType.STUDENT,
			displayName = "${DemoData.STUDENT_FIRST_NAME} ${DemoData.STUDENT_LAST_NAME}",
			schoolName = DemoMode.SCHOOL_NAME,
			departmentId = DemoData.DEPARTMENT_ID,
			klassenIds = listOf(DemoData.CLASS_ID),
			rights = listOf(Right.R_MY_ABSENCES, Right.R_EXCUSE, Right.R_OFFICEHOURS, Right.MESSENGER),
		),
		settings = Settings(showAbsenceReason = true, showAbsenceText = true),
	)

	private fun masterData(data: DemoData) = MasterData(
		timeStamp = Clock.System.now().toEpochMilliseconds(),
		absenceReasons = listOf(
			AbsenceReason(1, data.t("Krank", "Ill"), data.t("Krankheit", "Illness"), true),
			AbsenceReason(2, data.t("Arzt", "Doc"), data.t("Arzttermin", "Doctor’s appointment"), true),
			AbsenceReason(3, data.t("Versp", "Late"), data.t("Verspätung", "Late arrival"), true),
		),
		departments = listOf(Department(DemoData.DEPARTMENT_ID, "GYM", data.t("Gymnasium", "Secondary school"))),
		duties = emptyList(),
		eventReasons = emptyList(),
		eventReasonGroups = emptyList(),
		excuseStatuses = listOf(
			ExcuseStatus(1, "entsch", data.t("entschuldigt", "excused"), excused = true, active = true),
			ExcuseStatus(2, "offen", data.t("noch offen", "pending"), excused = false, active = true),
		),
		holidays = data.holidays.map { Holiday(it.id, it.short, it.long, it.start, it.end) },
		klassen = listOf(
			Klasse(
				DemoData.CLASS_ID, DemoData.CLASS_NAME, data.t("Klasse ${DemoData.CLASS_NAME}", "Class ${DemoData.CLASS_NAME}"), DemoData.DEPARTMENT_ID,
				data.schoolYearStart, data.schoolYearEnd, active = true, displayable = true
			)
		),
		rooms = DemoData.ROOMS.map { Room(it.id, it.short, data.longName(it), DemoData.DEPARTMENT_ID, active = true, displayAllowed = true) },
		subjects = DemoData.SUBJECTS.map {
			Subject(it.id, it.short, data.longName(it), listOf(DemoData.DEPARTMENT_ID), "#000000", it.color, active = true, displayAllowed = true)
		},
		teachers = DemoData.TEACHERS.map {
			Teacher(it.id, it.short, it.firstName, it.lastName, listOf(DemoData.DEPARTMENT_ID), active = true, displayAllowed = true)
		},
		teachingMethods = emptyList(),
		schoolyears = listOf(
			SchoolYear(
				DemoData.SCHOOL_YEAR_ID,
				"${data.schoolYearStart.year}/${data.schoolYearEnd.year}",
				data.schoolYearStart,
				data.schoolYearEnd
			)
		),
		timeGrid = TimeGrid(
			listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).map { day ->
				Day(day, DemoData.UNITS.map { GridUnit(it.label, it.start, it.end) })
			}
		),
	)

	/** Eine „Unterrichts“-ID pro Fach (wie bei WebUntis: die Hausaufgabe gehört zu einem Unterricht). */
	private fun lessonIdFor(subject: DemoData.DemoSubject) = 1000L + subject.id

	private fun lessonFor(subject: DemoData.DemoSubject) = Lesson(
		id = lessonIdFor(subject),
		subjectId = subject.id,
		klassenIds = listOf(DemoData.CLASS_ID),
		teacherIds = listOf(DemoData.teacher(subject.teacher).id),
	)

	private fun homeWork(hw: DemoData.DemoHomework) = HomeWork(
		id = hw.id,
		lessonId = lessonIdFor(hw.subject),
		startDate = hw.assigned,
		endDate = hw.due,
		text = hw.text,
		completed = hw.completed,
		attachments = emptyList(),
	)

	private fun homework(data: DemoData, params: JsonObject): HomeworkResult {
		val start = params.date("startDate")
		val end = params.date("endDate")
		val list = data.homework.filter { hw ->
			(start == null || hw.due >= start) && (end == null || hw.assigned <= end)
		}
		return HomeworkResult(
			homeWorks = list.map(::homeWork),
			lessonsById = list.map { it.subject }.distinct().associate { lessonIdFor(it) to lessonFor(it) },
		)
	}

	private fun exams(data: DemoData) = ExamsResult(
		id = DemoData.STUDENT_ID,
		type = ElementType.STUDENT,
		exams = data.exams.map { exam ->
			val subject = exam.subject
			Exam(
				id = exam.id,
				examType = exam.type,
				startDateTime = exam.date.atTime(DemoData.UNITS[exam.firstUnit].start),
				endDateTime = exam.date.atTime(DemoData.UNITS[exam.lastUnit].end),
				departmentId = DemoData.DEPARTMENT_ID,
				subjectId = subject.id,
				klasseIds = listOf(DemoData.CLASS_ID),
				roomIds = listOf(DemoData.room(subject.room).id),
				teacherIds = listOf(DemoData.teacher(subject.teacher).id),
				name = if (data.english) "${data.longName(subject)} ${exam.type.lowercase()}" else "${exam.type} ${data.longName(subject)}",
				text = exam.text,
			)
		}
	)

	private fun absences(data: DemoData) = StudentAbsencesResult(
		absences = data.absences.map { a ->
			StudentAbsence(
				id = a.id,
				studentId = DemoData.STUDENT_ID,
				klasseId = DemoData.CLASS_ID,
				startDateTime = a.date.atTime(a.start),
				endDateTime = a.date.atTime(a.end),
				owner = false,
				excused = a.excused,
				excuse = a.excuseStatusId?.let { Excuse(id = a.id, excuseStatusId = it, text = null, number = a.id - 300, date = a.date) },
				absenceReasonId = a.reasonId,
				absenceReason = when (a.reasonId) {
					1L -> data.t("Krankheit", "Illness")
					2L -> data.t("Arzttermin", "Doctor’s appointment")
					else -> data.t("Verspätung", "Late arrival")
				},
				text = a.text,
			)
		}
	)

	private fun messagesOfDay(data: DemoData) = MessagesOfDayResult(
		messages = data.messagesOfDay.mapIndexed { index, (subject, body) ->
			MessageOfDay(id = 500L + index, subject = subject, body = body, attachments = emptyList())
		}
	)

	private fun periodData(data: DemoData, params: JsonObject): PeriodDataResult {
		val ids = (params["ttIds"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.longOrNull }
		val result = ids.mapNotNull { ttId ->
			val (date, unitIndex) = DemoData.lessonIdToDate(ttId)
			val lesson = data.lessonsOn(date).firstOrNull { it.unitIndex == unitIndex } ?: return@mapNotNull null
			val start = date.atTime(lesson.unit.start)
			val end = date.atTime(lesson.unit.end)
			val homework = data.homework.filter { it.subject == lesson.subject && (it.due == date || it.assigned == date) }
			ttId to PeriodData(
				ttId = ttId,
				absenceChecked = false,
				studentIds = null,
				absences = null,
				classRegEvents = null,
				exemptions = null,
				prioritizedAttendances = null,
				text = PeriodText(lesson = "", substitution = lesson.text.orEmpty(), info = ""),
				topic = data.topics[lesson.subject.short]
					?.takeIf { lesson.change != DemoData.Change.CANCELLED && date <= data.today }
					?.let { LessonTopic(ttId, it, emptyList(), restDateTime(start), restDateTime(end), 0) },
				homeWorks = homework.map(::homeWork),
				seatingPlan = null,
				classRoles = null,
				can = emptyList(),
			)
		}.toMap()
		return PeriodDataResult(dataByTTId = result, referencedStudents = emptyList())
	}

	// endregion

	// region REST

	private fun rest(data: DemoData, method: String, path: String, query: Map<String, String>): Response {
		val segments = path.trim('/').split('/').filter { it.isNotEmpty() }
		// Pfade wie view/v1/… und view/v2/… gleich behandeln
		val p = if (segments.size >= 2 && segments[0] == "view") segments.drop(2) else segments
		return when {
			p == listOf("app", "data") -> Response(200, appData(data))
			p == listOf("timetable", "entries") -> Response(200, timetableEntries(data, query))
			p == listOf("messages") && method == "GET" -> Response(200, messagesJson(data))
			p == listOf("messages", "sent") -> Response(200, """{"sentMessages":[]}""")
			p == listOf("messages", "drafts") -> Response(200, """{"draftMessages":[]}""")
			p.size == 2 && p[0] == "messages" && p[1].toLongOrNull() != null ->
				data.messages.firstOrNull { it.id == p[1].toLong() }?.let { Response(200, messageJson(data, it, full = true).toString()) }
					?: notFound()
			else -> notFound()
		}
	}

	private fun appData(data: DemoData) = buildJsonObject {
		putJsonObject("currentSchoolYear") {
			put("id", DemoData.SCHOOL_YEAR_ID)
			put("name", "${data.schoolYearStart.year}/${data.schoolYearEnd.year}")
			putJsonObject("dateRange") {
				put("start", data.schoolYearStart.toString())
				put("end", data.schoolYearEnd.toString())
			}
		}
		putJsonObject("tenant") {
			put("id", "1")
			put("displayName", DemoMode.SCHOOL_DISPLAY_NAME)
		}
		putJsonArray("holidays") {
			data.holidays.forEach { h ->
				add(buildJsonObject {
					put("id", h.id)
					put("name", h.short)
					put("longName", h.long)
					put("start", "${h.start}T00:00:00")
					put("end", "${h.end}T23:59:59")
				})
			}
		}
	}.toString()

	private fun timetableEntries(data: DemoData, query: Map<String, String>): String {
		val start = query["start"]?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: data.referenceMonday
		val end = query["end"]?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: start
		val days = mutableListOf<TimetableDay>()
		var date = start
		while (date <= end) {
			val lessons = data.lessonsOn(date)
			days += TimetableDay(
				date = date.toString(),
				status = if (lessons.isEmpty()) "NO_DATA" else "REGULAR",
				gridEntries = lessons.map { gridEntry(data, it) },
			)
			date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
		}
		val response = TimetableEntriesResponse(format = 1, days = days)
		return TimetableEntriesResponse.json.encodeToString(TimetableEntriesResponse.serializer(), response)
	}

	private fun element(type: String, short: String, long: String, status: String = "REGULAR") =
		PositionElement(type = type, status = status, shortName = short, longName = long, displayName = short)

	private fun teacherElement(short: String, status: String = "REGULAR") =
		DemoData.teacher(short).let { element("TEACHER", it.short, "${it.firstName} ${it.lastName}", status) }

	private fun roomElement(data: DemoData, short: String, status: String = "REGULAR") =
		DemoData.room(short).let { element("ROOM", it.short, data.longName(it), status) }

	private fun gridEntry(data: DemoData, lesson: DemoData.DemoLesson): GridEntry {
		val subject = lesson.subject
		val subjectPos = PositionEntry(current = element("SUBJECT", subject.short, data.longName(subject)))
		val classPos = PositionEntry(current = element("CLASS", DemoData.CLASS_NAME, data.t("Klasse ${DemoData.CLASS_NAME}", "Class ${DemoData.CLASS_NAME}")))

		var status = "REGULAR"
		var type = "NORMAL_TEACHING_PERIOD"
		var name: String? = null
		var substitutionText: String? = null
		var teacherPos = PositionEntry(current = teacherElement(subject.teacher))
		var roomPos = PositionEntry(current = roomElement(data, subject.room))

		when (lesson.change) {
			DemoData.Change.NONE -> Unit
			DemoData.Change.CANCELLED -> {
				status = "CANCELLED"
				substitutionText = lesson.text
			}
			DemoData.Change.SUBSTITUTION -> {
				status = "CHANGED"
				substitutionText = lesson.text
				teacherPos = PositionEntry(current = teacherElement("HOF", "ADDED"), removed = teacherElement(subject.teacher, "REMOVED"))
			}
			DemoData.Change.ROOM_CHANGE -> {
				status = "CHANGED"
				substitutionText = lesson.text
				roomPos = PositionEntry(current = roomElement(data, "PC1", "ADDED"), removed = roomElement(data, subject.room, "REMOVED"))
			}
			DemoData.Change.EXAM -> {
				type = "EXAM"
				name = lesson.text
			}
			DemoData.Change.TEACHER_ABSENT -> {
				substitutionText = lesson.text
				teacherPos = PositionEntry(current = null, removed = teacherElement(subject.teacher, "REMOVED"))
			}
		}

		return GridEntry(
			ids = listOf(lesson.id),
			duration = EntryDuration(
				start = restDateTime(lesson.date.atTime(lesson.unit.start)),
				end = restDateTime(lesson.date.atTime(lesson.unit.end)),
			),
			type = type,
			status = status,
			name = name,
			color = subject.color,
			position1 = listOf(teacherPos),
			position2 = listOf(subjectPos),
			position3 = listOf(roomPos),
			position4 = listOf(classPos),
			substitutionText = substitutionText,
		)
	}

	private fun messagesJson(data: DemoData) = buildJsonObject {
		put("incomingMessages", buildJsonArray { data.messages.forEach { add(messageJson(data, it, full = false)) } })
		put("readConfirmationMessages", JsonArray(emptyList()))
	}.toString()

	private fun messageJson(data: DemoData, m: DemoData.DemoMessage, full: Boolean): JsonObject = buildJsonObject {
		put("id", m.id)
		put("subject", m.subject)
		put("contentPreview", m.content.replace('\n', ' ').take(80))
		if (full) put("content", m.content.replace("\n", "<br>")) else put("content", JsonNull)
		putJsonObject("sender") {
			put("userId", m.id)
			put("displayName", m.sender)
		}
		val sent = LocalDate.fromEpochDays(data.today.toEpochDays() - m.daysAgo).atTime(7 + m.daysAgo % 8, 15)
		put("sentDateTime", "${sent}:00".take(19))
		put("allowMessageDeletion", true)
		put("hasAttachments", false)
		put("isMessageRead", m.read)
		put("isReplyAllowed", false)
	}

	// endregion

	private fun restDateTime(dt: LocalDateTime): String = dt.toString().take(16)

	private fun JsonObject.date(key: String): LocalDate? =
		(this[key] as? JsonPrimitive)?.contentOrNull?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

	/** Ein gültig aussehendes, aber unsigniertes Token (nur für die Demo, wird nie an einen Server geschickt). */
	private fun demoJwt(): String {
		val encoder = Base64.getUrlEncoder().withoutPadding()
		val header = encoder.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray())
		val exp = Clock.System.now().epochSeconds + 24 * 3600
		val payload = encoder.encodeToString("""{"tenant_id":"1","sub":"demo","exp":$exp}""".toByteArray())
		return "$header.$payload.ZGVtbw"
	}
}
