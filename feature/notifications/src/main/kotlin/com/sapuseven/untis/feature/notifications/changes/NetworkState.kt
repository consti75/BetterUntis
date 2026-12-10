package com.sapuseven.untis.feature.notifications.changes

import android.content.Context
import android.net.ConnectivityManager
import android.os.PowerManager

/** Netz- und Energiesparzustand für „Echtzeit-Modus nur im WLAN“ (MEGA Untis) */
object NetworkState {
	/** Getaktetes Netz (mobile Daten, Hotspot) – oder gar kein Netz */
	fun isMetered(context: Context): Boolean {
		val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
		return runCatching { cm.isActiveNetworkMetered }.getOrDefault(false)
	}

	fun isPowerSaveMode(context: Context): Boolean =
		context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
}
