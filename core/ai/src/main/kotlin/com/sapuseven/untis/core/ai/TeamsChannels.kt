package com.sapuseven.untis.core.ai

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject

/**
 * Teams-Kanal je Fach (Kurzname → Link). Gespeichert als JSON in `UserSettings.teamsChannels`.
 *
 * Den Link bekommt man in Teams über „⋯“ am Kanal → „Link zum Kanal abrufen“. Er öffnet die
 * Teams-App direkt im richtigen Kanal (ohne Anmeldung in MEGA Untis, ohne Schul-Administrator).
 */
/** Wann der Teams-Knopf bei einem Fach erscheint */
enum class TeamsMode {
	/** Nie */
	OFF,

	/** Nur wenn im Text ein Hinweis auf Teams erkannt wurde (Standard) */
	DETECTED,

	/** Immer, auch ohne erkannten Hinweis */
	ALWAYS,
}

object TeamsChannels {
	fun parse(json: String?): Map<String, String> {
		if (json.isNullOrBlank()) return emptyMap()
		return runCatching {
			val obj = JSONObject(json)
			obj.keys().asSequence().associateWith { obj.getString(it) }
		}.getOrDefault(emptyMap())
	}

	/** Wann der Teams-Knopf je Fach erscheint (Kurzname → Modus); fehlt ein Fach = [TeamsMode.DETECTED] */
	fun parseModes(json: String?): Map<String, TeamsMode> =
		parse(json).mapNotNull { (k, v) -> runCatching { TeamsMode.valueOf(v) }.getOrNull()?.let { k to it } }.toMap()

	fun serializeModes(map: Map<String, TeamsMode>): String =
		serialize(map.filterValues { it != TeamsMode.DETECTED }.mapValues { it.value.name })

	fun serialize(map: Map<String, String>): String =
		if (map.isEmpty()) "" else JSONObject(map.toSortedMap()).toString()

	/** Nimmt einen eingefügten Link an; null, wenn es kein Teams-Link ist */
	fun normalizeLink(input: String): String? {
		val text = input.trim()
		val link = Regex("https://teams\\.(microsoft\\.com|cloud\\.microsoft|live\\.com)/\\S*|msteams:\\S+")
			.find(text)?.value ?: return null
		return link.trimEnd('.', ',', ')', '>')
	}

	/** Öffnet einen Kanal in der Teams-App (oder im Browser, wenn Teams fehlt); false bei Fehler */
	fun open(context: Context, link: String): Boolean = openUri(context, Uri.parse(link))

	/** Öffnet die Teams-App ohne bestimmten Kanal */
	fun openApp(context: Context): Boolean {
		val launch = context.packageManager.getLaunchIntentForPackage(TEAMS_PACKAGE)
		if (launch != null) {
			return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
		}
		return openUri(context, Uri.parse("https://teams.microsoft.com/"))
	}

	private fun openUri(context: Context, uri: Uri): Boolean = try {
		context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		true
	} catch (_: ActivityNotFoundException) {
		false
	}

	const val TEAMS_PACKAGE = "com.microsoft.teams"
}
