package com.sapuseven.untis.core.ui.common

import android.text.Html
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.utils.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset

/** Vorschau-Daten einer Webseite (Titel, Beschreibung, Bild) – MEGA Untis. */
data class LinkPreviewData(
	val url: String,
	val title: String? = null,
	val description: String? = null,
	val imageUrl: String? = null,
	val siteName: String? = null,
) {
	/** Echte Vorschau: Titel plus Bild oder Beschreibung */
	val isRich: Boolean get() = !title.isNullOrBlank() && (imageUrl != null || !description.isNullOrBlank())
}

/**
 * Text mit anklickbaren Links und darunter je Link eine Vorschau-Karte (max. [maxPreviews]).
 */
@Composable
fun LinkifiedText(
	text: String,
	modifier: Modifier = Modifier,
	style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
	maxPreviews: Int = 3,
) {
	val uriHandler = LocalUriHandler.current
	val urls = androidx.compose.runtime.remember(text) { TextUtils.findUrls(text) }
	Column(modifier) {
		androidx.compose.foundation.text.selection.SelectionContainer {
			ClickableUrlText(text, style = style) { runCatching { uriHandler.openUri(it) } }
		}
		urls.take(maxPreviews).forEach { url ->
			LinkPreviewCard(url, Modifier.padding(top = 10.dp)) { runCatching { uriHandler.openUri(url) } }
		}
	}
}

/**
 * Karte mit Bild, Titel, Beschreibung und Seite eines Links. Tippen öffnet den Link.
 * Erscheint nur, wenn die Seite wirklich eine Vorschau liefert (Titel plus Bild oder Beschreibung) –
 * sonst bleibt es beim anklickbaren Link.
 */
@Composable
fun LinkPreviewCard(url: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
	val preview by produceState<LinkPreviewData?>(LinkPreviewLoader.cached(url), url) {
		if (value == null) value = LinkPreviewLoader.load(url)
	}
	val data = preview?.takeIf { it.isRich }

	androidx.compose.animation.AnimatedVisibility(
		visible = data != null,
		enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
		modifier = modifier
	) {
		val loaded = data ?: return@AnimatedVisibility
		val shape = RoundedCornerShape(16.dp)
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.clip(shape)
				.background(MaterialTheme.colorScheme.surfaceContainerLowest)
				.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
				.clickable(onClick = onClick)
		) {
			loaded.imageUrl?.let { image ->
				SubcomposeAsyncImage(
					model = image,
					contentDescription = null,
					contentScale = ContentScale.Crop,
					loading = { Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) },
					error = {},
					modifier = Modifier
						.fillMaxWidth()
						.aspectRatio(1.91f)
						.heightIn(max = 200.dp)
				)
			}
			Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
				Row(verticalAlignment = Alignment.CenterVertically) {
					Icon(
						painterResource(R.drawable.core_ui_link), null,
						Modifier.size(14.dp),
						tint = MaterialTheme.colorScheme.primary
					)
					Spacer(Modifier.width(6.dp))
					Text(
						text = loaded.siteName?.takeIf { it.isNotBlank() } ?: domainOf(url),
						style = MaterialTheme.typography.labelMedium,
						color = MaterialTheme.colorScheme.primary,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
					Icon(
						painterResource(R.drawable.core_ui_open_in_new),
						contentDescription = stringResource(R.string.core_ui_link_open),
						tint = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.size(16.dp)
					)
				}
				Text(
					text = loaded.title.orEmpty(),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.SemiBold,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(top = 4.dp)
				)
				loaded.description?.let {
					Text(
						it,
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						maxLines = 3,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.padding(top = 2.dp)
					)
				}
			}
		}
	}
}

private fun domainOf(url: String): String =
	runCatching { URL(url).host.removePrefix("www.") }.getOrDefault(url)

/**
 * Lädt Open-Graph-Daten einer Seite (og:title, og:image, …). Ergebnisse werden im Speicher gehalten,
 * damit beim Wischen zwischen Stunden nichts neu geladen werden muss.
 */
object LinkPreviewLoader {
	private val cache = LruCache<String, LinkPreviewData>(64)
	private const val MAX_BYTES = 512 * 1024
	private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

	fun cached(url: String): LinkPreviewData? = cache.get(url)

	suspend fun load(url: String): LinkPreviewData {
		cache.get(url)?.let { return it }
		val result = withTimeoutOrNull(10_000) {
			withContext(Dispatchers.IO) {
				runCatching { youTube(url) ?: fetchOpenGraph(url) }.getOrNull()
			}
		} ?: LinkPreviewData(url)
		cache.put(url, result)
		return result
	}

	private val youTubeRegex = Regex("""(?:youtube\.com/(?:watch\?.*v=|shorts/|embed/)|youtu\.be/)([\w-]{6,})""", RegexOption.IGNORE_CASE)

	/** YouTube liefert ohne Cookie-Zustimmung oft keine Vorschau – deshalb über oEmbed. */
	private fun youTube(url: String): LinkPreviewData? {
		if (youTubeRegex.find(url) == null) return null
		val api = "https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode(url, "UTF-8")
		val (body, _) = get(api) ?: return null
		val json = JSONObject(body)
		return LinkPreviewData(
			url = url,
			title = json.optString("title").ifBlank { null },
			description = json.optString("author_name").ifBlank { null },
			imageUrl = json.optString("thumbnail_url").ifBlank { null },
			siteName = "YouTube",
		)
	}

	private fun fetchOpenGraph(url: String): LinkPreviewData? {
		val (html, finalUrl) = get(url, htmlOnly = true) ?: return null
		val head = html.substringBefore("</head>", html)
		val meta = mutableMapOf<String, String>()
		Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE).findAll(head).forEach { tag ->
			val attrs = attributes(tag.value)
			val key = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])?.lowercase() ?: return@forEach
			val content = attrs["content"]?.let(::decode)?.takeIf { it.isNotBlank() } ?: return@forEach
			meta.putIfAbsent(key, content)
		}
		val title = meta["og:title"] ?: meta["twitter:title"]
		?: Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
			.find(head)?.groupValues?.get(1)?.let(::decode)?.takeIf { it.isNotBlank() }
		val description = meta["og:description"] ?: meta["twitter:description"] ?: meta["description"]
		val image = (meta["og:image"] ?: meta["og:image:url"] ?: meta["twitter:image"] ?: meta["twitter:image:src"])
			?.let { runCatching { URL(URL(finalUrl), it).toString() }.getOrNull() }
			?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
		return LinkPreviewData(
			url = url,
			title = title?.trim()?.take(200),
			description = description?.trim()?.take(300),
			imageUrl = image,
			siteName = meta["og:site_name"]?.trim(),
		)
	}

	private fun attributes(tag: String): Map<String, String> =
		Regex("""([\w:-]+)\s*=\s*("([^"]*)"|'([^']*)')""").findAll(tag).associate {
			it.groupValues[1].lowercase() to (it.groupValues[3].ifEmpty { it.groupValues[4] })
		}

	@Suppress("DEPRECATION")
	private fun decode(s: String): String =
		Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().replace(Regex("\\s+"), " ").trim()

	/** GET mit bis zu 5 Weiterleitungen (auch http→https). Gibt Text und End-URL zurück. */
	private fun get(start: String, htmlOnly: Boolean = false): Pair<String, String>? {
		var current = start
		repeat(5) {
			val connection = (URL(current).openConnection() as HttpURLConnection).apply {
				instanceFollowRedirects = false
				connectTimeout = 6_000
				readTimeout = 6_000
				setRequestProperty("User-Agent", USER_AGENT)
				setRequestProperty("Accept", if (htmlOnly) "text/html,application/xhtml+xml" else "*/*")
				setRequestProperty("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
			}
			try {
				val code = connection.responseCode
				if (code in 300..399) {
					val location = connection.getHeaderField("Location") ?: return null
					current = URL(URL(current), location).toString()
					return@repeat
				}
				if (code !in 200..299) return null
				val type = connection.contentType.orEmpty()
				if (htmlOnly && !type.contains("html", true)) return null
				val charset = Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(type)?.groupValues?.get(1)
					?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
				val bytes = connection.inputStream.use { input ->
					val buffer = java.io.ByteArrayOutputStream()
					val chunk = ByteArray(8 * 1024)
					while (buffer.size() < MAX_BYTES) {
						val read = input.read(chunk)
						if (read < 0) break
						buffer.write(chunk, 0, read)
					}
					buffer.toByteArray()
				}
				return String(bytes, charset) to current
			} finally {
				connection.disconnect()
			}
		}
		return null
	}
}
