package com.sapuseven.untis.core.data.demo

import com.sapuseven.untis.core.api.mobile.client.base.BaseHttpClientConfig
import com.sapuseven.untis.core.api.mobile.client.jsonrpc.AbsenceJsonrpcApi
import com.sapuseven.untis.core.api.mobile.client.jsonrpc.ClassRegJsonrpcApi
import com.sapuseven.untis.core.api.mobile.client.jsonrpc.MessagesJsonrpcApi
import com.sapuseven.untis.core.api.mobile.client.jsonrpc.TimetableJsonrpcApi
import com.sapuseven.untis.core.api.mobile.client.jsonrpc.UserDataJsonrpcApi
import com.sapuseven.untis.core.api.mobile.model.untis.enumeration.ElementType
import com.sapuseven.untis.core.api.rest.Jwt
import com.sapuseven.untis.core.api.rest.UntisRestRawClient
import com.sapuseven.untis.core.api.rest.UntisWebSessionAuth
import com.sapuseven.untis.core.api.rest.model.MessagesResponse
import com.sapuseven.untis.core.api.rest.model.TimetableEntriesResponse
import com.sapuseven.untis.core.data.mapper.RestTimetableMapper
import com.sapuseven.untis.core.data.repository.UntisDirectMessageRepository
import com.sapuseven.untis.core.data.repository.HolidayRepositoryImpl
import com.sapuseven.untis.core.model.demo.DemoMode
import com.sapuseven.untis.core.model.timetable.PeriodState
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DemoServerTest {
	private val factory = DemoAwareEngineFactory(CIO)
	private val config = BaseHttpClientConfig(Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true })::apply
	private val api = DemoMode.school.api
	private val today = DemoData().today

	@Test
	fun loginAndUserData() = runBlocking<Unit> {
		val userApi = UserDataJsonrpcApi(factory, config)
		assertEquals("DEMOSECRET", userApi.getAppSharedSecret(api.jsonRpc, DemoMode.USERNAME, DemoMode.PASSWORD, null))
		val userData = userApi.getUserData(api.jsonRpc, DemoMode.USERNAME, "DEMOSECRET")
		assertEquals("Max Muster", userData.userData.displayName)
		assertEquals(13, userData.masterData.subjects.size)
		assertEquals(5, userData.masterData.timeGrid?.days?.size)
		assertTrue(userData.masterData.holidays.orEmpty().isNotEmpty())
	}

	@Test
	fun homeworkExamsAbsencesMessages() = runBlocking<Unit> {
		val classReg = ClassRegJsonrpcApi(factory, config)
		val homework = classReg.getHomework(api.jsonRpc, DemoData.STUDENT_ID, ElementType.STUDENT, today, today.plus(DatePeriod(days = 30)), "demo", "DEMOSECRET")
		assertTrue(homework.homeWorks.size >= 4, "Hausaufgaben: ${homework.homeWorks.size}")
		homework.homeWorks.forEach { assertNotNull(homework.lessonsById[it.lessonId]) }

		val exams = classReg.getExams(api.jsonRpc, DemoData.STUDENT_ID, ElementType.STUDENT, today, today.plus(DatePeriod(days = 30)), "demo", "DEMOSECRET")
		assertTrue(exams.exams.isNotEmpty())

		val absences = AbsenceJsonrpcApi(factory, config).getStudentAbsences(api.jsonRpc, today.plus(DatePeriod(years = -1)), today, true, true, "demo", "DEMOSECRET")
		assertTrue(absences.absences.all { it.studentId == DemoData.STUDENT_ID })

		val messages = MessagesJsonrpcApi(factory, config).getMessagesOfDay(api.jsonRpc, today, "demo", "DEMOSECRET")
		assertEquals(2, messages.messages.size)
	}

	@Test
	fun periodDataHasTopic() = runBlocking<Unit> {
		val data = DemoData()
		val lesson = generateSequence(data.today) { it.plus(DatePeriod(days = -1)) }
			.take(14).flatMap { data.lessonsOn(it) }.first { it.change == DemoData.Change.NONE }
		val result = TimetableJsonrpcApi(factory, config).getPeriodData(api.jsonRpc, setOf(lesson.id), "demo", "DEMOSECRET")
		assertNotNull(result.dataByTTId[lesson.id]?.topic)
	}

	@Test
	fun restLoginAndTimetable() = runBlocking<Unit> {
		val engine = factory.create()
		val cookies = AcceptAllCookiesStorage()
		val client = HttpClient(engine) {
			expectSuccess = false
			install(HttpCookies) { storage = cookies }
		}
		val token = UntisWebSessionAuth(client, cookies).obtainToken(api.jsonRpc, api.base, DemoMode.SCHOOL_NAME, "demo", "DEMOSECRET").token
		assertNotNull(token)
		assertNotNull(Jwt.expiresAtEpochSeconds(token))

		val rest = UntisRestRawClient(client, api.rest) { token }
		val holidays = HolidayRepositoryImpl.parseAppDataHolidays(rest.getAppData().body)
		assertEquals(6, holidays.size)

		val data = DemoData()
		val monday = data.referenceMonday
		val response = rest.getTimetableEntries(monday.toString(), monday.plus(DatePeriod(days = 4)).toString(), DemoData.STUDENT_ID)
		assertEquals(200, response.status)
		val periods = RestTimetableMapper.toPeriods(TimetableEntriesResponse.parse(response.body), emptyList())
		// Ferien können mitten in der Woche beginnen (z. B. Weihnachten) – nur volle Schulwochen voll prüfen
		val schoolDays = (0..4).count { !data.isHoliday(monday.plus(DatePeriod(days = it))) }
		if (schoolDays in 1..4) assertTrue(periods.size >= schoolDays * 5, "Stunden: ${periods.size} an $schoolDays Schultagen")
		if (schoolDays == 5) {
			assertTrue(periods.size >= 25, "Stunden: ${periods.size}")
			assertTrue(periods.any { PeriodState.CANCELLED in it.states })
			assertTrue(periods.any { PeriodState.EXAM in it.states })
			assertTrue(periods.any { PeriodState.IRREGULAR in it.states })
			assertTrue(periods.any { PeriodState.TEACHER_ABSENT in it.states })
		}

		val inbox = rest.get(listOf("view", "v1", "messages"))
		val parsed = UntisDirectMessageRepository.json.decodeFromString(MessagesResponse.serializer(), inbox.body)
		assertEquals(3, parsed.incomingMessages?.size)
		assertEquals(404, rest.get(listOf("view", "v1", "something", "else")).status)
		client.close()
	}

	/** Echte Anfragen (nicht Demo) müssen weiterhin ganz normal über das Netzwerk gehen. */
	@Test
	fun realRequestsStillGoToNetwork() = runBlocking<Unit> {
		val server = ServerSocket(0)
		thread {
			server.accept().use { socket ->
				val reader = socket.getInputStream().bufferedReader()
				while (reader.readLine()?.isNotEmpty() == true) { /* Kopfzeilen überspringen */ }
				socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 4\r\nConnection: close\r\n\r\necht".toByteArray())
				socket.getOutputStream().flush()
			}
		}
		try {
			val client = HttpClient(factory)
			assertEquals("echt", client.get("http://127.0.0.1:${server.localPort}/hello").bodyAsText())
			client.close()
		} finally {
			server.close()
		}
	}

	@Test
	fun demoDataIsAlwaysCurrent() {
		// Beliebige Tage im Jahr: es gibt immer Hausaufgaben in der Zukunft
		listOf(LocalDate(2026, 12, 10), LocalDate(2027, 3, 1), LocalDate(2027, 6, 20), LocalDate(2026, 9, 20)).forEach { day ->
			val data = DemoData(day)
			assertTrue(data.homework.any { it.due >= day }, "Hausaufgaben am $day")
			assertTrue(data.lessonsBetween(day, day.plus(DatePeriod(days = 20))).isNotEmpty(), "Stunden nach $day")
		}
	}

	@Test
	fun englishTexts() {
		val en = DemoData(LocalDate(2026, 12, 10), english = true)
		assertEquals("Maths", en.longName(DemoData.subject("M")))
		assertTrue(en.homework.first().text.startsWith("Book"))
		val de = DemoData(LocalDate(2026, 12, 10), english = false)
		assertEquals("Mathematik", de.longName(DemoData.subject("M")))
	}
}
