package com.sapuseven.untis

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy.Builder
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import com.sapuseven.untis.core.ui.report.ErrorReport
import com.sapuseven.untis.util.analytics.initSentry
import com.sapuseven.untis.worker.DailyWorker
import com.sapuseven.untis.worker.DailyWorker.Companion.TAG_DAILY_WORK
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@HiltAndroidApp
class MainApplication : Application(), Configuration.Provider {
	@Inject
	lateinit var globalSettings: GlobalSettingsDataSource;

	@Inject
	lateinit var workerFactory: HiltWorkerFactory;

	@Inject
	lateinit var wearSync: com.sapuseven.untis.wear.WearSync

	@Inject
	lateinit var widgetSync: com.sapuseven.untis.widget.WidgetSync

	@OptIn(DelicateCoroutinesApi::class)
	override fun onCreate() {
		super.onCreate()
		// Neues Standard-Symbol (2.0.4): selbst gewählte Symbole bleiben erhalten
		runCatching { com.sapuseven.untis.core.ui.appicon.AppIcon.migrate(this) }

		// Abstürze speichern, damit beim nächsten Start ein Fehlerbericht angeboten werden kann
		ErrorReport.install(this)
		if (BuildConfig.REPORT_EMAIL.isNotBlank()) ErrorReport.developerEmail = BuildConfig.REPORT_EMAIL
		// In-App-Updates nur in der über GitHub verteilten Version (FOSS)
		com.sapuseven.untis.core.ui.update.AppUpdater.enabled = BuildConfig.FLAVOR == "foss"
		com.sapuseven.untis.core.ui.update.AppUpdater.currentBuild = BuildConfig.CI_BUILD

		// Sentry (automatische Berichte) – nur aktiv, wenn beim Bauen ein SENTRY_DSN hinterlegt wurde
		if (BuildConfig.SENTRY_DSN.isNotBlank()) {
			val settings = runCatching { runBlocking { globalSettings.getSettings().first() } }.getOrNull()
			initSentry(
				enable = settings?.errorReportingEnable ?: true,
				enableBreadcrumbs = settings?.errorReportingEnableBreadcrumbs ?: false
			)
		}

		GlobalScope.launch {
			WorkManager.getInstance(applicationContext).apply {
				cancelAllWorkByTag(TAG_DAILY_WORK)
				enqueue(OneTimeWorkRequestBuilder<DailyWorker>().build())
			}
		}

		// MEGA Untis: Stundenplan, Hausaufgaben und Farben an die Uhr schicken
		runCatching {
			wearSync.start()
			com.sapuseven.untis.wear.WearSyncWorker.schedule(this)
		}

		// MEGA Untis: Startbildschirm-Widgets aktuell halten
		runCatching { widgetSync.start() }
	}

	override val workManagerConfiguration: Configuration
		get() = Configuration.Builder()
			.setMinimumLoggingLevel(Log.VERBOSE)
			.setWorkerFactory(workerFactory)
			.build()

	/**
	 * Return true if the application is debuggable.
	 */
	private fun isDebuggable(): Boolean {
		return 0 != applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE
	}

	/**
	 * Set a thread policy that detects all potential problems on the main thread, such as network
	 * and disk access.
	 *
	 * If a problem is found, the offending call will be logged and the application will be killed.
	 */
	private fun setStrictModePolicy() {
		if (isDebuggable()) {
			StrictMode.setThreadPolicy(
				Builder().detectAll().penaltyLog().build(),
			)
		}
	}
}
