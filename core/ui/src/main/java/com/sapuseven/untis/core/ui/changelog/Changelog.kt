package com.sapuseven.untis.core.ui.changelog

import android.content.Context
import androidx.annotation.ArrayRes
import androidx.core.content.edit
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.update.AppUpdater
import com.sapuseven.untis.core.ui.update.UpdateVersion

/** Eine Version im eingebauten Versionsverlauf; die Punkte stehen als string-array (Deutsch/Englisch) in den Ressourcen */
data class ChangelogEntry(val version: String, @ArrayRes val items: Int)

/**
 * MEGA Untis: eingebauter Versionsverlauf („Was ist neu?“).
 * Liegt in der App selbst, funktioniert also offline und auch bei Updates über Obtainium.
 * Neue Versionen werden oben angefügt.
 */
object Changelog {
	val entries: List<ChangelogEntry> = listOf(
		ChangelogEntry("3.6.0", R.array.core_ui_changelog_3_6_0),
		ChangelogEntry("3.5.3", R.array.core_ui_changelog_3_5_3),
		ChangelogEntry("3.5.2", R.array.core_ui_changelog_3_5_2),
		ChangelogEntry("3.5.1", R.array.core_ui_changelog_3_5_1),
		ChangelogEntry("3.5.0", R.array.core_ui_changelog_3_5_0),
		ChangelogEntry("3.4.1", R.array.core_ui_changelog_3_4_1),
		ChangelogEntry("3.4.0", R.array.core_ui_changelog_3_4_0),
		ChangelogEntry("3.3.0", R.array.core_ui_changelog_3_3_0),
		ChangelogEntry("3.2.1", R.array.core_ui_changelog_3_2_1),
		ChangelogEntry("3.2.0", R.array.core_ui_changelog_3_2_0),
		ChangelogEntry("3.1.0", R.array.core_ui_changelog_3_1_0),
		ChangelogEntry("3.0.2", R.array.core_ui_changelog_3_0_2),
		ChangelogEntry("3.0.1", R.array.core_ui_changelog_3_0_1),
		ChangelogEntry("3.0.0", R.array.core_ui_changelog_3_0_0),
		ChangelogEntry("2.9.13", R.array.core_ui_changelog_2_9_13),
		ChangelogEntry("2.9.12", R.array.core_ui_changelog_2_9_12),
		ChangelogEntry("2.9.11", R.array.core_ui_changelog_2_9_11),
		ChangelogEntry("2.9.10", R.array.core_ui_changelog_2_9_10),
		ChangelogEntry("2.9.9", R.array.core_ui_changelog_2_9_9),
		ChangelogEntry("2.9.8", R.array.core_ui_changelog_2_9_8),
		ChangelogEntry("2.9.7", R.array.core_ui_changelog_2_9_7),
		ChangelogEntry("2.9.6", R.array.core_ui_changelog_2_9_6),
		ChangelogEntry("2.9.5", R.array.core_ui_changelog_2_9_5),
		ChangelogEntry("2.9.4", R.array.core_ui_changelog_2_9_4),
		ChangelogEntry("2.9.3", R.array.core_ui_changelog_2_9_3),
		ChangelogEntry("2.9.2", R.array.core_ui_changelog_2_9_2),
		ChangelogEntry("2.9.1", R.array.core_ui_changelog_2_9_1),
		ChangelogEntry("2.9.0", R.array.core_ui_changelog_2_9_0),
		ChangelogEntry("2.8.8", R.array.core_ui_changelog_2_8_8),
		ChangelogEntry("2.8.7", R.array.core_ui_changelog_2_8_7),
		ChangelogEntry("2.8.6", R.array.core_ui_changelog_2_8_6),
		ChangelogEntry("2.8.5", R.array.core_ui_changelog_2_8_5),
		ChangelogEntry("2.8.4", R.array.core_ui_changelog_2_8_4),
		ChangelogEntry("2.8.3", R.array.core_ui_changelog_2_8_3),
		ChangelogEntry("2.8.2", R.array.core_ui_changelog_2_8_2),
		ChangelogEntry("2.8.1", R.array.core_ui_changelog_2_8_1),
		ChangelogEntry("2.8.0", R.array.core_ui_changelog_2_8_0),
		ChangelogEntry("2.7.8", R.array.core_ui_changelog_2_7_8),
		ChangelogEntry("2.7.7", R.array.core_ui_changelog_2_7_7),
		ChangelogEntry("2.7.6", R.array.core_ui_changelog_2_7_6),
		ChangelogEntry("2.7.5", R.array.core_ui_changelog_2_7_5),
		ChangelogEntry("2.7.4", R.array.core_ui_changelog_2_7_4),
		ChangelogEntry("2.7.3", R.array.core_ui_changelog_2_7_3),
		ChangelogEntry("2.7.2", R.array.core_ui_changelog_2_7_2),
		ChangelogEntry("2.7.1", R.array.core_ui_changelog_2_7_1),
		ChangelogEntry("2.7.0", R.array.core_ui_changelog_2_7_0),
		ChangelogEntry("2.6.0", R.array.core_ui_changelog_2_6_0),
		ChangelogEntry("2.5.0", R.array.core_ui_changelog_2_5_0),
		ChangelogEntry("2.4.0", R.array.core_ui_changelog_2_4_0),
		ChangelogEntry("2.3.0", R.array.core_ui_changelog_2_3_0),
		ChangelogEntry("2.2.0", R.array.core_ui_changelog_2_2_0),
		ChangelogEntry("2.1.1", R.array.core_ui_changelog_2_1_1),
		ChangelogEntry("2.1.0", R.array.core_ui_changelog_2_1_0),
		ChangelogEntry("2.0.5", R.array.core_ui_changelog_2_0_5),
		ChangelogEntry("2.0.4", R.array.core_ui_changelog_2_0_4),
		ChangelogEntry("2.0.3", R.array.core_ui_changelog_2_0_3),
		ChangelogEntry("2.0.2", R.array.core_ui_changelog_2_0_2),
		ChangelogEntry("2.0.1", R.array.core_ui_changelog_2_0_1),
		ChangelogEntry("2.0.0", R.array.core_ui_changelog_2_0_0),
		ChangelogEntry("1.0.0", R.array.core_ui_changelog_1_0_0),
	)

	private const val PREFS = "mega_changelog"
	private const val KEY_LAST_SEEN = "last_seen_version"

	/** Versionen, die neuer als [lastSeen] und nicht neuer als [current] sind (neueste zuerst); ohne [lastSeen] alle bis [current] */
	fun between(lastSeen: String?, current: String): List<ChangelogEntry> {
		val currentVersion = UpdateVersion.versionOf(current)
		val lastVersion = lastSeen?.let { UpdateVersion.versionOf(it) }
		return entries.filter { entry ->
			val v = UpdateVersion.versionOf(entry.version) ?: return@filter false
			(currentVersion == null || UpdateVersion.compare(v, currentVersion) <= 0) &&
				(lastVersion == null || UpdateVersion.compare(v, lastVersion) > 0)
		}
	}

	/**
	 * Was nach einem Update einmal gezeigt werden soll (leer = nichts zeigen).
	 * - Neu installiert: nichts zeigen, aktuelle Version merken.
	 * - Update von einer Version vor 2.7.0 (noch nichts gemerkt): alle Versionen bis zur aktuellen.
	 */
	fun pendingAfterUpdate(context: Context): List<ChangelogEntry> {
		val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
		val current = AppUpdater.currentVersion(context)
		val lastSeen = prefs.getString(KEY_LAST_SEEN, null)
		if (lastSeen == null && isFreshInstall(context)) {
			markSeen(context)
			return emptyList()
		}
		val pending = between(lastSeen, current)
		if (pending.isEmpty()) markSeen(context)
		return pending
	}

	/** Merkt sich die installierte Version als gesehen */
	fun markSeen(context: Context) {
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
			putString(KEY_LAST_SEEN, AppUpdater.currentVersion(context))
		}
	}

	/** War die zuletzt gesehene Version älter als [version]? Gilt nur, bis [markSeen] die neue merkt. */
	internal fun lastSeenBefore(context: Context, version: String): Boolean {
		val seen = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_SEEN, null)
			?.let { UpdateVersion.versionOf(it) } ?: return true
		return UpdateVersion.versionOf(version)?.let { UpdateVersion.compare(seen, it) < 0 } ?: false
	}

	internal fun isFreshInstall(context: Context): Boolean = runCatching {
		val info = context.packageManager.getPackageInfo(context.packageName, 0)
		info.firstInstallTime == info.lastUpdateTime
	}.getOrDefault(true)
}
