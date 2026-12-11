package com.sapuseven.untis.feature.notifications.changes

import com.sapuseven.untis.core.ui.utils.AppLanguage
import com.sapuseven.untis.feature.notifications.R
import android.content.Context
import com.sapuseven.untis.core.domain.changes.ChangeWatchController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChangeWatchControllerImpl @Inject constructor(
	@ApplicationContext private val context: Context,
	private val engine: ChangeWatchEngine,
) : ChangeWatchController {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch {
			if (engine.enabledUsers().isNotEmpty()) {
				ChangeNotifier.setupChannels(context)
				if (engine.showStatus()) {
					ChangeWatchSilent.cancel(context)
					ChangeWatchService.start(context)
				} else {
					// still: keine Dauer-Benachrichtigung, Prüfungen über Wecker + Hintergrund-Aufgabe
					ChangeWatchService.stop(context)
					ChangeWatchSilent.schedule(context, delay = kotlin.time.Duration.parse("5s"))
				}
			} else {
				ChangeWatchService.stop(context)
				ChangeWatchSilent.cancel(context)
				engine.resetSnapshots()
			}
		}
	}

	override suspend fun checkNow(): String = withContext(Dispatchers.IO) {
		val result = engine.check()
		if (result.ok) AppLanguage.localized(context).getString(
			R.string.feature_notifications_mega_change_checked_range, result.message, ChangeWatchEngine.DAYS_AHEAD
		) else result.message
	}

	override fun lastStatus(): String? = engine.lastStatus()

	override fun sendTestNotification() {
		val res = AppLanguage.localized(context)
		val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
		val tomorrow = LocalDateTime(now.date.plus(DatePeriod(days = 1)), LocalTime(9, 40))
		val lesson = LessonState(
			key = "test", start = tomorrow, end = tomorrow,
			subject = "GE", subjectLong = res.getString(R.string.feature_notifications_mega_change_test_subject), teachers = emptyList(), rooms = listOf("A104"),
			cancelled = true, exam = false, teacherAbsent = false, irregular = false, info = emptyList()
		)
		ChangeNotifier.notifyChanges(
			context, 0L,
			listOf(
				LessonChange(
					lesson,
					res.getString(R.string.feature_notifications_mega_change_test_headline),
					listOf(res.getString(R.string.feature_notifications_mega_change_test_detail)),
					LessonChange.Kind.CANCELLED
				)
			),
			null, now
		)
	}
}
