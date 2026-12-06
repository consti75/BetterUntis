package com.sapuseven.untis.core.model.timetable

enum class PeriodState {
	REGULAR,
	IRREGULAR,
	CANCELLED,
	EXAM,
	BREAK_SUPERVISION,
	OFFICE_HOUR,
	OFFICE_HOUR_REGISTRATION,

	/** Lehrkraft fehlt, aber (noch) keine Vertretung eingetragen – nur über die neue REST-API. */
	TEACHER_ABSENT,
}
