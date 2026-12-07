package com.sapuseven.untis.wear

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** Hält die Uhr auch ohne geöffnete App aktuell (alle 2 Stunden) */
@HiltWorker
class WearSyncWorker @AssistedInject constructor(
	@Assisted context: Context,
	@Assisted params: WorkerParameters,
	private val wearSync: WearSync,
) : CoroutineWorker(context, params) {
	override suspend fun doWork(): Result {
		wearSync.requestSync()
		return Result.success()
	}

	companion object {
		private const val NAME = "mega_wear_sync"

		fun schedule(context: Context) {
			WorkManager.getInstance(context).enqueueUniquePeriodicWork(
				NAME,
				ExistingPeriodicWorkPolicy.KEEP,
				PeriodicWorkRequestBuilder<WearSyncWorker>(2, TimeUnit.HOURS).build()
			)
		}
	}
}
