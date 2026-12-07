package com.sapuseven.untis.core.ui.utils

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

object TextUtils {
	fun isNullOrEmpty(obj: Any?): Boolean {
		return (obj?.toString()?.length ?: 0) == 0
	}

	private val urlRegex = """(?:https?://|www\.)[\w\-@:%_+.~#?&/=!$'()*,;\[\]]+""".toRegex(RegexOption.IGNORE_CASE)
	private const val TRAILING_PUNCTUATION = ".,;:!?'\")]}>"

	/** Alle Links im Text (MEGA Untis) – ohne Satzzeichen am Ende, „www.“ wird zu „https://www.“. */
	fun findUrls(text: String): List<String> =
		urlRegex.findAll(text).map { normalizeUrl(trimUrl(it.value)) }.distinct().toList()

	/** Entfernt Satzzeichen am Ende eines erkannten Links; Klammern nur, wenn sie nicht zum Link gehören. */
	private fun trimUrl(raw: String): String {
		var url = raw
		while (url.isNotEmpty() && url.last() in TRAILING_PUNCTUATION) {
			val last = url.last()
			val opening = when (last) { ')' -> '('; ']' -> '['; '}' -> '{'; else -> null }
			if (opening != null && url.count { it == opening } >= url.count { it == last }) break
			url = url.dropLast(1)
		}
		return url
	}

	/**
	 * Kurze Anzeige langer Links, z. B. „leifiphysik.de/…/kartoffelbatterie-heimversuch“.
	 * Angetippt wird trotzdem immer der vollständige Link.
	 */
	fun displayUrl(url: String, maxLength: Int = 42): String {
		if (url.length <= maxLength) return url
		val withoutScheme = url.substringAfter("://")
		val host = withoutScheme.substringBefore('/').removePrefix("www.")
		val path = withoutScheme.substringAfter('/', "").substringBefore('?').substringBefore('#').trimEnd('/')
		if (path.isEmpty()) return host
		val last = path.substringAfterLast('/').let { if (it.length > 32) it.take(31) + "…" else it }
		return if (path.contains('/')) "$host/…/$last" else "$host/$last"
	}

	fun normalizeUrl(url: String): String =
		if (url.startsWith("http://", true) || url.startsWith("https://", true)) url else "https://$url"

	@Composable
	fun annotateUrls(
		text: String,
		urlColor: Color = MaterialTheme.colorScheme.primary
	): AnnotatedString = buildAnnotatedString {
		var startIndex = 0
		while (startIndex < text.length) {
			// find the next match
			val match = urlRegex.find(text, startIndex)

			if (match == null) {
				// no more matches - append remaining text and return
				append(text.substring(startIndex))
				return@buildAnnotatedString
			}

			if (match.range.first > startIndex) {
				// matching url found with preceding text - append text first
				append(text.substring(startIndex, match.range.first))
			}

			// append matched url (ohne Satzzeichen am Ende)
			val url = trimUrl(match.value)
			appendUrl(url, urlColor)

			// set new start index to the end of the matched url
			startIndex = match.range.first + url.length
		}
	}

	private fun AnnotatedString.Builder.appendUrl(url: String, color: Color) {
		pushStringAnnotation("url", normalizeUrl(url))
		withStyle(style = SpanStyle(color = color, textDecoration = TextDecoration.Underline)) {
			append(displayUrl(url))
		}
		pop()
	}
}
