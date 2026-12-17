package com.sapuseven.untis.core.ai

private const val MIRROR = "https://github.com/consti75/BetterUntis/releases/download/ki-modelle"

/** Austauschbar: neue Version des eigenen Modells = neue Adresse + Prüfsumme */
const val ASSISTANT_URL = "https://github.com/consti75/BetterUntis/releases/download/ki-modell-v1/megauntis-assistent-v1.litertlm"

/** Prüfsumme des eigenen Modells; null, solange es noch nicht veröffentlicht ist */
private val ASSISTANT_SHA256: String? = null

/**
 * Die KI-Modelle, die MEGA Untis bei Bedarf herunterlädt. Keins davon steckt in der App selbst.
 *
 * Alle liegen in GitHub-Releases dieses Projekts (kein fremder Server). Die freien Modelle sind
 * unveränderte Kopien (siehe tools/ki-modelle/), das MEGA-Untis-Modell ist selbst trainiert.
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
	),

	/** Eigenes, auf MEGA-Untis-Befehle trainiertes FunctionGemma 270M (Haupt-Assistent) */
	ASSISTANT_MEGA_UNTIS(
		id = "megauntis",
		fileName = "megauntis-assistent-v1.litertlm",
		url = ASSISTANT_URL,
		sha256 = ASSISTANT_SHA256,
		sizeBytes = 290_000_000L,
		license = AiLicense.GEMMA,
	),

	/** Qwen3 0.6B: Ersatz-Assistent, falls das eigene Modell nicht passt */
	ASSISTANT_QWEN3(
		id = "qwen3",
		fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
		url = "$MIRROR/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
		sha256 = "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0",
		sizeBytes = 343_490_560L,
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
