package com.sapuseven.untis.feature.notifications.newcontent

import com.sapuseven.untis.core.ui.utils.AppLanguage
import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sapuseven.untis.core.domain.newcontent.NewContentController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NewContentEntryPoint {
	fun newContentEngine(): NewContentEngine
}

/** Regelmäßige Prüfung auf neue Nachrichten, Hausaufgaben und Prüfungen (nur mit Internet) */
class NewContentWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
	override suspend fun doWork(): Result {
		val engine = EntryPointAccessors.fromApplication(applicationContext, NewContentEntryPoint::class.java).newContentEngine()
		runCatching { engine.check() }.onFailure { Log.w("NewContent", "Prüfung fehlgeschlagen", it) }
		return Result.success()
	}

	companion object {
		const val NAME = "mega_new_content"
	}
}

@Singleton
class NewContentControllerImpl @Inject constructor(
	@ApplicationContext private val context: Context,
	private val engine: NewContentEngine,
) : NewContentController {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

	override fun refresh() {
		scope.launch {
			runCatching {
				val users = engine.enabledUsers()
				val workManager = WorkManager.getInstance(context)
				if (users.isEmpty()) {
					workManager.cancelUniqueWork(NewContentWorker.NAME)
					return@runCatching
				}
				engine.setupChannels()
				// Android erlaubt höchstens alle 15 Minuten
				val minutes = users.minOf { it.intervalMinutes }.coerceAtLeast(15).toLong()
				val request = PeriodicWorkRequestBuilder<NewContentWorker>(minutes, TimeUnit.MINUTES)
					.setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
					.build()
				workManager.enqueueUniquePeriodicWork(NewContentWorker.NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
			}.onFailure { Log.w("NewContent", "Planen fehlgeschlagen", it) }
		}
	}

	override suspend fun checkNow(): String {
		val outcome = runCatching { engine.check() }.getOrElse { NewContentEngine.Outcome(enabled = true, failed = true) }
		return AppLanguage.localized(context).getString(
			when {
				!outcome.enabled -> com.sapuseven.untis.feature.notifications.R.string.feature_notifications_mega_new_check_off
				outcome.found > 0 -> return AppLanguage.localized(context).resources.getQuantityString(
					com.sapuseven.untis.feature.notifications.R.plurals.feature_notifications_mega_new_check_found, outcome.found, outcome.found
				)
				outcome.failed -> com.sapuseven.untis.feature.notifications.R.string.feature_notifications_mega_new_check_failed
				outcome.firstRun -> com.sapuseven.untis.feature.notifications.R.string.feature_notifications_mega_new_check_first
				else -> com.sapuseven.untis.feature.notifications.R.string.feature_notifications_mega_new_check_none
			}
		)
	}

	override fun sendTestNotification() = engine.showTest()
}
