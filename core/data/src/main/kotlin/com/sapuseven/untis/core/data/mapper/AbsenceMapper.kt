package com.sapuseven.untis.core.data.mapper

import com.sapuseven.untis.core.api.mobile.model.untis.absence.Excuse
import com.sapuseven.untis.core.api.mobile.model.untis.absence.StudentAbsence
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementKey
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.model.absences.Absence as DomainAbsence
import com.sapuseven.untis.core.model.absences.Excuse as DomainExcuse

internal fun StudentAbsence.toDomain(
	allElements: Map<ElementKey, Element>,
	students: Map<Long, Element>,
	reasonNames: Map<Long, String> = emptyMap(),
	excuseStatuses: Map<Long, Pair<String, Boolean>> = emptyMap(),
) = DomainAbsence(
	id = id,
	text = text,
	absentStudent = students[studentId],
	absentClass = allElements[(ElementKey(klasseId, ElementType.CLASS))],
	startDateTime = startDateTime,
	endDateTime = endDateTime,
	owner = owner,
	excuse = excuse?.toDomain(excused),
	absenceReason = absenceReason,
	// Status der Entschuldigung laut Stammdaten der Schule hat Vorrang (MEGA Untis)
	excused = excuse?.excuseStatusId?.let { excuseStatuses[it]?.second } ?: excused,
	absenceReasonLong = reasonNames[absenceReasonId]?.takeIf { it.isNotBlank() && it != absenceReason },
	excuseStatusName = excuse?.excuseStatusId?.let { excuseStatuses[it]?.first },
)

internal fun Excuse.toDomain(
	excused: Boolean
) = DomainExcuse(
	id = id,
	text = text,
	excused = excused,
	active = true,
	excusedDate = date,
)
