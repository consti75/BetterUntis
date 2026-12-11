package com.sapuseven.untis.feature.notifications.wakeup

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sapuseven.untis.feature.notifications.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalTime
import java.util.Locale
import javax.inject.Inject

/**
 * Lässt den Wecker klingeln: Ton in Weckerlautstärke (in Schleife) und/oder Vibration,
 * dazu eine Benachrichtigung mit „Schlummern“ und „Ausschalten“.
 * Hört spätestens nach [MAX_RING_MILLIS] von selbst auf.
 */
@AndroidEntryPoint
class WakeUpAlarmService : Service() {
	companion object {
		private const val TAG = "WakeUpAlarm"
		private const val MAX_RING_MILLIS = 10 * 60_000L

		fun test(context: Context, userId: Long) {
			androidx.core.content.ContextCompat.startForegroundService(
				context,
				Intent(context, WakeUpAlarmService::class.java)
					.setAction(WakeUpAlarmEngine.ACTION_RING)
					.putExtra(WakeUpAlarmEngine.EXTRA_USER, userId)
					.putExtra(WakeUpAlarmEngine.EXTRA_TEST, true)
			)
		}
	}

	/** Texte der Wecker-Meldung in der gewählten App-Sprache */
	override fun attachBaseContext(newBase: Context) {
		super.attachBaseContext(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(newBase))
	}

	@Inject
	lateinit var engine: WakeUpAlarmEngine

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
	private var player: MediaPlayer? = null
	private var ringtone: Ringtone? = null
	private var vibrator: Vibrator? = null
	private var timeout: Job? = null
	private var wakeLock: PowerManager.WakeLock? = null
	private var userId: Long = -1
	private var test = false

	override fun onBind(intent: Intent?): IBinder? = null

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		when (intent?.action) {
			WakeUpAlarmEngine.ACTION_RING -> ring(
				intent.getLongExtra(WakeUpAlarmEngine.EXTRA_USER, -1),
				intent.getBooleanExtra(WakeUpAlarmEngine.EXTRA_TEST, false)
			)

			WakeUpAlarmEngine.ACTION_SNOOZE -> finish(snooze = true)
			WakeUpAlarmEngine.ACTION_DISMISS -> finish(snooze = false)
			else -> stopSelf()
		}
		return START_NOT_STICKY
	}

	private fun ring(userId: Long, test: Boolean) {
		stopPlayback()
		this.userId = userId
		this.test = test
		engine.setupChannel()

		val info = if (test) null else engine.ringing(userId)
		if (!test) engine.markRang(userId)

		val lessonText = info?.let {
			val time = String.format(Locale.getDefault(), "%02d:%02d", it.lessonStart.hour, it.lessonStart.minute)
			if (it.subject != null) getString(R.string.feature_notifications_mega_wake_up_text_subject, time, it.subject)
			else getString(R.string.feature_notifications_mega_wake_up_text, time)
		} ?: getString(R.string.feature_notifications_mega_wake_up_text_test)

		startInForeground(buildNotification(lessonText))

		wakeLock = (getSystemService(POWER_SERVICE) as? PowerManager)
			?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MEGAUntis:WakeUpAlarm")
			?.apply { acquire(MAX_RING_MILLIS + 10_000) }

		scope.launch {
			val sound = withContext(Dispatchers.IO) { runCatching { engine.soundFor(userId) }.getOrNull() }
				?: WakeUpAlarmEngine.Sound(sound = true, vibrate = true, snoozeMinutes = 5)
			if (sound.sound) startSound()
			if (sound.vibrate) startVibration()
		}
		timeout?.cancel()
		timeout = scope.launch {
			delay(MAX_RING_MILLIS)
			finish(snooze = false)
		}
	}

	private fun buildNotification(text: String): Notification {
		fun action(action: String, code: Int) = PendingIntent.getService(
			this, code,
			Intent(this, WakeUpAlarmService::class.java).setAction(action),
			PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
		)

		val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
			PendingIntent.getActivity(this, WakeUpAlarmEngine.NOTIFICATION_ID, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		}

		return NotificationCompat.Builder(this, WakeUpAlarmEngine.CHANNEL)
			.setSmallIcon(R.drawable.feature_notifications_clock)
			.setContentTitle(getString(R.string.feature_notifications_mega_wake_up_title))
			.setContentText(text)
			.setCategory(NotificationCompat.CATEGORY_ALARM)
			.setPriority(NotificationCompat.PRIORITY_MAX)
			.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
			.setOngoing(true)
			.setSilent(true)
			.setContentIntent(open)
			.setFullScreenIntent(open, true)
			.setDeleteIntent(action(WakeUpAlarmEngine.ACTION_DISMISS, WakeUpAlarmEngine.NOTIFICATION_ID + 2))
			.addAction(0, getString(R.string.feature_notifications_mega_wake_up_snooze), action(WakeUpAlarmEngine.ACTION_SNOOZE, WakeUpAlarmEngine.NOTIFICATION_ID + 1))
			.addAction(0, getString(R.string.feature_notifications_mega_wake_up_dismiss), action(WakeUpAlarmEngine.ACTION_DISMISS, WakeUpAlarmEngine.NOTIFICATION_ID + 2))
			.build()
	}

	private fun startInForeground(notification: Notification) {
		try {
			ServiceCompat.startForeground(
				this,
				WakeUpAlarmEngine.NOTIFICATION_ID,
				notification,
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
					ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
				else 0
			)
		} catch (e: Exception) {
			Log.e(TAG, "startForeground fehlgeschlagen", e)
		}
	}

	private fun alarmUri(): Uri? =
		RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
			?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
			?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

	private val alarmAttributes = AudioAttributes.Builder()
		.setUsage(AudioAttributes.USAGE_ALARM)
		.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
		.build()

	private fun startSound() {
		val uri = alarmUri() ?: return
		try {
			player = MediaPlayer().apply {
				setAudioAttributes(alarmAttributes)
				setDataSource(this@WakeUpAlarmService, uri)
				isLooping = true
				prepare()
				start()
			}
		} catch (e: Exception) {
			Log.w(TAG, "Weckton konnte nicht abgespielt werden, versuche Klingelton", e)
			player?.release()
			player = null
			ringtone = runCatching {
				RingtoneManager.getRingtone(this, uri)?.apply {
					audioAttributes = alarmAttributes
					if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
					play()
				}
			}.getOrNull()
		}
	}

	@Suppress("DEPRECATION")
	private fun startVibration() {
		val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
			(getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
		else getSystemService(VIBRATOR_SERVICE) as? Vibrator
		vibrator = v ?: return
		val pattern = longArrayOf(0, 800, 700)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
			v.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAttributes)
		else
			v.vibrate(pattern, 0)
	}

	private fun stopPlayback() {
		runCatching { player?.stop() }
		player?.release()
		player = null
		runCatching { ringtone?.stop() }
		ringtone = null
		runCatching { vibrator?.cancel() }
		vibrator = null
	}

	private fun finish(snooze: Boolean) {
		stopPlayback()
		timeout?.cancel()
		val id = userId
		val wasTest = test
		scope.launch {
			withContext(Dispatchers.IO) {
				runCatching {
					when {
						id < 0 || wasTest -> Unit
						snooze -> engine.snooze(id, engine.soundFor(id).snoozeMinutes)
						else -> engine.reschedule(id)
					}
				}.onFailure { Log.w(TAG, "Wecker konnte nicht neu gestellt werden", it) }
			}
			ServiceCompat.stopForeground(this@WakeUpAlarmService, ServiceCompat.STOP_FOREGROUND_REMOVE)
			stopSelf()
		}
	}

	override fun onDestroy() {
		stopPlayback()
		wakeLock?.let { if (it.isHeld) it.release() }
		scope.cancel()
		super.onDestroy()
	}
}
