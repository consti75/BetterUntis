package com.sapuseven.untis.core.ai

private const val MIRROR = "https://github.com/consti75/BetterUntis/releases/download/ki-modelle"

/**
 * Die KI-Modelle, die MEGA Untis bei Bedarf herunterlädt. Keins davon steckt in der App selbst.
 *
 * Alle liegen in GitHub-Releases dieses Projekts (kein fremder Server). Das Modell ist eine
 * unveränderte Kopie (siehe tools/ki-modelle/).
 *
 * @property sha256 erwartete Prüfsumme; null = noch nicht veröffentlicht (Download gesperrt)
 * @property sizeBytes Größe der Datei (für die Anzeige vor dem Download)
 */
enum class AiModel(
	val id: String,
	val fileName: String,
	val url: String,
	val sha256: String?,
	val sizeBytes: Long,
	val license: AiLicense,
) {
	/** EmbeddingGemma 2 (Text, 270M): erkennt Teams-Hinweise in Infotexten */
	TEAMS_EMBEDDING(
		id = "embeddinggemma",
		fileName = "embeddinggemma-2-text-270m.litertlm",
		url = "$MIRROR/embeddinggemma-2-text-270m.litertlm",
		sha256 = "2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb",
		sizeBytes = 164_626_432L,
		license = AiLicense.APACHE_2,
	);

	/** Ist das Modell schon veröffentlicht? */
	val available: Boolean get() = sha256 != null

	companion object {
		fun byId(id: String): AiModel? = entries.firstOrNull { it.id == id }
	}
}

/** Lizenz eines Modells; Gemma-Modelle müssen die Gemma-Nutzungsbedingungen anzeigen */
enum class AiLicense(val url: String) {
	APACHE_2("https://www.apache.org/licenses/LICENSE-2.0"),
	GEMMA("https://ai.google.dev/gemma/terms"),
}
