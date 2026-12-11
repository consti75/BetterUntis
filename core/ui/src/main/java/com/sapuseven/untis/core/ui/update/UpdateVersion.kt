package com.sapuseven.untis.core.ui.update

/**
 * Reine Vergleichslogik für App-Updates (ohne Android, damit sie getestet werden kann).
 */
object UpdateVersion {
	private val BUILD_TAG = Regex("^build-(\\d+)$")
	private val VERSION = Regex("(\\d+(?:\\.\\d+)*)")

	/** Build-Nummer aus einem Release-Tag wie „build-45“ */
	fun buildOf(tag: String): Int? = BUILD_TAG.find(tag.trim())?.groupValues?.get(1)?.toIntOrNull()

	/** Versionsnummer aus Texten wie „MEGA Untis 2.1.0“ oder „2.0.5-DEBUG“ */
	fun versionOf(text: String): List<Int>? =
		VERSION.find(text)?.groupValues?.get(1)?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.isNotEmpty() }

	/** -1, 0 oder 1 wie bei compareTo; fehlende Stellen zählen als 0 */
	fun compare(a: List<Int>, b: List<Int>): Int {
		for (i in 0 until maxOf(a.size, b.size)) {
			val c = (a.getOrElse(i) { 0 }).compareTo(b.getOrElse(i) { 0 })
			if (c != 0) return c
		}
		return 0
	}

	/**
	 * Ist das Release neuer als die installierte App?
	 * - Mit bekannter eigener Build-Nummer (App aus GitHub Actions) zählt die Build-Nummer.
	 * - Sonst (selbst gebaut) nur die Versionsnummer.
	 */
	fun isNewer(releaseTag: String, releaseVersion: String, currentVersion: String, currentBuild: Int): Boolean {
		val releaseBuild = buildOf(releaseTag)
		if (currentBuild > 0 && releaseBuild != null) return releaseBuild > currentBuild
		val r = versionOf(releaseVersion) ?: return false
		val c = versionOf(currentVersion) ?: return false
		return compare(r, c) > 0
	}

	/** Wählt die Handy-APK (nicht die Uhr-APK „MEGA-Untis-Uhr-…“) */
	fun phoneApk(names: List<String>): String? =
		names.firstOrNull { it.startsWith("MEGA-Untis-") && !it.startsWith("MEGA-Untis-Uhr-") && it.endsWith(".apk") }

	/** Kürzt die Release-Beschreibung auf die Änderungen (ohne Installationshinweise und Fußzeile) */
	fun cleanNotes(body: String): String = body
		.substringBefore("### Installieren")
		.lines()
		.filterNot { it.trim().startsWith("<sub>") }
		.joinToString("\n") { line ->
			line.trimEnd()
				.replace(Regex("^#{1,6}\\s*"), "")
				.replace("**", "")
				.replace("`", "")
		}
		.trim()

	/**
	 * Fasst Releases (Build, Version, Text) zu einer Liste je Version zusammen:
	 * neueste Version zuerst, je Version der Text des neuesten Builds, leere Texte fallen weg.
	 */
	fun historyOf(releases: List<Triple<Int, String, String>>): List<Pair<String, String>> =
		releases
			.filter { it.third.isNotBlank() }
			.sortedByDescending { it.first }
			.distinctBy { it.second }
			.sortedWith { a, b -> compare(versionOf(b.second) ?: emptyList(), versionOf(a.second) ?: emptyList()) }
			.map { it.second to it.third }
}
