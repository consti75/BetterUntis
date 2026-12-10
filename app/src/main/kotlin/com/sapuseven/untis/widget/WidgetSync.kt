package com.sapuseven.untis.widget

import android.content.Context
import android.util.Log
import androidx.core.text.HtmlCompat
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.changes.TimetableUpdateListener
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.infocenter.GetMessagesOfDayUseCase
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.widget.WidgetController
import com.sapuseven.untis.glance.MegaWidgets
import com.sapuseven.untis.glance.WidgetData
import com.sapuseven.untis.glance.WidgetDataStore
import com.sapuseven.untis.glance.WidgetMessage
import com.sapuseven.untis.wear.TimetablePayloadBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hält die Startbildschirm-Widgets aktuell (MEGA Untis).
 *
 * Lädt Stundenplan (aktuelle und nächste Woche) und Mitteilungen des Tages für jedes Profil, das ein
 * Widget zeigt, und legt sie für die Widgets ab. Ausgelöst durch: Widget hinzugefügt, Knopf
 * „Aktualisieren“, geänderte Einstellungen oder Haken, Änderung im Echtzeit-Modus und regelmäßig
 * durch [WidgetWorker].
 */
@Singleton
class WidgetSync @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
	private val completion: HomeworkCompletionRepository,
	private val payloadBuilder: TimetablePayloadBuilder,
	private val getMessagesOfDay: GetMessagesOfDayUseCase,
) : WidgetController, TimetableUpdateListener {
	private companion object {
		const val TAG = "WidgetSync"
		/** Aktuelle und nächste Woche */
		val PAGES = 0..1
		const val TIMEOUT = 30_000L
	}

	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val mutex = Mutex()
	private var started = false
	private var pending: Job? = null

	/** Beobachtet Einstellungen (Farben …) und Haken – Änderungen landen automatisch im Widget */
	@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
	fun start() {
		if (started) return
		started = true
		scope.launch {
			if (MegaWidgets.hasWidgets(context)) WidgetWorker.schedule(context, true)
			userRepository.observeActiveUser()
				.filterNotNull()
				.flatMapLatest { user ->
					combine(userSettingsDataSource.getSettings(user.id), completion.observe(user.id)) { settings, done -> settings to done }
				}
				.distinctUntilChanged()
				.drop(1) // Erster Wert = Stand beim Start, nichts geändert
				.debounce(2_000)
				.collect { if (MegaWidgets.hasWidgets(context)) update(reload = false) }
		}
	}

	override fun refresh() {
		// Läuft schon ein Laden, reicht das (mehrere Widgets melden sich oft gleichzeitig)
		if (pending?.isActive == true) return
		pending = scope.launch { update(reload = true) }
	}

	override suspend fun onTimetableChanged(userId: Long) {
		if (MegaWidgets.hasWidgets(context)) update(reload = true)
	}

	/** Nur neu zeichnen (z. B. damit „JETZT“ weiterwandert) */
	suspend fun redraw() = MegaWidgets.updateAll(context)

	/** Daten älter als [maxAgeMillis]? */
	suspend fun isStale(maxAgeMillis: Long): Boolean = MegaWidgets.neededUserIds(context).any { id ->
		val data = WidgetDataStore.read(context, id)
		data == null || System.currentTimeMillis() - data.generatedAt > maxAgeMillis
	}

	/**
	 * Daten für alle Widgets neu aufbereiten. [reload] = false nutzt nur den Zwischenspeicher
	 * (schnell, z. B. nach einer Farbänderung).
	 */
	suspend fun update(reload: Boolean) = mutex.withLock {
		val ids = MegaWidgets.neededUserIds(context)
		if (ids.isEmpty()) {
			WidgetWorker.schedule(context, false)
			WidgetDataStore.retainOnly(context, emptySet())
			return@withLock
		}
		WidgetWorker.schedule(context, true)
		WidgetDataStore.retainOnly(context, ids)

		ids.forEach { userId ->
			runCatching { updateUser(userId) }
				.onFailure { Log.w(TAG, "Widget-Daten für Profil $userId fehlgeschlagen: ${it.javaClass.simpleName}") }
		}
		MegaWidgets.updateAll(context)
	}

	private suspend fun updateUser(userId: Long) {
		val user = userRepository.getUserById(userId) ?: return
		val old = WidgetDataStore.read(context, userId)
		if (user.isAnonymous || user.element == null) {
			WidgetDataStore.write(context, WidgetData(userId, System.currentTimeMillis()))
			return
		}
		val settings = userSettingsDataSource.getSettings(userId).first()

		val timetable = withTimeoutOrNull(TIMEOUT) {
			runCatching { payloadBuilder.build(user, settings, PAGES) }.getOrNull()
		}?.takeIf { it.days.isNotEmpty() }
		val messages = withTimeoutOrNull(TIMEOUT) {
			runCatching { getMessagesOfDay(user).lastOrNull()?.getOrNull() }.getOrNull()
		}?.map {
			WidgetMessage(
				subject = it.subject.htmlToText(),
				body = it.body.htmlToText(),
			)
		}

		val failed = timetable == null && old?.timetable != null
		WidgetDataStore.write(
			context,
			WidgetData(
				userId = userId,
				generatedAt = if (failed) old?.generatedAt ?: System.currentTimeMillis() else System.currentTimeMillis(),
				timetable = timetable ?: old?.timetable,
				messages = messages ?: old?.messages,
				stale = failed,
			)
		)
	}

	private fun String.htmlToText(): String =
		HtmlCompat.fromHtml(this, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
}
