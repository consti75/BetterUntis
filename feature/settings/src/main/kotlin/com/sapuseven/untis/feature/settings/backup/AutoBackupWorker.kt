package com.sapuseven.untis.feature.settings.backup

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AutoBackupEntryPoint {
	fun backupManager(): BackupManager
	fun globalSettings(): GlobalSettingsDataSource
}

/**
 * Automatische Sicherung (MEGA Untis): schaut einmal am Tag nach, ob die letzte Sicherung
 * mindestens eine Woche alt ist, und legt dann eine neue im gewählten Ordner an.
 */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
	override suspend fun doWork(): Result {
		val entry = EntryPointAccessors.fromApplication(applicationContext, AutoBackupEntryPoint::class.java)
		val settings = entry.globalSettings().getSettings().first()
		if (!settings.autoBackupEnable || settings.autoBackupFolder.isBlank()) return Result.success()
		if (System.currentTimeMillis() - settings.autoBackupLast < INTERVAL_MILLIS - TimeUnit.HOURS.toMillis(6)) return Result.success()

		return runCatching {
			entry.backupManager().autoBackup(settings.autoBackupFolder.toUri())
			entry.globalSettings().updateSettings { autoBackupLast = System.currentTimeMillis() }
		}.fold(
			onSuccess = { Result.success() },
			onFailure = {
				Log.w(TAG, "Automatische Sicherung fehlgeschlagen: ${it.javaClass.simpleName}")
				if (runAttemptCount < 3) Result.retry() else Result.success()
			}
		)
	}

	companion object {
		private const val TAG = "AutoBackup"
		private const val NAME = "mega_auto_backup"
		private val INTERVAL_MILLIS = TimeUnit.DAYS.toMillis(7)

		/** Täglich nachsehen (eingeschaltet) bzw. abbestellen (ausgeschaltet) */
		fun schedule(context: Context, enabled: Boolean) {
			val workManager = WorkManager.getInstance(context)
			if (enabled) {
				workManager.enqueueUniquePeriodicWork(
					NAME,
					ExistingPeriodicWorkPolicy.KEEP,
					PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS).build()
				)
			} else {
				workManager.cancelUniqueWork(NAME)
			}
		}
	}
}
