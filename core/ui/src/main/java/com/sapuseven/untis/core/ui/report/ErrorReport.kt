package com.sapuseven.untis.core.ui.report

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Fehlerberichte für MEGA Untis – ganz ohne eigenen Server.
 *
 * - Stürzt die App ab, wird der Fehler in einer Datei gespeichert.
 * - Beim nächsten Start fragt die App, ob ein Bericht gesendet werden soll.
 * - Über "Fehler melden" in den Einstellungen kann man jederzeit selbst einen Bericht schicken.
 *
 * Der Bericht ist reiner Text und wird über das Teilen-Menü (WhatsApp, E-Mail …) verschickt.
 * Man sieht also vorher genau, was verschickt wird. Zugangsdaten werden vorher entfernt.
 */
object ErrorReport {
	private const val DIR = "error_reports"
	private const val CRASH_NEW = "crash_new.txt"
	private const val CRASH_SEEN = "crash_last.txt"
	private const val MAX_LOG_LINES = 200
	private const val MAX_LENGTH = 40_000

	/** E-Mail-Adresse nur für Rückmeldungen zur App (eigenes Postfach, nicht privat) */
	const val DEFAULT_EMAIL = "megauntis.feedback@proton.me"

	/** E-Mail-Adresse des Entwicklers; kann beim Bauen überschrieben werden, leer = nur Teilen-Menü */
	var developerEmail: String = DEFAULT_EMAIL

	@Volatile
	private var installed = false

	/** Speichert Abstürze, bevor die App beendet wird. Einmal beim App-Start aufrufen. */
	fun install(context: Context) {
		if (installed) return
		installed = true
		val app = context.applicationContext
		val previous = Thread.getDefaultUncaughtExceptionHandler()
		Thread.setDefaultUncaughtExceptionHandler { thread, error ->
			runCatching {
				val text = buildString {
					appendLine("Zeit: ${now()}")
					appendLine("Thread: ${thread.name}")
					appendLine()
					append(redact(error.stackTraceToString()).take(20_000))
				}
				File(dir(app), CRASH_NEW).writeText(text)
			}
			previous?.uncaughtException(thread, error)
		}
	}

	/** Absturz seit dem letzten Mal, der noch nicht gemeldet bzw. weggeklickt wurde */
	fun pendingCrash(context: Context): String? =
		runCatching { File(dir(context), CRASH_NEW).takeIf { it.exists() }?.readText() }.getOrNull()

	/** Merkt sich, dass der Absturz angezeigt wurde (bleibt für "Fehler melden" erhalten) */
	fun markCrashSeen(context: Context) {
		runCatching {
			val d = dir(context)
			val new = File(d, CRASH_NEW)
			if (new.exists()) {
				File(d, CRASH_SEEN).delete()
				new.renameTo(File(d, CRASH_SEEN))
			}
		}
	}

	/** Letzter bekannter Absturz (neu oder schon gesehen) */
	fun lastCrash(context: Context): String? = pendingCrash(context)
		?: runCatching { File(dir(context), CRASH_SEEN).takeIf { it.exists() }?.readText() }.getOrNull()

	/** Baut den Text des Berichts */
	suspend fun build(context: Context, description: String, includeTechnical: Boolean, idea: Boolean = false): String = withContext(Dispatchers.IO) {
		buildString {
			appendLine(if (idea) "=== MEGA Untis – Idee / Wunsch ===" else "=== MEGA Untis – Fehlerbericht ===")
			appendLine()
			appendLine(if (idea) "Was wünscht du dir?" else "Was ist passiert?")
			appendLine(description.trim().ifBlank { "(keine Beschreibung)" })
			appendLine()
			appendLine("--- Gerät ---")
			appendLine("App-Version: ${appVersion(context)}")
			appendLine("Gerät: ${Build.MANUFACTURER} ${Build.MODEL}")
			appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
			appendLine("Sprache: ${Locale.getDefault()}")
			appendLine("Zeit: ${now()}")

			if (includeTechnical) {
				lastCrash(context)?.let {
					appendLine()
					appendLine("--- Letzter Absturz ---")
					appendLine(it.trim())
				}
				val log = readLog()
				if (log.isNotBlank()) {
					appendLine()
					appendLine("--- Protokoll (Warnungen und Fehler) ---")
					appendLine(log.trim())
				}
			}
		}.let { if (it.length > MAX_LENGTH) it.take(MAX_LENGTH) + "\n… (gekürzt)" else it }
	}

	/**
	 * Schickt den Bericht: mit [viaEmail] direkt in die E-Mail-App (Empfänger, Betreff und Text
	 * sind schon ausgefüllt, [attachment] = optionales Bildschirmfoto), sonst über das Teilen-Menü.
	 */
	fun send(context: Context, report: String, viaEmail: Boolean = false, attachment: Uri? = null, idea: Boolean = false) {
		val subject = (if (idea) "MEGA Untis Idee" else "MEGA Untis Fehlerbericht") + " (${appVersion(context)})"
		if (viaEmail && developerEmail.isNotBlank()) {
			val mail = if (attachment == null) {
				Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
			} else {
				Intent(Intent.ACTION_SEND).apply {
					type = "message/rfc822"
					putExtra(Intent.EXTRA_STREAM, attachment)
					clipData = android.content.ClipData.newRawUri("", attachment)
					addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
				}
			}
			mail.apply {
				putExtra(Intent.EXTRA_EMAIL, arrayOf(developerEmail))
				putExtra(Intent.EXTRA_SUBJECT, subject)
				putExtra(Intent.EXTRA_TEXT, report)
				addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			}
			try {
				context.startActivity(mail)
				return
			} catch (_: ActivityNotFoundException) {
				// keine E-Mail-App -> normales Teilen-Menü
			}
		}
		val share = Intent(Intent.ACTION_SEND).apply {
			type = if (attachment != null) "*/*" else "text/plain"
			putExtra(Intent.EXTRA_SUBJECT, subject)
			putExtra(Intent.EXTRA_TEXT, report)
			if (developerEmail.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(developerEmail))
			if (attachment != null) {
				putExtra(Intent.EXTRA_STREAM, attachment)
				clipData = android.content.ClipData.newRawUri("", attachment)
				addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
			}
		}
		context.startActivity(Intent.createChooser(share, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
	}

	/**
	 * Entfernt alles, was nach Zugangsdaten oder persönlichen Daten aussieht
	 * (Passwörter, Tokens, Cookies, Schlüssel, E-Mail-Adressen, lange Zufallszeichenketten).
	 */
	fun redact(text: String): String = text
		.replace(BEARER, "$1 ***")
		.replace(SECRET_PAIR) { "${it.groupValues[1]}${it.groupValues[2]}***" }
		.replace(JWT, "***")
		.replace(EMAIL, "***@***")
		.replace(LONG_TOKEN, "***")

	private val BEARER = Regex("(?i)\\b(bearer|basic)\\s+[^\\s\"',;]+")
	private val SECRET_PAIR = Regex(
		"(?i)\\b(password|passwd|pwd|secret|token|apikey|api_key|key|auth\\w*|cookie|set-cookie|jsessionid|sessionid|user(?:name)?|login)" +
			"(\"?\\s*[:=]\\s*\"?)" +
			"[^\\s\"'&,;}\\]]+"
	)
	private val JWT = Regex("eyJ[\\w-]+\\.[\\w-]+(\\.[\\w-]+)?")
	private val EMAIL = Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+")
	private val LONG_TOKEN = Regex("(?<![\\w.$])[A-Za-z0-9+/_=-]{32,}")

	/** Warnungen und Fehler aus dem eigenen Protokoll (Android zeigt Apps nur ihre eigenen Einträge) */
	private fun readLog(): String = runCatching {
		val process = ProcessBuilder("logcat", "-d", "-v", "time", "-t", MAX_LOG_LINES.toString(), "*:W")
			.redirectErrorStream(true)
			.start()
		val text = process.inputStream.bufferedReader().use { it.readText() }
		// waitFor mit Zeitlimit gibt es erst ab Android 8; readText() wartet ohnehin aufs Ende
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) process.waitFor(3, TimeUnit.SECONDS)
		process.destroy()
		redact(text)
	}.getOrDefault("")

	private fun appVersion(context: Context): String = runCatching {
		val info = context.packageManager.getPackageInfo(context.packageName, 0)
		"${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
	}.getOrDefault("?")

	private fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

	private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.GERMANY).format(Date())
}
