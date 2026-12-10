package com.sapuseven.untis.glance

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.domain.widget.WidgetController
import com.sapuseven.untis.glance.widget.MessagesWidget
import com.sapuseven.untis.glance.widget.TimetableWidget
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
	fun widgetController(): WidgetController
	fun userRepository(): UserRepository
}

/** Gemeinsame Helfer für alle Startbildschirm-Widgets (MEGA Untis) */
object MegaWidgets {
	private val userIdKey = longPreferencesKey("userId")

	private val widgets: List<GlanceAppWidget> get() = listOf(TimetableWidget(), MessagesWidget())

	internal fun entryPoint(context: Context): WidgetEntryPoint =
		EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

	/** Gewähltes Profil eines Widgets; null = aktives Profil der App */
	suspend fun userIdOf(context: Context, id: GlanceId): Long? {
		val prefs: Preferences = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
		return prefs[userIdKey]
	}

	suspend fun setUserId(context: Context, id: GlanceId, userId: Long) {
		updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
			prefs.toMutablePreferences().apply { this[userIdKey] = userId }
		}
	}

	/** Profil, das ein Widget zeigt (gewähltes oder aktives), oder null ohne Profil */
	suspend fun resolveUserId(context: Context, id: GlanceId): Long? =
		userIdOf(context, id) ?: runCatching { entryPoint(context).userRepository().getActiveUser().id }.getOrNull()

	/** Alle Widgets auf dem Startbildschirm */
	suspend fun allIds(context: Context): List<GlanceId> {
		val manager = GlanceAppWidgetManager(context)
		return manager.getGlanceIds(TimetableWidget::class.java) + manager.getGlanceIds(MessagesWidget::class.java)
	}

	suspend fun hasWidgets(context: Context): Boolean = allIds(context).isNotEmpty()

	/** Profile, für die Daten gebraucht werden */
	suspend fun neededUserIds(context: Context): Set<Long> =
		allIds(context).mapNotNull { resolveUserId(context, it) }.toSet()

	/** Alle Widgets mit den gespeicherten Daten neu zeichnen */
	suspend fun updateAll(context: Context) {
		widgets.forEach { runCatching { it.updateAll(context) } }
	}

	/** Startet die App (Klick auf ein Widget) */
	fun launchIntent(context: Context): Intent? =
		context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
			flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
		}
}

/** Knopf „Aktualisieren“ im Widget */
class RefreshWidgetAction : ActionCallback {
	override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
		runCatching { MegaWidgets.entryPoint(context).widgetController().refresh() }
	}
}
