package com.sapuseven.untis.feature.notifications.wakeup

import android.content.Context
import com.sapuseven.untis.core.domain.changes.TimetableUpdateListener
import com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmController
import com.sapuseven.untis.core.domain.wakeup.WakeUpAlarmInfo
import com.sapuseven.untis.core.domain.worker.TimetableHandler
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.model.timetable.Timetable
import com.sapuseven.untis.core.model.user.User
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Verbindet den Wecker mit dem Rest der App:
 * - täglicher Stundenplan-Abruf ([TimetableHandler]) stellt den Wecker neu,
 * - Echtzeit-Modus ([TimetableUpdateListener]) stellt ihn neu, wenn sich der Stundenplan ändert,
 * - Einstellungen ([WakeUpAlarmController]).
 */
@Singleton
class WakeUpAlarmControllerImpl @Inject constructor(
	@ApplicationContext private val context: Context,
	private val engine: WakeUpAlarmEngine,
	private val userSettingsDataSource: UserSettingsDataSource,
) : WakeUpAlarmController, TimetableHandler, TimetableUpdateListener {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch { runCatching { engine.rescheduleAll() } }
	}

	override fun nextAlarm(userId: Long): Flow<WakeUpAlarmInfo?> = engine.nextAlarm(userId)

	override fun test(userId: Long) {
		WakeUpAlarmService.test(context, userId)
	}

	override suspend fun isEnabled(user: User): Boolean =
		userSettingsDataSource.getSettings(user.id).first().wakeUpAlarmEnable

	override suspend fun onNewTimetable(user: User, timetable: Timetable) {
		engine.reschedule(user.id)
	}

	override suspend fun onTimetableChanged(userId: Long) {
		if (userSettingsDataSource.getSettings(userId).first().wakeUpAlarmEnable)
			engine.reschedule(userId)
	}
}
