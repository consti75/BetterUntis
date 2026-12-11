package com.sapuseven.untis.core.ui.report

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.sapuseven.untis.core.ui.files.FileSharing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * „Protokolle exportieren“: schreibt das Android-Protokoll (Logcat) der eigenen App in eine Textdatei
 * und gibt sie über das Teilen-Menü weiter.
 *
 * Android gibt einer App nur ihre eigenen Protokolleinträge heraus. Passwörter, Tokens, Schlüssel,
 * Cookies und E-Mail-Adressen werden vor dem Speichern mit [ErrorReport.redact] geschwärzt.
 * Die Datei liegt nur im Cache und wird beim nächsten Export ersetzt.
 *
 * Idee nach UntisPlus (Commit 8371fa4d, LogExport.kt), GPLv3.
 */
object LogExport {
	private const val MAX_LINES = 4000
	private const val DIR = "shared"
	private const val PREFIX = "mega-untis-protokoll-"

	/** Erstellt die Protokolldatei; null, wenn nichts geschrieben werden konnte */
	suspend fun create(context: Context): File? = withContext(Dispatchers.IO) {
		runCatching {
			val dir = File(context.cacheDir, DIR).apply { mkdirs() }
			dir.listFiles { f -> f.name.startsWith(PREFIX) }?.forEach { it.delete() }
			val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
			val file = File(dir, "$PREFIX$stamp.txt")
			file.bufferedWriter().use { out ->
				out.appendLine("=== MEGA Untis – Protokoll ===")
				out.appendLine("App-Version: ${appVersion(context)}")
				out.appendLine("Gerät: ${Build.MANUFACTURER} ${Build.MODEL}")
				out.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
				out.appendLine("Zeit: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.GERMANY).format(Date())}")
				out.appendLine("Passwörter, Tokens und Schlüssel wurden geschwärzt (***).")
				out.appendLine()
				out.append(readLog())
			}
			file
		}.getOrNull()
	}

	/** Erstellt die Datei und öffnet das Teilen-Menü. @return false bei einem Fehler */
	suspend fun share(context: Context, title: String): Boolean {
		val file = create(context) ?: return false
		return withContext(Dispatchers.Main) {
			runCatching { FileSharing.share(context, file, file.name, title) }.isSuccess
		}
	}

	private fun readLog(): String = runCatching {
		val process = ProcessBuilder("logcat", "-d", "-v", "threadtime", "-t", MAX_LINES.toString())
			.redirectErrorStream(true)
			.start()
		val text = process.inputStream.bufferedReader().use { it.readText() }
		// waitFor mit Zeitlimit gibt es erst ab Android 8; readText() wartet ohnehin aufs Ende
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) process.waitFor(5, TimeUnit.SECONDS)
		process.destroy()
		ErrorReport.redact(text)
	}.getOrElse { "Protokoll konnte nicht gelesen werden: ${it.javaClass.simpleName}" }

	private fun appVersion(context: Context): String = runCatching {
		val info = context.packageManager.getPackageInfo(context.packageName, 0)
		"${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
	}.getOrDefault("?")
}
