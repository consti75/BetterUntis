package com.sapuseven.untis.feature.notifications.notes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Wecker für Notiz-Erinnerungen; nach Neustart/Update werden sie neu gestellt (MEGA Untis) */
@AndroidEntryPoint
class LessonNoteReminderReceiver : BroadcastReceiver() {
	@Inject
	lateinit var engine: LessonNoteReminderEngine

	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			LessonNoteReminderEngine.ACTION_ALARM,
			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			"android.intent.action.QUICKBOOT_POWERON" -> Unit
			else -> return
		}
		val pending = goAsync()
		CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
			try {
				engine.run()
			} finally {
				pending.finish()
			}
		}
	}
}
