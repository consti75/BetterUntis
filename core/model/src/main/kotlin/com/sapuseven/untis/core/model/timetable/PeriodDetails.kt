package com.sapuseven.untis.core.model.timetable

import com.sapuseven.untis.core.model.absences.Absence

data class PeriodDetails(
	val absenceChecked: Boolean,
	val students: List<Element> = emptyList(),
	val absences: List<Absence> = emptyList(),
	/** Lehrstoff (MEGA Untis) */
	val topic: String? = null,
	/** Hausaufgaben dieser Stunde (MEGA Untis) */
	val homeworks: List<LessonHomework> = emptyList(),
	//val classRegEvents: List<ClassRegEvent>?,
	//val exemptions: List<StudentExemption>?,
	//val prioritizedAttendances: List<PrioritizedAttendance>?,
	//val text: PeriodText?,
	//val topic: LessonTopic?,
	//val homeWorks: List<HomeWork>?,
	//val seatingPlan: SeatingPlan?,
	//val classRoles: List<ClassRole>?,
	//val channel: MessengerChannel? = null,
	//val can: List<com.sapuseven.untis.core.api.mobile.model.untis.enumeration.PeriodRight>
)
