package com.sapuseven.untis.feature.notifications.homework

import com.sapuseven.untis.core.ui.utils.AppLanguage
import com.sapuseven.untis.feature.notifications.R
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
	@dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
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
		val res = AppLanguage.localized(context)
		val tomorrow = Clock.System.todayIn(TimeZone.currentSystemDefault()).plus(DatePeriod(days = 1))
		engine.show(
			HomeworkReminderEngine.Entry(
				userId = 0, id = 0, subjectShort = "D", subjectLong = res.getString(R.string.feature_notifications_mega_test_homework_subject),
				text = res.getString(R.string.feature_notifications_mega_test_homework_text), due = tomorrow.toString(), completed = false
			),
			daysLeft = 1
		)
	}

	override fun sendTestExamNotification() {
		val res = AppLanguage.localized(context)
		val inThreeDays = Clock.System.todayIn(TimeZone.currentSystemDefault()).plus(DatePeriod(days = 3))
		engine.show(
			HomeworkReminderEngine.Entry(
				userId = 0, id = 0, subjectShort = "M", subjectLong = res.getString(R.string.feature_notifications_mega_test_exam_subject),
				text = res.getString(R.string.feature_notifications_mega_test_exam_text), due = inThreeDays.toString(), completed = false,
				kind = HomeworkReminderEngine.KIND_EXAM, title = res.getString(R.string.feature_notifications_mega_exam_type_written)
			),
			daysLeft = 3
		)
	}
}
