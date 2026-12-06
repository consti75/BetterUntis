package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.rest.model.TimetableEntriesResponse
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.timetable.InfoTextType
import com.sapuseven.untis.core.model.timetable.PeriodState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Testdaten nach dem Aufbau echter Antworten, mit erfundenen Namen. */
class RestTimetableMapperTest {
	private fun entry(
		status: String,
		type: String = "NORMAL_TEACHING_PERIOD",
		teacher: String = """{"current":{"type":"TEACHER","status":"REGULAR","shortName":"AbcD","longName":"Abc"},"removed":null}""",
		room: String = """{"current":{"type":"ROOM","status":"REGULAR","shortName":"R1","longName":"R1"},"removed":null}""",
		extra: String = "",
	) = """
		{"ids":[${(1000..9999).random()}],"duration":{"start":"2026-12-07T08:00","end":"2026-12-07T09:35"},
		 "type":"$type","status":"$status","statusDetail":null,"color":"bfc8cf","icons":[],
		 "position1":[$teacher],
		 "position2":[{"current":{"type":"SUBJECT","status":"REGULAR","shortName":"M","longName":"Mathematik"},"removed":null}],
		 "position3":[$room],"position4":null,
		 "texts":[],"lessonText":"","lessonInfo":null,"substitutionText":"" $extra}
	""".trimIndent()

	private fun map(vararg entries: String) = RestTimetableMapper.toPeriods(
		TimetableEntriesResponse.parse("""{"format":1,"days":[{"date":"2026-12-07","gridEntries":[${entries.joinToString()}]}],"errors":[]}"""),
		emptyList()
	)

	@Test
	fun regular() {
		val p = map(entry("REGULAR")).single()
		assertEquals(emptyList(), p.states)
		assertEquals("#bfc8cf", p.backColor)
		assertEquals(listOf("AbcD", "M", "R1"), p.elements.map { it.shortName })
		assertEquals(8, p.startDateTime.hour)
		assertEquals(35, p.endDateTime.minute)
	}

	@Test
	fun cancelled() {
		assertEquals(listOf(PeriodState.CANCELLED), map(entry("CANCELLED")).single().states)
	}

	@Test
	fun exam_withRoomChange() {
		val room = """{"current":{"type":"ROOM","status":"ADDED","shortName":"K1","longName":"Klausurraum"},
			"removed":{"type":"ROOM","status":"REMOVED","shortName":"R1","longName":"R1"}}"""
		val p = map(entry("CHANGED", type = "EXAM", room = room, extra = ""","lessonInfo2":"x"""")).single()
		assertTrue(PeriodState.EXAM in p.states)
		assertTrue(PeriodState.IRREGULAR in p.states)
		val rooms = p.elements.filter { it.type == ElementType.ROOM }
		assertEquals(listOf("K1" to false, "R1" to true), rooms.map { it.shortName to it.replaced })
	}

	@Test
	fun substitution_isIrregularNotAbsent() {
		val teacher = """{"current":{"type":"TEACHER","status":"ADDED","shortName":"NeuX","longName":"Neu"},
			"removed":{"type":"TEACHER","status":"REMOVED","shortName":"AltY","longName":"Alt"}}"""
		val p = map(entry("CHANGED", teacher = teacher)).single()
		assertEquals(listOf(PeriodState.IRREGULAR), p.states)
	}

	@Test
	fun teacherRemovedWithoutSubstitute_isTeacherAbsent() {
		val teacher = """{"current":null,"removed":{"type":"TEACHER","status":"REMOVED","shortName":"AltY","longName":"Alt"}}"""
		val p = map(entry("CHANGED", teacher = teacher)).single()
		assertTrue(PeriodState.TEACHER_ABSENT in p.states)
		assertEquals(true, p.elements.single { it.type == ElementType.TEACHER }.replaced)
	}

	@Test
	fun additional_isIrregular() {
		assertEquals(listOf(PeriodState.IRREGULAR), map(entry("ADDITIONAL", type = "ADDITIONAL_PERIOD")).single().states)
	}

	@Test
	fun texts_areCollectedWithoutDuplicates() {
		val json = entry("REGULAR").replace(
			""""texts":[],"lessonText":"","lessonInfo":null,"substitutionText":""""",
			""""texts":[{"type":"LESSON_INFO","text":"KA M"}],"lessonText":"","lessonInfo":"KA M","substitutionText":"Raum getauscht""""
		)
		val p = map(json).single()
		assertEquals(
			listOf(InfoTextType.SUBSTITUTION_INFO to "Raum getauscht", InfoTextType.LESSON_INFO to "KA M"),
			p.infoTexts.map { it.type to it.text }
		)
	}

	@Test
	fun unknownFields_doNotBreakParsing() {
		val p = map(entry("REGULAR", extra = ""","brandNewField":{"a":[1,2]}""")).single()
		assertEquals(3, p.elements.size)
	}
}
