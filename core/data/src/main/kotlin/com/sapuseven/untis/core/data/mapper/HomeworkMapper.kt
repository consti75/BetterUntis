package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.mobile.model.untis.classreg.HomeWork
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.api.mobile.model.untis.timetable.Lesson
import com.sapuseven.untis.core.model.timetable.Homework as DomainHomework

internal fun HomeWork.toDomain(
	allElements: Map<ElementKey, Element>,
	lessonsById: Map<Long, Lesson> = emptyMap(),
): DomainHomework {
	// Das Fach steht nicht direkt an der Hausaufgabe, sondern an der zugehörigen Unterrichtsstunde
	val lesson = lessonsById[lessonId]
	return DomainHomework(
		id = id,
		text = text,
		subject = lesson?.let { allElements[ElementKey(it.subjectId, ElementType.SUBJECT)] },
		teachers = lesson?.teacherIds.orEmpty().mapNotNull { allElements[ElementKey(it, ElementType.TEACHER)] },
		remark = remark?.takeIf { it.isNotBlank() },
		startDate = startDate,
		endDate = endDate,
		attachments = attachments.map { it.toDomain() },
		completed = completed,
	)
}

/* internal fun Exam.toDomain(
	allElements: Map<ElementKey, Element>
) = DomainExam(
	id = id,
	type = examType,
	startDateTime = startDateTime,
	endDateTime = endDateTime,
	subject = allElements[ElementKey(subjectId, ElementType.SUBJECT)],
	classes = klasseIds.mapNotNull { allElements[ElementKey(it, ElementType.CLASS)] },
	rooms = roomIds.mapNotNull { allElements[ElementKey(it, ElementType.ROOM)] },
	teachers = teacherIds.mapNotNull { allElements[ElementKey(it, ElementType.TEACHER)] },
	//invigilators = invigilators,
	name = name,
	text = text,
)*/
