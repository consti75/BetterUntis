package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.mobile.model.untis.timetable.PeriodData
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.LessonHomework
import com.sapuseven.untis.core.model.timetable.PeriodDetails as DomainPeriodDetails

internal fun PeriodData.toDomain(
	allElements: Map<ElementKey, Element>,
	students: Map<Long, Element>,
) = DomainPeriodDetails(
	absenceChecked = absenceChecked,
	students = studentIds?.mapNotNull { students[it] } ?: emptyList(),
	absences = absences?.map { it.toDomain(allElements, students) } ?: emptyList(),
	topic = topic?.text?.takeIf { it.isNotBlank() },
	homeworks = homeWorks.orEmpty().map {
		LessonHomework(
			id = it.id,
			text = it.text,
			remark = it.remark?.takeIf { r -> r.isNotBlank() },
			assigned = it.startDate,
			due = it.endDate,
			completed = it.completed,
		)
	},
)
