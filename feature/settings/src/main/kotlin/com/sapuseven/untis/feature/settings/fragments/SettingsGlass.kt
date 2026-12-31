package com.sapuseven.untis.feature.settings.fragments

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.sapuseven.untis.core.ui.mega.MegaFilterChip
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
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
import com.sapuseven.untis.core.ui.mega.SliderPreference
import com.sapuseven.untis.core.ui.mega.SwitchPreference
import com.sapuseven.untis.core.datastore.model.GlassColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.mega.LocalGlassHaze
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaPill
import com.sapuseven.untis.core.ui.mega.MegaPillItem
import com.sapuseven.untis.core.ui.mega.liquidActive
import com.sapuseven.untis.core.ui.mega.liquidEverywhereOn
import com.sapuseven.untis.core.ui.mega.megaLiquidSupported
import com.sapuseven.untis.core.ui.mega.MegaGlassColorDefaults
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import com.sapuseven.untis.core.ui.mega.megaDesignOf
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel
import com.sapuseven.untis.core.ui.design.DesignChoiceDialog
import androidx.compose.runtime.mutableStateOf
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
	// Liquid Glass in der ganzen App: weißes/schwarzes Glas statt des farbigen
	val neutral = liquidEverywhereOn(settings)
	val colorMode = settings?.megaGlassColorMode ?: GlassColorMode.GLASS_COLOR_THEME

	PreferenceGroup(stringResource(R.string.feature_settings_mega_glass_group_general)) {
		// Die Auswahl, die nach dem Update einmal erscheint, noch einmal öffnen
		if (megaLiquidSupported) {
			var choosing by remember { mutableStateOf(false) }
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_design_choice)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_design_choice),
				summary = { Text(stringResource(R.string.feature_settings_mega_design_choice_desc)) },
				onClick = { choosing = true }
			)
			val current = settings
			if (choosing && current != null) DesignChoiceDialog(
				settings = current,
				beforeLiquid = false,
				settingsPath = glassSettingsPath(),
				onChoose = { transform ->
					choosing = false
					scope.launch {
						data.updateSettings {
							val chosen = transform(build())
							clear()
							mergeFrom(chosen)
						}
					}
				},
				onDismiss = { choosing = false }
			)
		}

		// Experimentell: Glas-Optik der Leiste in der ganzen App
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_glass_everywhere)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_everywhere),
			summary = { Text(stringResource(R.string.feature_settings_mega_glass_everywhere_desc)) },
			settingsDataSource = data,
			// Farbiges Glas oder Liquid Glass: es gilt immer nur eines von beiden
			value = { it.megaGlassEverywhere && !liquidEverywhereOn(it) },
			onValueChange = {
				megaGlassEverywhere = it
				if (it) megaLiquidEverywhere = false
			}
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

	// Liquid Glass der schwebenden Leiste: braucht Android 13 und die Glas-Unschärfe
	PreferenceGroup(stringResource(R.string.feature_settings_mega_liquid_group)) {
		val available = megaLiquidSupported && settings?.megaGlassBlur != false
		SwitchPreference(
			title = { Text(stringResource(R.string.feature_settings_mega_liquid_glass)) },
			modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_glass),
			summary = {
				Text(
					stringResource(
						when {
							!megaLiquidSupported -> R.string.feature_settings_mega_liquid_unsupported
							settings?.megaGlassBlur == false -> R.string.feature_settings_mega_liquid_needs_blur
							settings?.megaLiquidGlass != false && settings?.megaLiquidPowerSave == false &&
								LocalMegaDesign.current.reducedEffects -> R.string.feature_settings_mega_liquid_paused
							else -> R.string.feature_settings_mega_liquid_glass_desc
						}
					)
				)
			},
			settingsDataSource = data,
			value = { it.megaLiquidGlass },
			onValueChange = { megaLiquidGlass = it }
		)
		if (available && settings?.megaLiquidGlass != false) {
			SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_everywhere)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_everywhere),
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_everywhere_desc)) },
				settingsDataSource = data,
				value = { it.megaLiquidEverywhere },
				onValueChange = {
					megaLiquidEverywhere = it
					if (it) megaGlassEverywhere = false
				}
			)
			Row(
				horizontalArrangement = Arrangement.spacedBy(8.dp),
				modifier = Modifier
					.fillMaxWidth()
					.horizontalScroll(rememberScrollState())
					.padding(horizontal = 16.dp, vertical = 4.dp)
			) {
				LiquidPreset.entries.forEach { preset ->
					MegaFilterChip(
						selected = settings?.let(preset::matches) == true,
						onClick = { scope.launch { data.updateSettings { preset.applyTo(this) } } },
						label = { Text(stringResource(preset.label), maxLines = 1) }
					)
				}
			}
			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_refraction)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_refraction_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_refraction),
				valueRange = 0f..100f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaLiquidRefraction.toFloat() },
				onValueChange = { megaLiquidRefraction = it.roundToInt() }
			)

			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_dispersion)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_dispersion_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_dispersion),
				valueRange = 0f..100f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaLiquidDispersion.toFloat() },
				onValueChange = { megaLiquidDispersion = it.roundToInt() }
			)

			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_blur)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_blur_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_blur),
				valueRange = 0f..20f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaLiquidFrost.toFloat() },
				onValueChange = { megaLiquidFrost = it.roundToInt() }
			)

			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_tint)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_tint_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_tint),
				valueRange = 0f..80f,
				steps = 15,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaLiquidTint.toFloat() },
				onValueChange = { megaLiquidTint = it.roundToInt() }
			)

			if (!neutral) {
				SliderPreference(
					title = { Text(stringResource(R.string.feature_settings_mega_liquid_lens)) },
					summary = { Text(stringResource(R.string.feature_settings_mega_liquid_lens_desc)) },
					modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_lens),
					valueRange = 0f..100f,
					steps = 19,
					showSeekBarValue = true,
					settingsDataSource = data,
					value = { it.megaLiquidLens.toFloat() },
					onValueChange = { megaLiquidLens = it.roundToInt() }
				)
			}

			SliderPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_gloss)) },
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_gloss_desc)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_gloss),
				valueRange = 0f..100f,
				steps = 19,
				showSeekBarValue = true,
				settingsDataSource = data,
				value = { it.megaLiquidGloss.toFloat() },
				onValueChange = { megaLiquidGloss = it.roundToInt() }
			)

			// Nur sinnvoll, wenn die ganze App aus Liquid Glass ist
			if (neutral) SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_shrink)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_shrink),
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_shrink_desc)) },
				settingsDataSource = data,
				value = { it.megaLiquidShrink },
				onValueChange = { megaLiquidShrink = it }
			)

			SwitchPreference(
				title = { Text(stringResource(R.string.feature_settings_mega_liquid_drag)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_drag),
				summary = { Text(stringResource(R.string.feature_settings_mega_liquid_drag_desc)) },
				settingsDataSource = data,
				value = { it.megaLiquidDrag },
				onValueChange = { megaLiquidDrag = it }
			)
		}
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

			if (megaLiquidSupported && settings?.megaGlassBlur != false && settings?.megaLiquidGlass != false) {
				SwitchPreference(
					title = { Text(stringResource(R.string.feature_settings_mega_liquid_power_save)) },
					modifier = Modifier.searchTarget(R.string.feature_settings_mega_liquid_power_save),
					summary = { Text(stringResource(R.string.feature_settings_mega_liquid_power_save_desc)) },
					settingsDataSource = data,
					value = { it.megaLiquidPowerSave },
					onValueChange = { megaLiquidPowerSave = it }
				)
			}
		}
	}

	PreferenceGroup(stringResource(R.string.feature_settings_mega_glass_group_colors)) {
		// Liquid Glass in der ganzen App ist neutral – die Farben hätten keine Wirkung
		if (neutral) {
			Preference(
				title = { Text(stringResource(R.string.feature_settings_mega_glass_colors)) },
				modifier = Modifier.searchTarget(R.string.feature_settings_mega_glass_colors),
				summary = {
					Text(
						stringResource(
							R.string.feature_settings_mega_glass_colors_neutral,
							stringResource(R.string.feature_settings_mega_glass_everywhere)
						)
					)
				},
			)
			return@PreferenceGroup
		}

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
						clearMegaLiquidGlass()
						clearMegaLiquidRefraction()
						clearMegaLiquidDispersion()
						clearMegaLiquidEverywhere()
						clearMegaLiquidPowerSave()
						clearMegaLiquidFrost()
						clearMegaLiquidLens()
						clearMegaLiquidTint()
						clearMegaLiquidGloss()
						clearMegaLiquidDrag()
						clearMegaLiquidShrink()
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

/** Fertige Mischungen für das Liquid Glass */
private enum class LiquidPreset(
	val label: Int, val refraction: Int, val dispersion: Int, val blur: Int, val tint: Int, val gloss: Int,
) {
	BALANCED(R.string.feature_settings_mega_liquid_preset_balanced, 60, 25, 0, 40, 60),
	EXTREME(R.string.feature_settings_mega_liquid_preset_extreme, 100, 60, 0, 12, 100),
	CLEAR(R.string.feature_settings_mega_liquid_preset_clear, 80, 40, 0, 15, 80),
	TINTED(R.string.feature_settings_mega_liquid_preset_tinted, 45, 10, 4, 65, 45);

	fun matches(s: UserSettings) = s.megaLiquidRefraction == refraction && s.megaLiquidDispersion == dispersion &&
		s.megaLiquidFrost == blur && s.megaLiquidTint == tint && s.megaLiquidGloss == gloss

	fun applyTo(s: UserSettings.Builder) {
		s.megaLiquidRefraction = refraction
		s.megaLiquidDispersion = dispersion
		s.megaLiquidFrost = blur
		s.megaLiquidTint = tint
		s.megaLiquidGloss = gloss
	}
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
			// Dieselbe Leiste wie unten in der App – zum Antippen und Ziehen
			var selected by remember { mutableIntStateOf(0) }
			CompositionLocalProvider(LocalGlassHaze provides if (design.glassBlur && (design.liquidActive || design.glassBlurRadius > 0.dp)) haze else null) {
				MegaPill(
					items = listOf(R.drawable.settings_timetable, R.drawable.settings_teacher_lateness, R.drawable.settings_timetable_format_paint).mapIndexed { i, icon ->
						MegaPillItem(painterResource(icon), "", selected == i) { selected = i }
					},
					showLabels = false,
					modifier = Modifier
						.align(Alignment.BottomCenter)
						.padding(horizontal = 28.dp, vertical = 10.dp)
						.fillMaxWidth()
				)
			}
		}
	}
}

/** „Einstellungen → Design → Glas-Optik“ in der Sprache der App */
@Composable
fun glassSettingsPath(): String = listOf(
	R.string.feature_settings_activity_title_settings,
	R.string.feature_settings_preferences_styling,
	R.string.feature_settings_mega_category_glass,
).map { stringResource(it) }.joinToString(" → ")
