package com.sapuseven.untis.feature.notifications.changes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Startet den Echtzeit-Modus nach einem Neustart des Handys oder einem App-Update wieder. */
class ChangeWatchBootReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			Intent.ACTION_BOOT_COMPLETED,
			Intent.ACTION_MY_PACKAGE_REPLACED,
			"android.intent.action.QUICKBOOT_POWERON" -> {
				// Der Dienst prüft selbst, ob der stille Modus gewählt ist, und wechselt dann dorthin
				ChangeWatchService.start(context)
			}
		}
	}
}
