package com.sapuseven.untis.feature.notifications.homework

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Wird vom Wecker (Erinnerungszeit) und nach Neustart/Update aufgerufen:
 * lädt die Hausaufgaben, zeigt fällige Erinnerungen und stellt den nächsten Wecker.
 */
@AndroidEntryPoint
class HomeworkReminderReceiver : BroadcastReceiver() {
	@Inject
	lateinit var engine: HomeworkReminderEngine

	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			HomeworkReminderEngine.ACTION_ALARM,
			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			"android.intent.action.QUICKBOOT_POWERON" -> Unit
			else -> return
		}
		val pending = goAsync()
		CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
			try {
				// Ein Empfänger darf nur ca. 10 Sekunden laufen
				engine.run(loadTimeoutMillis = 7_000)
			} finally {
				pending.finish()
			}
		}
	}
}
