package com.sapuseven.untis.core.ai.assistant

import org.json.JSONObject

/**
 * Liest Befehle aus der rohen Textantwort, falls LiteRT-LM sie nicht schon selbst erkannt hat.
 *
 * Unterstützt:
 * - FunctionGemma: `<start_function_call>call:name{key:<escape>wert<escape>,…}<end_function_call>`
 * - Qwen: `<tool_call>{"name": "…", "arguments": {…}}</tool_call>`
 */
object ToolCallParser {
	private const val ESCAPE = "<escape>"
	private val GEMMA_ARG = Regex("""([a-zA-Z_]+):(?:<escape>(.*?)<escape>|([^,}]*))""", RegexOption.DOT_MATCHES_ALL)
	private val QWEN_CALL = Regex("""<tool_call>\s*(\{.*?\})\s*</tool_call>""", RegexOption.DOT_MATCHES_ALL)
	private val THINK = Regex("""<think>.*?</think>""", RegexOption.DOT_MATCHES_ALL)

	fun parse(raw: String): AssistantResult {
		val text = raw.replace(THINK, "").trim()
		val calls = parseGemma(text) + parseQwen(text)
		if (calls.isNotEmpty()) return AssistantResult.Calls(calls)
		if (text.contains(AssistantTools.OUT_OF_SCOPE)) return AssistantResult.OutOfScope
		return AssistantResult.NotUnderstood(text)
	}

	private fun parseGemma(text: String): List<AssistantCall> {
		val calls = mutableListOf<AssistantCall>()
		var from = 0
		while (true) {
			val start = text.indexOf("call:", from).takeIf { it >= 0 } ?: break
			val brace = text.indexOf('{', start).takeIf { it >= 0 } ?: break
			val name = text.substring(start + 5, brace).trim()
			// Ende der Klammer suchen – Kommas und Klammern innerhalb von <escape>…<escape> zählen nicht
			var i = brace + 1
			var escaped = false
			var end = -1
			while (i < text.length) {
				if (text.startsWith(ESCAPE, i)) { escaped = !escaped; i += ESCAPE.length; continue }
				if (!escaped && text[i] == '}') { end = i; break }
				i++
			}
			if (end < 0) end = text.length
			if (name in AssistantTools.ALL) {
				val body = text.substring(brace + 1, end)
				val args = GEMMA_ARG.findAll(body).associate { a ->
					a.groupValues[1] to (a.groups[2]?.value ?: a.groupValues[3]).trim()
				}
				calls += AssistantCall(name, args)
			}
			from = end.coerceAtLeast(start + 5)
		}
		return calls
	}

	private fun parseQwen(text: String): List<AssistantCall> = QWEN_CALL.findAll(text).mapNotNull { m ->
		runCatching {
			val obj = JSONObject(m.groupValues[1])
			val name = obj.getString("name")
			if (name !in AssistantTools.ALL) return@mapNotNull null
			val argsObj = obj.optJSONObject("arguments") ?: JSONObject()
			AssistantCall(name, argsObj.keys().asSequence().associateWith { argsObj.opt(it)?.toString().orEmpty() })
		}.getOrNull()
	}.toList()

	/** Werte aus LiteRT-LM (können Zahlen oder Listen sein) als Text */
	fun stringArgs(map: Map<String, Any?>): Map<String, String> =
		map.mapNotNull { (k, v) -> v?.let { k to it.toString().removeSurrounding("\"") } }.toMap()
}
