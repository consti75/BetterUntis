package com.sapuseven.untis.core.ui.mega

import androidx.compose.ui.unit.dp
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.sapuseven.untis.core.datastore.model.UserSettings

/** Unter diesem Akkustand (in Prozent) gilt der Akku als niedrig. */
const val MEGA_LOW_BATTERY_PERCENT = 20

/**
 * MEGA Untis: Sollen gerade weniger Effekte gezeigt werden?
 * Ja, wenn der Energiesparmodus des Handys an ist (Einstellung „Effekte im Energiesparmodus
 * reduzieren“, Standard an) oder – falls zusätzlich gewählt – der Akku unter 20 % liegt.
 * Ändert sich der Zustand, passt sich die App sofort an.
 */
@Composable
fun rememberMegaReducedEffects(settings: UserSettings?): Boolean {
	val reduceInPowerSave = settings?.megaPowerSaveReduce ?: true
	val lowBattery = reduceInPowerSave && settings?.megaPowerSaveLowBattery == true

	val context = LocalContext.current
	var powerSave by remember { mutableStateOf(isPowerSaveMode(context)) }
	var batteryLow by remember { mutableStateOf(false) }

	DisposableEffect(context, reduceInPowerSave) {
		if (!reduceInPowerSave) {
			powerSave = false
			return@DisposableEffect onDispose { }
		}
		val receiver = object : BroadcastReceiver() {
			override fun onReceive(c: Context, intent: Intent) {
				powerSave = isPowerSaveMode(c)
			}
		}
		ContextCompat.registerReceiver(
			context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
			ContextCompat.RECEIVER_NOT_EXPORTED
		)
		powerSave = isPowerSaveMode(context)
		onDispose { runCatching { context.unregisterReceiver(receiver) } }
	}

	DisposableEffect(context, lowBattery) {
		if (!lowBattery) {
			batteryLow = false
			return@DisposableEffect onDispose { }
		}
		val receiver = object : BroadcastReceiver() {
			override fun onReceive(c: Context, intent: Intent) {
				batteryLow = isBatteryLow(intent)
			}
		}
		// ACTION_BATTERY_CHANGED ist „sticky“: die Anmeldung liefert sofort den aktuellen Stand
		val sticky = ContextCompat.registerReceiver(
			context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
			ContextCompat.RECEIVER_NOT_EXPORTED
		)
		if (sticky != null) batteryLow = isBatteryLow(sticky)
		onDispose { runCatching { context.unregisterReceiver(receiver) } }
	}

	return reduceInPowerSave && (powerSave || (lowBattery && batteryLow))
}

/**
 * Weniger Effekte: keine Glas-Unschärfe, kürzere Übergänge.
 * Liquid Glass bleibt an, außer es ist fürs Energiesparen abgewählt ([MegaLiquid.inPowerSave]) – viele Handys
 * schalten beim Energiesparen auf dunkel um, und das Glas wirkte dann „im Dunkelmodus kaputt“.
 */
fun MegaDesign.withReducedEffects(reduce: Boolean): MegaDesign = when {
	!reduce -> this
	liquidActive && liquid.inPowerSave -> copy(glassBlurRadius = 0.dp, reducedEffects = true)
	else -> copy(glassBlur = false, reducedEffects = true)
}

private fun isPowerSaveMode(context: Context): Boolean =
	(context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true

private fun isBatteryLow(intent: Intent): Boolean {
	val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
	val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
	if (level < 0 || scale <= 0) return false
	val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
	val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
	return !charging && level * 100 / scale < MEGA_LOW_BATTERY_PERCENT
}
