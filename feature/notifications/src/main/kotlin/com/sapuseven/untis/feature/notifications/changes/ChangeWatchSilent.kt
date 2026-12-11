package com.sapuseven.untis.feature.notifications.changes

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Echtzeit-Modus ohne Dauer-Benachrichtigung (MEGA Untis).
 *
 * Ein exakter Wecker löst [ChangeWatchAlarmReceiver] aus; der startet eine kurze Hintergrund-Aufgabe
 * ([ChangeWatchWorker]), die prüft und den nächsten Wecker stellt. Gleicher Takt wie mit Benachrichtigung.
 */
object ChangeWatchSilent {
	private const val TAG = "ChangeWatch"
	private const val REQUEST_ALARM = 7002
	private const val WORK_NAME = "mega_change_watch_check"

	private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
		context,
		REQUEST_ALARM,
		Intent(context, ChangeWatchAlarmReceiver::class.java),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	fun schedule(context: Context, delay: Duration? = null, batterySaver: Boolean = false, restricted: Boolean = false) {
		ChangeWatchService.setAlarm(context, ChangeWatchService.nextTriggerAt(delay, batterySaver, restricted), alarmIntent(context))
	}

	fun cancel(context: Context) {
		context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
		WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
	}

	/** Prüfung jetzt im Hintergrund starten */
	fun runNow(context: Context) {
		val request = OneTimeWorkRequestBuilder<ChangeWatchWorker>()
			.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
			.build()
		try {
			WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
		} catch (e: Exception) {
			Log.w(TAG, "Prüfung konnte nicht gestartet werden", e)
			schedule(context, 1.minutes)
		}
	}
}

/** Wecker des stillen Echtzeit-Modus */
class ChangeWatchAlarmReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		ChangeWatchSilent.runNow(context)
	}
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChangeWatchEntryPoint {
	fun changeWatchEngine(): ChangeWatchEngine
}

/** Eine Prüfung im stillen Modus; stellt danach den nächsten Wecker. */
class ChangeWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
	private val engine by lazy {
		EntryPointAccessors.fromApplication(applicationContext, ChangeWatchEntryPoint::class.java).changeWatchEngine()
	}

	override suspend fun doWork(): Result {
		val users = engine.enabledUsers()
		if (users.isEmpty()) {
			ChangeWatchSilent.cancel(applicationContext)
			return Result.success()
		}
		if (engine.showStatus()) {
			// auf den Modus mit Benachrichtigung gewechselt
			ChangeWatchService.start(applicationContext)
			return Result.success()
		}
		try {
			val result = withTimeoutOrNull(75_000L) { engine.check() }
			val time = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
			engine.saveStatus(engine.statusText(result, "%02d:%02d".format(time.hour, time.minute)) + engine.restrictedSuffix())
		} catch (e: Exception) {
			Log.w("ChangeWatch", "Prüfung fehlgeschlagen", e)
			engine.saveStatus(engine.errorText(e.message ?: e::class.simpleName.orEmpty()))
		} finally {
			val saver = runCatching { engine.batterySaver() }.getOrDefault(false)
			val restricted = runCatching { engine.restricted() }.getOrDefault(false)
			ChangeWatchSilent.schedule(applicationContext, batterySaver = saver, restricted = restricted)
		}
		return Result.success()
	}

	/** Nur für Android < 12 nötig, wenn die Aufgabe als „eilig“ läuft */
	override suspend fun getForegroundInfo(): ForegroundInfo {
		val notification = ChangeNotifier.buildServiceNotification(applicationContext, engine.checkingText())
		return ForegroundInfo(7_000_002, notification)
	}
}
