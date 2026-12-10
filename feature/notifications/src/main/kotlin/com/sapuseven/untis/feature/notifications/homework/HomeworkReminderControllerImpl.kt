package com.sapuseven.untis.feature.notifications.homework

import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeworkReminderControllerImpl @Inject constructor(
	private val engine: HomeworkReminderEngine,
) : HomeworkReminderController {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch {
			engine.setupChannel()
			runCatching { engine.run() }
		}
	}

	override fun sendTestNotification() {
		val tomorrow = Clock.System.todayIn(TimeZone.currentSystemDefault()).plus(DatePeriod(days = 1))
		engine.show(
			HomeworkReminderEngine.Entry(
				userId = 0, id = 0, subjectShort = "D", subjectLong = "Deutsch",
				text = "S. 127, Aufgabe 9 (Test-Benachrichtigung)", due = tomorrow.toString(), completed = false
			),
			daysLeft = 1
		)
	}

	override fun sendTestExamNotification() {
		val inThreeDays = Clock.System.todayIn(TimeZone.currentSystemDefault()).plus(DatePeriod(days = 3))
		engine.show(
			HomeworkReminderEngine.Entry(
				userId = 0, id = 0, subjectShort = "M", subjectLong = "Mathematik",
				text = "Bruchrechnung (Test-Benachrichtigung)", due = inThreeDays.toString(), completed = false,
				kind = HomeworkReminderEngine.KIND_EXAM, title = "Klassenarbeit / Test"
			),
			daysLeft = 3
		)
	}
}
