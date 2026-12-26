package com.sapuseven.untis.core.data.repository

import com.sapuseven.untis.core.domain.grades.GradeScale
import com.sapuseven.untis.core.domain.grades.scaleOf
import com.sapuseven.untis.core.domain.grades.withMain
import com.sapuseven.untis.core.domain.grades.withScale
import com.sapuseven.untis.core.domain.region.HalfYearPeriod
import com.sapuseven.untis.core.model.grades.GradeBook
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Gespeicherte Noten älterer Versionen müssen lesbar bleiben */
class GradeBookFileTest {
	private val points = GradeScale.POINTS

	@Test
	fun oldFilesStillLoad() {
		val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
		val old = """{"grades":[{"id":1,"subject":"M","type":"ORAL","value":2.25,"date":"2026-10-01"}],"mainSubjects":{"M":true}}"""
		val book = json.decodeFromString(GradeBook.serializer(), old)
		assertFalse(book.grades.single().points)
		assertEquals(GradeScale.NOTES, book.scaleOf(2026))
		val changed = book.withScale(2026, points, 2026).withMain(points, HalfYearPeriod(2026, 1), "M", false)
		assertEquals(changed, json.decodeFromString(GradeBook.serializer(), json.encodeToString(GradeBook.serializer(), changed)))
	}
}
