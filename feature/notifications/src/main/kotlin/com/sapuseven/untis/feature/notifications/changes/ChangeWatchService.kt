package com.sapuseven.untis.feature.notifications.changes

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Echtzeit-Modus: Vordergrund-Dienst mit dauerhafter, stummer Benachrichtigung.
 *
 * Jede Prüfung wird über einen exakten Wecker (AlarmManager) ausgelöst, damit sie auch
 * bei ausgeschaltetem Bildschirm pünktlich passiert. Der Dienst selbst hält die App am Leben.
 */
@AndroidEntryPoint
class ChangeWatchService : Service() {
	@Inject
	lateinit var engine: ChangeWatchEngine

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private var checkJob: Job? = null
	private var lastStatus: String? = null

	companion object {
		private const val TAG = "ChangeWatch"
		private const val NOTIFICATION_ID = 7_000_001
		private const val ACTION_CHECK = "de.consti75.stundenplan.CHANGE_WATCH_CHECK"
		private const val ACTION_STOP = "de.consti75.stundenplan.CHANGE_WATCH_STOP"
		private const val REQUEST_ALARM = 7001

		fun start(context: Context) {
			try {
				ContextCompat.startForegroundService(context, Intent(context, ChangeWatchService::class.java).setAction(ACTION_CHECK))
			} catch (e: Exception) {
				// z. B. ForegroundServiceStartNotAllowedException, wenn die App im Hintergrund ist
				Log.w(TAG, "Dienst konnte nicht gestartet werden", e)
				scheduleNext(context, 1.minutes)
			}
		}

		fun stop(context: Context) {
			cancelAlarm(context)
			context.stopService(Intent(context, ChangeWatchService::class.java))
		}

		/**
		 * Abstand bis zur nächsten Prüfung.
		 * Normal: 6–8 Uhr jede Minute, 8–22 Uhr alle 2 Minuten, nachts alle 15 Minuten.
		 * Akku sparen: 6–8 Uhr jede Minute, 8–22 Uhr alle 15 Minuten, nachts jede Stunde.
		 * Nur WLAN, aber gerade mobile Daten/Energiesparmodus ([restricted]): tagsüber alle 30 Minuten, nachts jede Stunde.
		 */
		fun intervalAt(time: LocalTime, batterySaver: Boolean = false, restricted: Boolean = false): Duration = when {
			restricted -> if (time >= LocalTime(6, 0) && time < LocalTime(22, 0)) 30.minutes else 60.minutes
			time >= LocalTime(6, 0) && time < LocalTime(8, 0) -> 1.minutes
			time >= LocalTime(8, 0) && time < LocalTime(22, 0) -> if (batterySaver) 15.minutes else 2.minutes
			else -> if (batterySaver) 60.minutes else 15.minutes
		}

		private fun alarmIntent(context: Context): PendingIntent {
			val intent = Intent(context, ChangeWatchService::class.java).setAction(ACTION_CHECK)
			val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
			return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
				PendingIntent.getForegroundService(context, REQUEST_ALARM, intent, flags)
			else
				PendingIntent.getService(context, REQUEST_ALARM, intent, flags)
		}

		private fun cancelAlarm(context: Context) {
			context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
		}

		/** Zeitpunkt der nächsten Prüfung (Epoch-Millis); nachts wird pünktlich um 6:00 Uhr geweckt. */
		fun nextTriggerAt(delay: Duration? = null, batterySaver: Boolean = false, restricted: Boolean = false): Long {
			val zone = TimeZone.currentSystemDefault()
			val now = Clock.System.now()
			val local = now.toLocalDateTime(zone)
			var next = now + (delay ?: intervalAt(local.time, batterySaver, restricted))
			if (delay == null && local.time < LocalTime(6, 0)) {
				val sixToday = local.date.atTime(6, 0).toInstant(zone)
				if (sixToday < next) next = sixToday
			}
			if (delay == null && local.time >= LocalTime(22, 0)) {
				val sixTomorrow = local.date.plus(1, DateTimeUnit.DAY).atTime(6, 0).toInstant(zone)
				if (sixTomorrow < next) next = sixTomorrow
			}
			return next.toEpochMilliseconds()
		}

		/** Exakter Wecker, der auch im Ruhezustand auslöst (ohne Erlaubnis: so genau wie möglich) */
		fun setAlarm(context: Context, triggerAt: Long, pi: PendingIntent) {
			val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
			try {
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms())
					alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
				else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
					alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
				else
					alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
			} catch (e: SecurityException) {
				alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
			}
		}

		/** Plant die nächste Prüfung über den Dienst (Modus mit Status-Benachrichtigung). */
		fun scheduleNext(context: Context, delay: Duration? = null, batterySaver: Boolean = false, restricted: Boolean = false): Long {
			val triggerAt = nextTriggerAt(delay, batterySaver, restricted)
			setAlarm(context, triggerAt, alarmIntent(context))
			return triggerAt
		}
	}

	override fun onBind(intent: Intent?): IBinder? = null

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		if (intent?.action == ACTION_STOP) {
			ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
			stopSelf()
			return START_NOT_STICKY
		}
		goForeground(lastStatus ?: engine.startingText())

		if (checkJob?.isActive == true) return START_STICKY

		checkJob = scope.launch {
			val users = engine.enabledUsers()
			if (users.isEmpty() || !engine.showStatus()) {
				// ausgeschaltet oder auf den stillen Modus gewechselt
				if (users.isNotEmpty()) ChangeWatchSilent.schedule(this@ChangeWatchService, delay = 5.seconds)
				cancelAlarm(this@ChangeWatchService)
				ServiceCompat.stopForeground(this@ChangeWatchService, ServiceCompat.STOP_FOREGROUND_REMOVE)
				stopSelf()
				return@launch
			}

			val wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
				.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "megauntis:changewatch")
				.apply { acquire(90_000L) }
			try {
				val result = withTimeoutOrNull(75_000L) { engine.check() }
				val time = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
				val hhmm = "%02d:%02d".format(time.hour, time.minute)
				val status = engine.statusText(result, hhmm) + engine.restrictedSuffix()
				lastStatus = status
				engine.saveStatus(status)
			} catch (e: Exception) {
				Log.w(TAG, "Prüfung fehlgeschlagen", e)
				lastStatus = engine.errorText(e.message ?: e::class.simpleName.orEmpty())
			} finally {
				val saver = runCatching { engine.batterySaver() }.getOrDefault(false)
				val restricted = runCatching { engine.restricted() }.getOrDefault(false)
				scheduleNext(this@ChangeWatchService, batterySaver = saver, restricted = restricted)
				goForeground(lastStatus ?: engine.startingText())
				if (wakeLock.isHeld) wakeLock.release()
			}
		}
		return START_STICKY
	}

	private fun goForeground(status: String) {
		val notification = ChangeNotifier.buildServiceNotification(this, status)
		try {
			ServiceCompat.startForeground(
				this,
				NOTIFICATION_ID,
				notification,
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
					ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
				else 0
			)
		} catch (e: Exception) {
			Log.w(TAG, "startForeground fehlgeschlagen", e)
		}
	}

	override fun onDestroy() {
		scope.cancel()
		super.onDestroy()
	}
}
