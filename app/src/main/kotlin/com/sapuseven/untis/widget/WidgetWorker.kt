package com.sapuseven.untis.widget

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

/**
 * Widgets regelmäßig auffrischen (MEGA Untis): alle 15 Minuten neu zeichnen (damit „JETZT“ stimmt),
 * etwa alle zwei Stunden die Daten neu laden.
 */
@HiltWorker
class WidgetWorker @AssistedInject constructor(
	@Assisted context: Context,
	@Assisted params: WorkerParameters,
	private val widgetSync: WidgetSync,
) : CoroutineWorker(context, params) {
	override suspend fun doWork(): Result {
		if (widgetSync.isStale(RELOAD_AFTER)) widgetSync.update(reload = true) else widgetSync.redraw()
		return Result.success()
	}

	companion object {
		private const val NAME = "mega_widgets"
		private val RELOAD_AFTER = TimeUnit.MINUTES.toMillis(110)

		fun schedule(context: Context, enabled: Boolean) {
			val workManager = WorkManager.getInstance(context)
			if (enabled) {
				workManager.enqueueUniquePeriodicWork(
					NAME,
					ExistingPeriodicWorkPolicy.KEEP,
					PeriodicWorkRequestBuilder<WidgetWorker>(15, TimeUnit.MINUTES).build()
				)
			} else {
				workManager.cancelUniqueWork(NAME)
			}
		}
	}
}
