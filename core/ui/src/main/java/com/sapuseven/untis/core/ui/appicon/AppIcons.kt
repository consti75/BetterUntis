package com.sapuseven.untis.core.ui.appicon

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.sapuseven.untis.core.ui.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Wählbare App-Symbole (MEGA Untis).
 *
 * Jedes Symbol ist ein eigener Starteintrag (`activity-alias` im Manifest der App).
 * Zum Wechseln wird der gewünschte Eintrag aktiviert und alle anderen deaktiviert.
 * Die Namen hier müssen genau zu den Einträgen im Manifest passen.
 */
enum class AppIcon(
	val alias: String,
	@StringRes val label: Int,
	@ColorRes val background: Int,
	@DrawableRes val foreground: Int,
	/** Hintergrund als Bild (Farbverlauf) statt einfarbig */
	@DrawableRes val backgroundDrawable: Int? = null,
	/** Gruppe in der Auswahl (wie bei Firefox: Vorgestellt / Einfarbig / Verläufe) */
	val category: Category = Category.CLASSIC,
) {
	MEGA("Mega", R.string.core_ui_app_icon_mega, R.color.app_icon_bg_u_purple, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega, Category.FEATURED),

	// Abwandlungen des MEGA-Symbols
	MEGA_GLASS("MegaGlass", R.string.core_ui_app_icon_mega_glass, R.color.app_icon_bg_u_purple, R.drawable.app_icon_fg_mega_glass, R.drawable.app_icon_bg_mega_glass, Category.FEATURED),
	MEGA_NEON("MegaNeon", R.string.core_ui_app_icon_mega_neon, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega_neon, R.drawable.app_icon_bg_mega_neon, Category.FEATURED),
	MEGA_PIXEL("MegaPixel", R.string.core_ui_app_icon_mega_pixel, R.color.app_icon_bg_u_blue, R.drawable.app_icon_fg_mega_pixel, R.drawable.app_icon_bg_mega_pixel, Category.FEATURED),
	MEGA_MINIMAL("MegaMinimal", R.string.core_ui_app_icon_mega_minimal, R.color.app_icon_bg_classic, R.drawable.app_icon_fg_mega_minimal, R.drawable.app_icon_bg_mega_minimal, Category.FEATURED),
	MEGA_NIGHT("MegaNight", R.string.core_ui_app_icon_mega_night, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_night, Category.FEATURED),
	MEGA_RAINBOW("MegaRainbow", R.string.core_ui_app_icon_mega_rainbow, R.color.app_icon_bg_classic, R.drawable.app_icon_fg_mega_rainbow, R.drawable.app_icon_bg_mega_rainbow, Category.FEATURED),
	MEGA_FLAME("MegaFlame", R.string.core_ui_app_icon_mega_flame, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega_flame, R.drawable.app_icon_bg_mega_flame, Category.FEATURED),

	MEGA_LIGHT("MegaLight", R.string.core_ui_app_icon_mega_light, R.color.app_icon_bg_classic, R.drawable.app_icon_fg_mega_ink, R.drawable.app_icon_bg_mega_light, Category.SOLID),
	MEGA_DARK("MegaDark", R.string.core_ui_app_icon_mega_dark, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_dark, Category.SOLID),
	MEGA_RED("MegaRed", R.string.core_ui_app_icon_mega_red, R.color.app_icon_bg_u_red, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_red, Category.SOLID),
	MEGA_GREEN("MegaGreen", R.string.core_ui_app_icon_mega_green, R.color.app_icon_bg_u_green, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_green, Category.SOLID),
	MEGA_BLUE("MegaBlue", R.string.core_ui_app_icon_mega_blue, R.color.app_icon_bg_u_blue, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_blue, Category.SOLID),
	MEGA_VIOLET("MegaViolet", R.string.core_ui_app_icon_mega_violet, R.color.app_icon_bg_u_purple, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_violet, Category.SOLID),

	MEGA_SUNRISE("MegaSunrise", R.string.core_ui_app_icon_mega_sunrise, R.color.app_icon_bg_u_red, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_sunrise, Category.GRADIENT),
	MEGA_GOLDEN("MegaGolden", R.string.core_ui_app_icon_mega_golden, R.color.app_icon_bg_u_red, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_golden, Category.GRADIENT),
	MEGA_SUNSET("MegaSunset", R.string.core_ui_app_icon_mega_sunset, R.color.app_icon_bg_u_pink, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_sunset, Category.GRADIENT),
	MEGA_OCEAN("MegaOcean", R.string.core_ui_app_icon_mega_ocean, R.color.app_icon_bg_u_blue, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_ocean, Category.GRADIENT),
	MEGA_BLUEHOUR("MegaBluehour", R.string.core_ui_app_icon_mega_bluehour, R.color.app_icon_bg_u_blue, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_bluehour, Category.GRADIENT),
	MEGA_DUSK("MegaDusk", R.string.core_ui_app_icon_mega_dusk, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_dusk, Category.GRADIENT),
	MEGA_AURORA("MegaAurora", R.string.core_ui_app_icon_mega_aurora, R.color.app_icon_bg_u_teal, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_aurora, Category.GRADIENT),
	MEGA_MIDNIGHT("MegaMidnight", R.string.core_ui_app_icon_mega_midnight, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_mega, R.drawable.app_icon_bg_mega_midnight, Category.GRADIENT),

	// Ältere Symbole
	CLASSIC("Classic", R.string.core_ui_app_icon_classic, R.color.app_icon_bg_classic, R.drawable.app_icon_fg_classic),
	CLASSIC_DARK("ClassicDark", R.string.core_ui_app_icon_classic_dark, R.color.app_icon_bg_classic_dark, R.drawable.app_icon_fg_classic),
	CLASSIC_RED("ClassicRed", R.string.core_ui_app_icon_classic_red, R.color.app_icon_bg_classic_red, R.drawable.app_icon_fg_classic_white),
	GRID_LIGHT("GridLight", R.string.core_ui_app_icon_grid_light, R.color.app_icon_bg_grid_light, R.drawable.app_icon_fg_grid_light),
	GRID_DARK("GridDark", R.string.core_ui_app_icon_grid_dark, R.color.app_icon_bg_grid_dark, R.drawable.app_icon_fg_grid_dark),
	CALENDAR("Calendar", R.string.core_ui_app_icon_calendar, R.color.app_icon_bg_calendar, R.drawable.app_icon_fg_calendar),
	U_BLUE("UBlue", R.string.core_ui_app_icon_u_blue, R.color.app_icon_bg_u_blue, R.drawable.app_icon_fg_u),
	U_GREEN("UGreen", R.string.core_ui_app_icon_u_green, R.color.app_icon_bg_u_green, R.drawable.app_icon_fg_u),
	U_PURPLE("UPurple", R.string.core_ui_app_icon_u_purple, R.color.app_icon_bg_u_purple, R.drawable.app_icon_fg_u),
	U_RED("URed", R.string.core_ui_app_icon_u_red, R.color.app_icon_bg_u_red, R.drawable.app_icon_fg_u),
	U_TEAL("UTeal", R.string.core_ui_app_icon_u_teal, R.color.app_icon_bg_u_teal, R.drawable.app_icon_fg_u),
	U_PINK("UPink", R.string.core_ui_app_icon_u_pink, R.color.app_icon_bg_u_pink, R.drawable.app_icon_fg_u),
	U_BLACK("UBlack", R.string.core_ui_app_icon_u_black, R.color.app_icon_bg_u_black, R.drawable.app_icon_fg_u);

	enum class Category(@StringRes val label: Int) {
		FEATURED(R.string.core_ui_app_icon_category_featured),
		SOLID(R.string.core_ui_app_icon_category_solid),
		GRADIENT(R.string.core_ui_app_icon_category_gradient),
		CLASSIC(R.string.core_ui_app_icon_category_classic),
	}

	fun component(context: Context) = ComponentName(context.packageName, "$ALIAS_PACKAGE.$alias")

	companion object {
		/** Paket der Einträge im Manifest (relativ zum Namespace der App) */
		const val ALIAS_PACKAGE = "com.sapuseven.untis.icon"
		private const val MAIN_ACTIVITY = "com.sapuseven.untis.activity.MainActivity"

		/** Symbol nach der Installation (im Manifest als einziges aktiv) */
		val DEFAULT = MEGA

		/**
		 * Einmalig nach dem Update auf 2.0.4: alle bekommen das neue MEGA-Symbol.
		 * Das alte Symbol kann danach in den Einstellungen wieder gewählt werden.
		 */
		fun migrate(context: Context) {
			val prefs = context.getSharedPreferences("app_icon", Context.MODE_PRIVATE)
			if (prefs.getBoolean(MIGRATION_KEY, false)) return
			if (current(context) != DEFAULT) apply(context, DEFAULT)
			prefs.edit().putBoolean(MIGRATION_KEY, true).apply()
		}

		private const val MIGRATION_KEY = "mega_icon_2_0_4"

		/** Aktuell aktives Symbol */
		fun current(context: Context): AppIcon {
			val pm = context.packageManager
			return entries.firstOrNull { icon ->
				when (pm.getComponentEnabledSetting(icon.component(context))) {
					PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
					PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == DEFAULT // im Manifest nur das Standard-Symbol aktiv
					else -> false
				}
			} ?: DEFAULT
		}

		/** Wechselt das App-Symbol. Der Startbildschirm braucht manchmal ein paar Sekunden. */
		fun apply(context: Context, icon: AppIcon) {
			val pm = context.packageManager
			// Erst das neue aktivieren, dann die anderen aus – so gibt es nie "kein Symbol"
			pm.setComponentEnabledSetting(
				icon.component(context),
				PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
				PackageManager.DONT_KILL_APP
			)
			entries.filter { it != icon }.forEach {
				pm.setComponentEnabledSetting(
					it.component(context),
					PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
					PackageManager.DONT_KILL_APP
				)
			}
		}

		fun canPinShortcut(context: Context) = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

		/**
		 * Legt aus einem eigenen Bild eine Verknüpfung auf dem Startbildschirm an.
		 * (Android erlaubt Apps nicht, ein beliebiges Bild als echtes App-Symbol zu setzen –
		 * die Verknüpfung öffnet die App aber genauso.)
		 * @return `false`, wenn der Startbildschirm das nicht unterstützt oder das Bild nicht lesbar ist
		 */
		suspend fun pinShortcutFromImage(context: Context, image: Uri, label: String): Boolean {
			val bitmap = withContext(Dispatchers.IO) { loadSquareBitmap(context, image, 432) } ?: return false
			if (!canPinShortcut(context)) return false
			val intent = Intent(Intent.ACTION_MAIN)
				.setClassName(context.packageName, MAIN_ACTIVITY)
				.addCategory(Intent.CATEGORY_LAUNCHER)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
			val shortcut = ShortcutInfoCompat.Builder(context, "custom_icon_${System.currentTimeMillis()}")
				.setShortLabel(label)
				.setLongLabel(label)
				.setIcon(IconCompat.createWithAdaptiveBitmap(bitmap))
				.setIntent(intent)
				.build()
			return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
		}

		/** Lädt das Bild verkleinert und schneidet die Mitte quadratisch aus */
		private fun loadSquareBitmap(context: Context, uri: Uri, size: Int): Bitmap? = runCatching {
			val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
			context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
			if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
			var sample = 1
			while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
			val source = context.contentResolver.openInputStream(uri)?.use {
				BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
			} ?: return null
			val side = min(source.width, source.height)
			val left = (source.width - side) / 2
			val top = (source.height - side) / 2
			val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
			Canvas(result).drawBitmap(
				source,
				Rect(left, top, left + side, top + side),
				Rect(0, 0, size, size),
				Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
			)
			if (source != result) source.recycle()
			result
		}.getOrNull()
	}
}
