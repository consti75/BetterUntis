package com.sapuseven.untis.feature.notifications.wakeup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Wecker klingelt → Wecker-Dienst starten.
 * Nach Neustart, Zeitänderung oder App-Update → Wecker neu stellen (Android vergisst sie dabei).
 */
@AndroidEntryPoint
class WakeUpAlarmReceiver : BroadcastReceiver() {
	@Inject
	lateinit var engine: WakeUpAlarmEngine

	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			WakeUpAlarmEngine.ACTION_RING -> {
				try {
					ContextCompat.startForegroundService(
						context,
						Intent(context, WakeUpAlarmService::class.java)
							.setAction(WakeUpAlarmEngine.ACTION_RING)
							.putExtra(WakeUpAlarmEngine.EXTRA_USER, intent.getLongExtra(WakeUpAlarmEngine.EXTRA_USER, -1))
					)
				} catch (e: Exception) {
					Log.e("WakeUpAlarm", "Wecker-Dienst konnte nicht gestartet werden", e)
				}
			}

			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			Intent.ACTION_TIME_CHANGED,
			Intent.ACTION_TIMEZONE_CHANGED,
			"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
			"android.intent.action.QUICKBOOT_POWERON" -> {
				val pending = goAsync()
				CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
					try {
						// Ein Empfänger darf nur ca. 10 Sekunden laufen
						engine.rescheduleAll(loadTimeoutMillis = 6_000)
					} finally {
						pending.finish()
					}
				}
			}
		}
	}
}
