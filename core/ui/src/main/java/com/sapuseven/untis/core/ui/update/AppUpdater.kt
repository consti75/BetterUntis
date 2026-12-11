package com.sapuseven.untis.core.ui.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.sapuseven.untis.core.ui.files.FileSharing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/** Ein neues Release auf GitHub */
data class UpdateInfo(
	val tag: String,
	val version: String,
	val notes: String,
	val apkName: String,
	val apkUrl: String,
	val apkSize: Long,
	val pageUrl: String,
	/** Änderungen aller neueren Versionen (Version → Text), neueste zuerst; leer = nur [notes] */
	val history: List<Pair<String, String>> = emptyList(),
	/** Test-Version (auf GitHub als „Vorabversion“ markiert) */
	val prerelease: Boolean = false,
)

/**
 * In-App-Updates für MEGA Untis: fragt nur die öffentliche GitHub-API ab (kein eigener Server),
 * lädt die Handy-APK herunter und öffnet den Android-Installer.
 */
object AppUpdater {
	const val LATEST_URL = "https://api.github.com/repos/consti75/BetterUntis/releases/latest"
	const val LIST_URL = "https://api.github.com/repos/consti75/BetterUntis/releases?per_page=30"
	const val RELEASES_PAGE = "https://github.com/consti75/BetterUntis/releases/latest"
	private const val DIR = "updates"
	private const val MAX_SIZE = 200L * 1024 * 1024
	const val CHECK_INTERVAL_MILLIS = 24L * 60 * 60 * 1000

	/** Nur in der selbst verteilten Version (GitHub) aktiv; wird beim App-Start gesetzt */
	var enabled: Boolean = false

	/** Build-Nummer aus GitHub Actions (0 = selbst gebaut) */
	var currentBuild: Int = 0

	/**
	 * Auch Test-Versionen anbieten (Einstellungen → Info). Aus = nur stabile Versionen – so bekommen
	 * Freunde nicht jede Test-Version angeboten. Wird beim App-Start aus den Einstellungen gesetzt.
	 */
	@Volatile
	var includeTestVersions: Boolean = false

	fun currentVersion(context: Context): String = runCatching {
		context.packageManager.getPackageInfo(context.packageName, 0).versionName
	}.getOrNull() ?: "0"

	private fun get(url: String): String {
		val connection = (URL(url).openConnection() as HttpURLConnection).apply {
			connectTimeout = 15_000
			readTimeout = 15_000
			setRequestProperty("Accept", "application/vnd.github+json")
			setRequestProperty("User-Agent", "MEGA-Untis-App")
		}
		try {
			if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
			return connection.inputStream.bufferedReader().use { it.readText() }
		} finally {
			connection.disconnect()
		}
	}

	/** Ein Release aus der GitHub-Antwort; null, wenn es keine Handy-APK enthält */
	private fun infoOf(json: JSONObject): UpdateInfo? {
		val assets = json.optJSONArray("assets")
		val list = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
		val name = UpdateVersion.phoneApk(list.map { it.optString("name") }) ?: return null
		val asset = list.first { it.optString("name") == name }
		return UpdateInfo(
			tag = json.optString("tag_name"),
			version = UpdateVersion.versionOf(json.optString("name"))?.joinToString(".")
				?: UpdateVersion.versionOf(name.removePrefix("MEGA-Untis-"))?.joinToString(".")
				?: json.optString("tag_name"),
			notes = UpdateVersion.cleanNotes(json.optString("body")),
			apkName = name,
			apkUrl = asset.optString("browser_download_url"),
			apkSize = asset.optLong("size"),
			pageUrl = json.optString("html_url").ifBlank { RELEASES_PAGE },
			prerelease = json.optBoolean("prerelease"),
		)
	}

	/**
	 * Neuestes Release; wirft bei Netzwerkfehlern.
	 * Ohne [includeTest] nur die neueste stabile Version (GitHub zählt Vorabversionen dort nicht mit).
	 */
	suspend fun fetchLatest(includeTest: Boolean = includeTestVersions): UpdateInfo? = withContext(Dispatchers.IO) {
		if (!includeTest) return@withContext infoOf(JSONObject(get(LATEST_URL)))
		val array = org.json.JSONArray(get(LIST_URL))
		(0 until array.length()).map { array.getJSONObject(it) }
			.filter { !it.optBoolean("draft") }
			.mapNotNull { infoOf(it) }
			.maxByOrNull { UpdateVersion.buildOf(it.tag) ?: 0 }
	}

	/** Neues Release, falls neuer als die installierte App; sonst null */
	suspend fun check(context: Context): UpdateInfo? {
		val includeTest = includeTestVersions
		val info = fetchLatest(includeTest) ?: return null
		val installed = currentVersion(context)
		if (!UpdateVersion.isNewer(info.tag, info.version, installed, currentBuild)) return null
		// Änderungen aller verpassten Versionen dazuholen; klappt das nicht, bleibt es bei den neuesten
		val history = runCatching { fetchHistory(installed, includeTest) }.getOrNull().orEmpty()
		return if (history.size > 1) info.copy(history = history) else info
	}

	/** Release-Texte aller Versionen, die neuer als die installierte sind (je Version das neueste Release) */
	private suspend fun fetchHistory(installed: String, includeTest: Boolean): List<Pair<String, String>> = withContext(Dispatchers.IO) {
		val array = org.json.JSONArray(get(LIST_URL))
		val releases = (0 until array.length()).map { array.getJSONObject(it) }
			.filter { !it.optBoolean("draft") && (includeTest || !it.optBoolean("prerelease")) }
			.mapNotNull { json ->
				val tag = json.optString("tag_name")
				val version = UpdateVersion.versionOf(json.optString("name"))?.joinToString(".") ?: return@mapNotNull null
				if (!UpdateVersion.isNewer(tag, version, installed, currentBuild)) return@mapNotNull null
				Triple(UpdateVersion.buildOf(tag) ?: 0, version, UpdateVersion.cleanNotes(json.optString("body")))
			}
		UpdateVersion.historyOf(releases)
	}

	/** Lädt die APK in den Cache; [onProgress] bekommt 0..1 (oder -1, wenn die Größe unbekannt ist) */
	suspend fun download(context: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
		require(info.apkUrl.startsWith("https://github.com/")) {
			"Unerwartete Download-Adresse"
		}
		val dir = File(context.cacheDir, DIR).apply { mkdirs() }
		dir.listFiles()?.forEach { it.delete() }
		val target = File(dir, info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
		val partial = File(dir, target.name + ".part")
		val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
			connectTimeout = 20_000
			readTimeout = 30_000
			instanceFollowRedirects = true
			setRequestProperty("User-Agent", "MEGA-Untis-App")
		}
		try {
			if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
			val total = connection.contentLength.toLong().takeIf { it > 0 } ?: info.apkSize.takeIf { it > 0 } ?: -1L
			if (total > MAX_SIZE) throw IOException("Datei zu groß")
			var done = 0L
			var lastReported = -1
			connection.inputStream.use { input ->
				partial.outputStream().use { output ->
					val buffer = ByteArray(64 * 1024)
					while (true) {
						coroutineContext.ensureActive()
						val read = input.read(buffer)
						if (read < 0) break
						output.write(buffer, 0, read)
						done += read
						if (done > MAX_SIZE) throw IOException("Datei zu groß")
						if (total > 0) {
							val percent = (done * 100 / total).toInt()
							if (percent != lastReported) {
								lastReported = percent
								withContext(Dispatchers.Main) { onProgress(done.toFloat() / total) }
							}
						} else if (lastReported != -1) {
							lastReported = -1
							withContext(Dispatchers.Main) { onProgress(-1f) }
						}
					}
				}
			}
			if (!partial.renameTo(target)) throw IOException("Datei konnte nicht gespeichert werden")
			target
		} catch (e: Throwable) {
			partial.delete()
			throw e
		} finally {
			connection.disconnect()
		}
	}

	/** Darf die App Pakete installieren? (Android 8+: „Unbekannte Apps installieren“) */
	fun canInstall(context: Context): Boolean =
		Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

	/** Öffnet die Systemeinstellung „Unbekannte Apps installieren“ für diese App */
	fun openInstallPermissionSettings(context: Context) {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
			.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		runCatching { context.startActivity(intent) }
	}

	/** Öffnet den Android-Installer für die heruntergeladene APK */
	fun install(context: Context, file: File): Boolean {
		val intent = Intent(Intent.ACTION_VIEW)
			.setDataAndType(FileSharing.uriFor(context, file), "application/vnd.android.package-archive")
			.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
		return try {
			context.startActivity(intent)
			true
		} catch (_: ActivityNotFoundException) {
			false
		}
	}

	/** Öffnet die Release-Seite im Browser (falls die Installation nicht klappt) */
	fun openReleasePage(context: Context, info: UpdateInfo?) {
		runCatching {
			context.startActivity(Intent(Intent.ACTION_VIEW, (info?.pageUrl ?: RELEASES_PAGE).toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		}
	}
}
