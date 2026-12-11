package com.sapuseven.untis.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.sapuseven.untis.glance.MegaWidgets
import com.sapuseven.untis.glance.R
import com.sapuseven.untis.glance.RefreshWidgetAction
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** Rahmen eines MEGA-Untis-Widgets: Kopfzeile mit Titel, Untertitel und Aktualisieren-Knopf */
@Composable
internal fun WidgetFrame(
	title: String,
	subtitle: String?,
	icon: Int,
	content: @Composable () -> Unit,
) {
	val context = LocalContext.current
	val open = MegaWidgets.launchIntent(context)
	Column(
		modifier = GlanceModifier
			.fillMaxSize()
			.background(GlanceTheme.colors.widgetBackground)
			.cornerRadius(24.dp)
			.padding(12.dp)
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp)
				.let { if (open != null) it.clickable(actionStartActivity(open)) else it }
		) {
			Image(
				provider = ImageProvider(icon),
				contentDescription = null,
				colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
				modifier = GlanceModifier.size(20.dp)
			)
			Column(modifier = GlanceModifier.defaultWeight().padding(start = 8.dp)) {
				Text(
					title,
					maxLines = 1,
					style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
				)
				subtitle?.let {
					Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
				}
			}
			Box(
				contentAlignment = Alignment.Center,
				modifier = GlanceModifier.size(36.dp).cornerRadius(18.dp).clickable(actionRunCallback<RefreshWidgetAction>())
			) {
				Image(
					provider = ImageProvider(R.drawable.feature_glance_refresh),
					contentDescription = com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_refresh),
					colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
					modifier = GlanceModifier.size(20.dp)
				)
			}
		}
		content()
	}
}

/** Mittig gesetzter Hinweis (lädt, nicht angemeldet, keine Mitteilungen …) */
@Composable
internal fun WidgetMessage(text: String) {
	Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.fillMaxSize().padding(8.dp)) {
		Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp))
	}
}

internal fun formatTime(context: Context, millis: Long): String =
	android.text.format.DateFormat.getTimeFormat(context).format(Date(millis))

internal fun formatDateTime(millis: Long): String =
	DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(millis))

/** Farben: halbtransparente Farben deckend machen (über hellem bzw. dunklem Widget-Hintergrund) */
internal object WidgetColors {
	private const val LIGHT_BACKGROUND = 0xFFF7F2FA.toInt()
	private const val DARK_BACKGROUND = 0xFF1D1B20.toInt()

	fun opaque(color: Int, dark: Boolean): Int {
		val alpha = (color ushr 24) and 0xFF
		if (alpha == 0xFF) return color
		val bg = if (dark) DARK_BACKGROUND else LIGHT_BACKGROUND
		val a = alpha / 255f
		fun mix(shift: Int) = (((color shr shift) and 0xFF) * a + ((bg shr shift) and 0xFF) * (1 - a)).roundToInt()
		return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
	}

	/** Schwarz oder Weiß – je nachdem, was auf [color] besser lesbar ist */
	fun onColor(color: Int): Int {
		fun channel(shift: Int): Double {
			val c = ((color shr shift) and 0xFF) / 255.0
			return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
		}
		val luminance = 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
		return if (luminance > 0.4) 0xDE000000.toInt() else 0xFFFFFFFF.toInt()
	}

	fun color(argb: Int) = Color(argb)
}
