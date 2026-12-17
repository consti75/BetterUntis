package com.sapuseven.untis.feature.notifications.changes

import com.sapuseven.untis.core.ui.utils.AppLanguage
import com.sapuseven.untis.feature.notifications.R
import android.content.Context
import android.util.Log
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.cache.FromCache
import com.sapuseven.untis.core.domain.repository.TimetableRepository
import com.sapuseven.untis.core.domain.timetable.isHiddenBy
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.user.User
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Eine Prüfung: Stundenplan (heute + 7 Tage) laden, mit dem letzten Stand vergleichen,
 * bei Änderungen benachrichtigen und den neuen Stand speichern.
 */
@Singleton
class ChangeWatchEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val timetableRepository: TimetableRepository,
	private val updateListeners: Set<@JvmSuppressWildcards com.sapuseven.untis.core.domain.changes.TimetableUpdateListener>,
) {
	companion object {
		private const val TAG = "ChangeWatch"
		const val DAYS_AHEAD = 7
	}

	/** Texte in der Sprache der App */
	private val res get() = AppLanguage.localized(context)

	fun statusText(result: Result?, hhmm: String): String = when {
		result == null -> res.getString(R.string.feature_notifications_mega_change_status_timeout, hhmm)
		result.ok -> res.getString(R.string.feature_notifications_mega_change_status_ok, hhmm, result.message)
		else -> res.getString(R.string.feature_notifications_mega_change_status_error, hhmm, result.message)
	}

	/** „Prüft auf Änderungen …“ */
	fun checkingText(): String = res.getString(R.string.feature_notifications_mega_change_checking)

	/** „Wird gestartet …“ */
	fun startingText(): String = res.getString(R.string.feature_notifications_mega_change_starting)

	/** „Fehler: …“ */
	fun errorText(message: String): String = res.getString(R.string.feature_notifications_mega_change_error, message)

	/** Status-Benachrichtigung gewünscht? (sobald ein eingeschalteter Nutzer sie will) */
	suspend fun showStatus(): Boolean =
		enabledUsers().any { userSettingsDataSource.getSettings(it.id).first().changeWatchShowStatus }

	private val statusFile get() = File(dir, "last_status.txt")

	fun saveStatus(status: String) {
		runCatching { statusFile.writeText(status) }
	}

	fun lastStatus(): String? = runCatching { statusFile.takeIf { it.exists() }?.readText() }.getOrNull()

	data class Result(val ok: Boolean, val changes: Int, val message: String)

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val dir get() = File(context.filesDir, "change_watch").apply { mkdirs() }

	/** Nutzer, für die der Echtzeit-Modus eingeschaltet ist und deren eigener Plan abgefragt werden kann */
	suspend fun enabledUsers(): List<User> = userRepository.observeAllUsers().first().filter { user ->
		!user.isAnonymous && user.element != null &&
			userSettingsDataSource.getSettings(user.id).first().changeWatchEnable
	}

	/** Akku-spar-Takt nur, wenn alle eingeschalteten Nutzer ihn gewählt haben */
	suspend fun batterySaver(): Boolean {
		val users = enabledUsers()
		return users.isNotEmpty() && users.all { userSettingsDataSource.getSettings(it.id).first().changeWatchBatterySaver }
	}

	/**
	 * „Nur im WLAN“: Mindestens ein Profil hat es gewählt und das Handy ist gerade in einem
	 * getakteten Netz (mobile Daten, Hotspot) oder im Energiesparmodus → seltener prüfen.
	 * Idee nach UntisPlus (Commit bbce55e3).
	 */
	suspend fun restricted(): Boolean {
		val wifiOnly = enabledUsers().any { userSettingsDataSource.getSettings(it.id).first().changeWatchWifiOnly }
		return wifiOnly && (NetworkState.isMetered(context) || NetworkState.isPowerSaveMode(context))
	}

	/** Zusatz für den Status, wenn gerade wegen „Nur im WLAN“ seltener geprüft wird */
	suspend fun restrictedSuffix(): String =
		if (runCatching { restricted() }.getOrDefault(false)) " · " + res.getString(R.string.feature_notifications_mega_change_wifi_only) else ""

	suspend fun check(): Result = mutex.withLock {
		val users = enabledUsers()
		if (users.isEmpty()) return Result(true, 0, res.getString(R.string.feature_notifications_mega_change_off))

		var total = 0
		val errors = mutableListOf<String>()
		users.forEach { user ->
			try {
				total += checkUser(user)
			} catch (e: Exception) {
				Log.w(TAG, "Prüfung fehlgeschlagen für Nutzer ${user.id}", e)
				errors += (e.message ?: e::class.simpleName.orEmpty())
			}
		}

		if (errors.isEmpty())
			Result(
				true, total,
				if (total == 0) res.getString(R.string.feature_notifications_mega_change_none)
				else res.resources.getQuantityString(R.plurals.feature_notifications_mega_change_found, total, total)
			)
		else
			Result(false, total, errorText(errors.first().take(120)))
	}

	private suspend fun checkUser(user: User): Int {
		val element = user.element ?: return 0
		val zone = TimeZone.currentSystemDefault()
		val now = Clock.System.now().toLocalDateTime(zone)
		val start = now.date
		val end = start.plus(DatePeriod(days = DAYS_AHEAD))

		val timetable = timetableRepository.getTimetable(
			user,
			TimetableRepository.TimetableParams(
				elementId = element.id,
				elementType = element.type,
				startDate = start,
				endDate = end,
			),
			FromCache.NEVER
		).firstOrNull() ?: throw IllegalStateException(res.getString(R.string.feature_notifications_mega_change_no_response))

		// MEGA Untis: Änderungen bei ausgeblendeten Fächern nicht melden
		val settings = userSettingsDataSource.getSettings(user.id).first()
		val hidden = settings.hiddenSubjectsList
		val newSnapshot = TimetableChangeDetector.snapshot(timetable.periods.filter { !it.isHiddenBy(hidden) }, start, end)
		val file = File(dir, "${user.id}.json")
		val oldSnapshot = file.takeIf { it.exists() }?.let {
			runCatching { json.decodeFromString(TimetableSnapshot.serializer(), it.readText()) }.getOrNull()
		}

		val changes = oldSnapshot?.let { TimetableChangeDetector.diff(it, newSnapshot, now, ChangeTexts.from(context)) }.orEmpty()

		// Erst speichern, dann benachrichtigen: so gibt es keine doppelten Meldungen
		val tmp = File(dir, "${user.id}.json.tmp")
		tmp.writeText(json.encodeToString(TimetableSnapshot.serializer(), newSnapshot))
		tmp.renameTo(file)

		if (changes.isNotEmpty()) {
			Log.i(TAG, "${changes.size} Änderung(en) für Nutzer ${user.id}")
			ChangeNotifier.notifyChanges(
				context, user.id, changes, user.timeGrid, now,
				HourNumbering(HourNumbering.parseRange(settings.timetableRange), settings.timetableRangeIndexReset)
			)
			// Widgets, Wecker usw. auf den neuen Stand bringen
			updateListeners.forEach { listener ->
				runCatching { listener.onTimetableChanged(user.id) }
					.onFailure { Log.w(TAG, "Update-Empfänger ${listener::class.simpleName} fehlgeschlagen", it) }
			}
		}
		return changes.size
	}

	/** Vergisst den gespeicherten Stand (z. B. beim Einschalten), damit keine alten Änderungen gemeldet werden */
	fun resetSnapshots() {
		dir.listFiles()?.forEach { it.delete() }
	}
}
