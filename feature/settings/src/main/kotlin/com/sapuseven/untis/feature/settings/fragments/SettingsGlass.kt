package com.sapuseven.untis.feature.settings.fragments

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sapuseven.compose.protostore.ui.preferences.ColorPreference
import com.sapuseven.untis.feature.settings.preference.ListPreference
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.untis.feature.settings.preference.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.SliderPreference
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.untis.core.datastore.model.GlassColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaGlassColorDefaults
import com.sapuseven.untis.core.ui.mega.MegaGlassDefaults
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.glassFill
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import com.sapuseven.untis.core.ui.mega.megaDesignOf
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.feature.settings.search.searchTarget
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unterseite „Glas-Optik“ (MEGA Untis): Farben hinter dem Glas (passend zum Design, zum
 * Stundenplan, bunt, eigene oder keine), Farbstärke, Deckkraft, Unschärfe, Lichtkante und Tönung –
 * mit Live-Vorschau. Die Regler sind den Glas-Leisten und Glas-Menüs von Morphe nachempfunden
 * (https://github.com/MorpheApp/morphe-patches, GPLv3).
 */
@Composable
fun SettingsGlass(viewModel: SettingsViewModel) {
	val data = viewModel.userSettingsDataSource
	val settings by data.getSettings().collectAsState(initial = null)
	val standardLabel = stringResource(R.string.feature_settings_mega_standard)
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val colorMode = settings?.megaGlassColorMode ?: GlassColorMode.GLASS_COLOR_THEME

	PreferenceGroup(stringResource(R.string.feature_settings_mega_glass_group_general)) {
		// Experimentell: Glas-Optik der Leiste in der ganzen App
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_everywhere)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_everywhere),
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_everywhere_desc)) },
			settingsDataSource = data,
			value = { it.megaGlassEverywhere },
			onValueChange = { megaGlassEverywhere = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_blur)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_blur),
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_blur_desc)) },
			settingsDataSource = data,
			value = { it.megaGlassBlur },
			onValueChange = { megaGlassBlur = it }
		)

	}

	// Energiesparmodus: weniger Effekte (Glas-Unschärfe aus, kürzere Übergänge)
	PreferenceGroup(stringResource(R.string.feature_settings_mega_power_group)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_power_save)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_power_save),
			summary = { Text(stringResource(R.string.feature_settings_mega_power_save_desc)) },
			settingsDataSource = data,
			value = { it.megaPowerSaveReduce },
			onValueChange = { megaPowerSaveReduce = it }
		)

		// Zusätzlich bei niedrigem Akku – nur, wenn die Reduzierung an ist
		if (settings?.megaPowerSaveReduce != false) {
			SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_power_low_battery)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_power_low_battery),
				summary = { Text(stringResource(R.string.feature_settings_mega_power_low_battery_desc)) },
				settingsDataSource = data,
				value = { it.megaPowerSaveLowBattery },
				onValueChange = { megaPowerSaveLowBattery = it }
			)
		}
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_glass_group_colors)) {
		ListPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_colors)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_colors),
			supportingContent = { value, _ -> Text(value.second) },
			entries = arrayOf("0", "1", "2", "3", "4"),
			entryLabels = stringArrayResource(R.array.feature_settings_mega_glass_colors_entries),
			settingsDataSource = data,
			value = { it.megaGlassColorModeValue.coerceIn(0, 4).toString() },
			onValueChange = { megaGlassColorMode = GlassColorMode.forNumber(it.toInt()) ?: GlassColorMode.GLASS_COLOR_THEME }
		)

		// Eigene Farben nur, wenn „Eigene Farben“ gewählt ist
		if (colorMode == GlassColorMode.GLASS_COLOR_CUSTOM) {
			listOf(
				Triple(R.string.feature_settings_mega_glass_color1, MegaGlassColorDefaults.COLOR1, 1),
				Triple(R.string.feature_settings_mega_glass_color2, MegaGlassColorDefaults.COLOR2, 2),
				Triple(R.string.feature_settings_mega_glass_color3, MegaGlassColorDefaults.COLOR3, 3),
			).forEach { (title, default, index) ->
				ColorPreference(
					title = { Text(stringResource(title)) },
					modifier = Modifier.searchTarget(title),
					settingsDataSource = data,
					value = {
						when (index) {
							1 -> it.megaGlassColor1.withDefault(it.hasMegaGlassColor1(), default)
							2 -> it.megaGlassColor2.withDefault(it.hasMegaGlassColor2(), default)
							else -> it.megaGlassColor3.withDefault(it.hasMegaGlassColor3(), default)
						}
					},
					onValueChange = { color ->
						when (index) {
							1 -> if (color == null) clearMegaGlassColor1() else megaGlassColor1 = color
							2 -> if (color == null) clearMegaGlassColor2() else megaGlassColor2 = color
							else -> if (color == null) clearMegaGlassColor3() else megaGlassColor3 = color
						}
					},
					defaultColor = Color(default),
					defaultColorLabel = standardLabel
				)
			}

		}

		if (colorMode != GlassColorMode.GLASS_COLOR_PLAIN) {
			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_glass_color_strength)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_glass_color_strength_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_color_strength),
				valueRange = 0f..200f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaGlassColorStrength.toFloat() },
				onValueChange = { megaGlassColorStrength = it.roundToInt() }
			)

		}

		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_tint)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_tint),
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_tint_desc)) },
			settingsDataSource = data,
			value = { it.megaGlassTint },
			onValueChange = { megaGlassTint = it }
		)

	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_glass_group_glass)) {
		SliderPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_opacity)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_opacity_desc)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_opacity),
			valueRange = 0f..100f,
			steps = 19,
			showSeekBarValue = true,
			settingsDataSource = data,
			value = { it.megaGlassOpacity.toFloat() },
			onValueChange = { megaGlassOpacity = it.roundToInt() }
		)

		// Stärke der Unschärfe nur, wenn die Unschärfe an ist
		if (settings?.megaGlassBlur != false) {
			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_glass_blur_radius)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_glass_blur_radius_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_blur_radius),
				valueRange = 0f..40f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaGlassBlurRadius.toFloat() },
				onValueChange = { megaGlassBlurRadius = it.roundToInt() }
			)

		}

		SliderPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_rim)) },
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_rim_desc)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_rim),
			valueRange = 0f..100f,
			steps = 19,
			showSeekBarValue = true,
			settingsDataSource = data,
			value = { it.megaGlassRim.toFloat() },
			onValueChange = { megaGlassRim = it.roundToInt() }
		)

		Preference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_reset)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_reset),
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_reset_desc)) },
			onClick = {
				scope.launch {
					data.updateSettings {
						clearMegaGlassColorMode()
						clearMegaGlassColor1()
						clearMegaGlassColor2()
						clearMegaGlassColor3()
						clearMegaGlassOpacity()
						clearMegaGlassBlurRadius()
						clearMegaGlassRim()
						clearMegaGlassColorStrength()
						clearMegaGlassTint()
					}
					Toast.makeText(context, R.string.feature_settings_mega_glass_reset_done, Toast.LENGTH_SHORT).show()
				}
			}
		)
	}
}

/**
 * Vorschau oben auf der Glas-Seite – bleibt beim Scrollen stehen, damit man beim Verschieben der
 * Regler sofort sieht, wie es aussieht.
 */
@Composable
fun SettingsGlassPreview(viewModel: SettingsViewModel) {
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	GlassPreview(settings)
}

private fun Int.withDefault(has: Boolean, default: Int) = if (has) this else default

/**
 * Live-Vorschau: Stunden hinter einer Glas-Karte und einer schwebenden Glas-Leiste – mit genau
 * den eingestellten Farben, der Deckkraft, Unschärfe und Lichtkante.
 */
@Composable
private fun GlassPreview(settings: UserSettings?) {
	val design = remember(settings) { megaDesignOf(settings).copy(glassEverywhere = true) }
	val haze = rememberHazeState()
	CompositionLocalProvider(LocalMegaDesign provides design) {
		Box(
			modifier = Modifier
				.padding(horizontal = 16.dp, vertical = 8.dp)
				.fillMaxWidth()
				.height(170.dp)
				.clip(RoundedCornerShape(24.dp))
		) {
			// Inhalt, der hinter dem Glas liegt (verschwimmt unter der Leiste)
			Box(
				Modifier
					.matchParentSize()
					.hazeSource(haze)
					.megaBackdrop()
			) {
				val palette = SubjectPalettes.byId(settings?.subjectPalette ?: 0).colors
				Row(
					horizontalArrangement = Arrangement.spacedBy(6.dp),
					modifier = Modifier
						.fillMaxWidth()
						.align(Alignment.BottomCenter)
						.padding(horizontal = 12.dp)
						.height(96.dp)
				) {
					repeat(5) { i ->
						Box(
							Modifier
								.weight(1f)
								.fillMaxHeight()
								.background(Color(palette[(i * 3) % palette.size]), RoundedCornerShape(10.dp))
						)
					}
				}
				Column(
					Modifier
						.padding(14.dp)
						.glassCard(RoundedCornerShape(18.dp), panel = true)
						.padding(horizontal = 14.dp, vertical = 10.dp)
				) {
					Text(
						stringResource(R.string.feature_settings_mega_glass_preview_title),
						style = MaterialTheme.typography.titleSmall,
						fontWeight = FontWeight.SemiBold,
						color = MaterialTheme.colorScheme.onSurface
					)
					Text(
						stringResource(R.string.feature_settings_mega_glass_preview_text),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
				}
			}
			// Schwebende Leiste wie unten in der App
			Row(
				horizontalArrangement = Arrangement.SpaceEvenly,
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.align(Alignment.BottomCenter)
					.padding(horizontal = 28.dp, vertical = 14.dp)
					.fillMaxWidth()
					.height(48.dp)
					.glassFill(MegaGlassDefaults.containerColor(), CircleShape, haze = if (design.glassBlur) haze else null)
					.border(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderBrush(), CircleShape)
			) {
				listOf(R.drawable.settings_timetable, R.drawable.settings_teacher_lateness, R.drawable.settings_timetable_format_paint).forEachIndexed { i, icon ->
					Box(
						contentAlignment = Alignment.Center,
						modifier = Modifier
							.height(36.dp)
							.then(
								if (i == 0) Modifier
									.background(MegaGlassDefaults.containerColor(selected = true), CircleShape)
									.border(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderBrush(selected = true), CircleShape)
								else Modifier
							)
							.padding(horizontal = 18.dp)
					) {
						Icon(
							painterResource(icon),
							contentDescription = null,
							tint = MegaGlassDefaults.contentColor(i == 0)
						)
					}
				}
			}
		}
	}
}
