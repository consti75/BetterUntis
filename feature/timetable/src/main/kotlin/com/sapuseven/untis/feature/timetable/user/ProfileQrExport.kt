package com.sapuseven.untis.feature.timetable.user

/**
 * QR-Code zum Übertragen eines Profils auf ein anderes Gerät (MEGA Untis).
 *
 * Gleiches Format wie der QR-Code im WebUntis-Profil (`untis://setschool`, Reihenfolge
 * `url`, `school`, `user`, `key`), damit ihn auch die offizielle Untis-App lesen kann.
 * Der Inhalt enthält den Zugangsschlüssel: Er wird nur im Speicher gehalten und nie
 * protokolliert oder zwischengespeichert.
 *
 * Nach UntisPlus (Commits 452ca920 und a1395b94), für MEGA Untis angepasst.
 */
object ProfileQrExport {
	private const val BASE_URI = "untis://setschool"
	private const val HEX = "0123456789ABCDEF"

	fun buildUri(url: String?, school: String?, user: String?, key: String?): String {
		val params = listOfNotNull(
			url?.takeIf { it.isNotBlank() }?.let { "url" to it },
			school?.takeIf { it.isNotBlank() }?.let { "school" to it },
			user?.takeIf { it.isNotBlank() }?.let { "user" to it },
			key?.takeIf { it.isNotBlank() }?.let { "key" to it },
		)
		if (params.isEmpty()) return BASE_URI
		return params.joinToString("&", prefix = "$BASE_URI?") { (name, value) -> "$name=${encode(value)}" }
	}

	/** Servername aus der API-Adresse, z. B. „nessa.webuntis.com“ */
	fun hostOf(apiUrl: String): String? =
		Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://([^/:?#]+)""").find(apiUrl.trim())?.groupValues?.get(1)

	/** Prozent-Kodierung nach RFC 3986 (Android dekodiert das mit Uri.getQueryParameter) */
	private fun encode(value: String): String = buildString {
		val allowed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"
		for (byte in value.encodeToByteArray()) {
			val code = byte.toInt() and 0xFF
			if (code.toChar() in allowed) append(code.toChar())
			else append('%').append(HEX[code shr 4]).append(HEX[code and 0xF])
		}
	}
}
