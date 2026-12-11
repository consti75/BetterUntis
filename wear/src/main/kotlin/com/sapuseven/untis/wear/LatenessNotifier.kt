package com.sapuseven.untis.wear

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.sapuseven.untis.core.model.wear.WearLateness
import com.sapuseven.untis.core.model.wear.WearLatenessDone
import com.sapuseven.untis.core.model.wear.WearLatenessPrompt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * MEGA Untis: Nachfrage „Ist die Lehrkraft schon da?“ direkt auf der Uhr.
 *
 * Das Handy schickt die Nachfrage zu Stundenbeginn; die Uhr vibriert kurz und zeigt
 * „Jetzt da“ und „Nicht erfassen“. Die Antwort (mit dem Zeitpunkt des Tippens) geht als
 * Datenelement ans Handy – das kommt auch an, wenn die Verbindung kurz weg war.
 * Gespeichert wird nur auf dem Handy; die Uhr zeigt danach kurz das Ergebnis.
 */
object LatenessNotifier {
	private const val TAG = "MegaWatchLateness"
	private const val CHANNEL = "mega_teacher_lateness"
	private const val NOTIFICATION_BASE = 7_800_000
	private const val REQUEST_BASE = 7_700_000
	const val ACTION_ARRIVED = "com.sapuseven.untis.wear.LATENESS_ARRIVED"
	const val ACTION_SKIP = "com.sapuseven.untis.wear.LATENESS_SKIP"
	const val EXTRA_USER = "userId"
	const val EXTRA_PERIOD = "periodId"
	const val EXTRA_SAVING = "saving"

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	private fun notificationId(userId: Long) = NOTIFICATION_BASE + (userId % 99_999).toInt()

	/** Darf die Uhr-App gerade Benachrichtigungen zeigen? */
	fun canNotify(context: Context): Boolean {
		val nm = context.getSystemService(NotificationManager::class.java) ?: return false
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
			context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
		) return false
		if (!nm.areNotificationsEnabled()) return false
		val channel = nm.getNotificationChannel(CHANNEL)
		return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
	}

	private fun setupChannel(context: Context) {
		val nm = context.getSystemService(NotificationManager::class.java) ?: return
		// Kurz vibrieren, kein Ton: man sitzt dabei im Unterricht
		val channel = NotificationChannel(
			CHANNEL,
			context.getString(R.string.lateness_channel),
			NotificationManager.IMPORTANCE_HIGH
		).apply {
			description = context.getString(R.string.lateness_channel_desc)
			setSound(null, null)
			enableVibration(true)
			vibrationPattern = longArrayOf(0, 200, 120, 200)
		}
		nm.createNotificationChannel(channel)
	}

	/** Nachfrage zeigen; false = geht nicht (dann zeigt das Handy seine eigene auf der Uhr) */
	fun showPrompt(context: Context, prompt: WearLatenessPrompt): Boolean {
		if (!canNotify(context)) return false
		setupChannel(context)
		val remaining = prompt.endMillis - System.currentTimeMillis()
		if (remaining <= 0) return true
		val notification = Notification.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.ic_school)
			.setContentTitle(prompt.title)
			.setContentText(prompt.text)
			.setStyle(Notification.BigTextStyle().bigText(prompt.text))
			.setCategory(Notification.CATEGORY_REMINDER)
			.setOnlyAlertOnce(true)
			// Minuten seit Stundenbeginn
			.setWhen(prompt.startMillis)
			.setShowWhen(true)
			.setUsesChronometer(true)
			.setTimeoutAfter(remaining.coerceAtLeast(60_000L))
			.setContentIntent(openApp(context))
			.addAction(action(context, ACTION_ARRIVED, prompt, prompt.arrivedLabel))
			.addAction(action(context, ACTION_SKIP, prompt, prompt.skipLabel))
			.build()
		return runCatching {
			context.getSystemService(NotificationManager::class.java)?.notify(notificationId(prompt.userId), notification)
		}.isSuccess
	}

	/** Ergebnis vom Handy: kurz „Gespeichert …“ zeigen oder die Nachfrage entfernen */
	fun showDone(context: Context, done: WearLatenessDone) {
		val nm = context.getSystemService(NotificationManager::class.java) ?: return
		if (!done.saved || !canNotify(context)) {
			nm.cancel(notificationId(done.userId))
			return
		}
		setupChannel(context)
		val notification = Notification.Builder(context, CHANNEL)
			.setSmallIcon(R.drawable.ic_school)
			.setContentTitle(done.title)
			.apply { if (done.text.isNotEmpty()) setContentText(done.text) }
			.setOnlyAlertOnce(true)
			.setAutoCancel(true)
			.setTimeoutAfter(20_000L)
			.setContentIntent(openApp(context))
			.build()
		runCatching { nm.notify(notificationId(done.userId), notification) }
	}

	/** Tipp auf einen Knopf: sofort Rückmeldung zeigen, dann die Antwort ans Handy schicken */
	fun onAction(context: Context, intent: Intent, pending: BroadcastReceiver.PendingResult) {
		val userId = intent.getLongExtra(EXTRA_USER, -1)
		val periodId = intent.getLongExtra(EXTRA_PERIOD, -1)
		val arrived = intent.action == ACTION_ARRIVED
		val at = System.currentTimeMillis()
		if (userId < 0 || periodId < 0) return pending.finish()
		val nm = context.getSystemService(NotificationManager::class.java)
		if (arrived) {
			// Leise Zwischenmeldung, bis das Handy das Ergebnis schickt
			val notification = Notification.Builder(context, CHANNEL)
				.setSmallIcon(R.drawable.ic_school)
				.setContentTitle(intent.getStringExtra(EXTRA_SAVING).orEmpty())
				.setOnlyAlertOnce(true)
				.setAutoCancel(true)
				.setTimeoutAfter(2 * 60_000L)
				.build()
			runCatching { nm?.notify(notificationId(userId), notification) }
		} else {
			nm?.cancel(notificationId(userId))
		}
		val app = context.applicationContext
		scope.launch {
			try {
				val request = PutDataMapRequest.create(WearLateness.answerPath(userId, periodId)).apply {
					dataMap.putLong(WearLateness.KEY_USER, userId)
					dataMap.putLong(WearLateness.KEY_PERIOD, periodId)
					dataMap.putBoolean(WearLateness.KEY_ARRIVED, arrived)
					dataMap.putLong(WearLateness.KEY_AT, at)
				}.asPutDataRequest().setUrgent()
				Tasks.await(Wearable.getDataClient(app).putDataItem(request), 8, TimeUnit.SECONDS)
			} catch (e: Exception) {
				Log.w(TAG, "Antwort konnte nicht gespeichert werden", e)
			} finally {
				pending.finish()
			}
		}
	}

	private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
		context,
		REQUEST_BASE + 199_999,
		Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
		PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
	)

	private fun action(context: Context, action: String, prompt: WearLatenessPrompt, label: String): Notification.Action {
		val intent = PendingIntent.getBroadcast(
			context,
			REQUEST_BASE + (if (action == ACTION_ARRIVED) 100_000 else 200_000) + (prompt.userId % 99_999).toInt(),
			Intent(context, LatenessActionReceiver::class.java)
				.setAction(action)
				.putExtra(EXTRA_USER, prompt.userId)
				.putExtra(EXTRA_PERIOD, prompt.periodId)
				.putExtra(EXTRA_SAVING, prompt.savingText),
			PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
		)
		return Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_school), label, intent).build()
	}
}

/** Knöpfe der Nachfrage auf der Uhr (nicht von außen erreichbar) */
class LatenessActionReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		when (intent.action) {
			LatenessNotifier.ACTION_ARRIVED, LatenessNotifier.ACTION_SKIP ->
				LatenessNotifier.onAction(context, intent, goAsync())
		}
	}
}
