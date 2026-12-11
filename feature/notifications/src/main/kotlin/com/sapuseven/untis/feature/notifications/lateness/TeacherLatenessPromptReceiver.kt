package com.sapuseven.untis.feature.notifications.lateness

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
 * Stunde beginnt → nachfragen; „Jetzt da“ → speichern.
 * Nicht von außen erreichbar (nur die eigenen Wecker und Benachrichtigungs-Knöpfe).
 */
@AndroidEntryPoint
class TeacherLatenessPromptReceiver : BroadcastReceiver() {
	@Inject
	lateinit var engine: TeacherLatenessPromptEngine

	override fun onReceive(context: Context, intent: Intent) {
		val userId = intent.getLongExtra(TeacherLatenessPromptEngine.EXTRA_USER, -1)
		val periodId = intent.getLongExtra(TeacherLatenessPromptEngine.EXTRA_PERIOD, -1)
		val pending = goAsync()
		CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
			try {
				// Ein Empfänger darf nur ca. 10 Sekunden laufen
				when (intent.action) {
					TeacherLatenessPromptEngine.ACTION_PROMPT -> if (userId >= 0) engine.onPrompt(userId)
					TeacherLatenessPromptEngine.ACTION_ARRIVED -> if (userId >= 0) engine.onArrived(userId, periodId)
					TeacherLatenessPromptEngine.ACTION_SKIP -> if (userId >= 0) engine.onSkip(userId, periodId.takeIf { it >= 0 })
				}
			} catch (_: Exception) {
			} finally {
				pending.finish()
			}
		}
	}
}

/** Nach Neustart, Zeitänderung oder App-Update → Nachfragen neu planen (Android vergisst Wecker dabei) */
@AndroidEntryPoint
class TeacherLatenessBootReceiver : BroadcastReceiver() {
	@Inject
	lateinit var engine: TeacherLatenessPromptEngine

	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			Intent.ACTION_TIME_CHANGED,
			Intent.ACTION_TIMEZONE_CHANGED,
			"android.intent.action.QUICKBOOT_POWERON" -> Unit
			else -> return
		}
		val pending = goAsync()
		CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
			try {
				engine.rescheduleAll(loadTimeoutMillis = 6_000)
			} catch (_: Exception) {
			} finally {
				pending.finish()
			}
		}
	}
}
