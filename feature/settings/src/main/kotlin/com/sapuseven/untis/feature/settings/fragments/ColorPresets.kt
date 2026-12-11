package com.sapuseven.untis.feature.settings.fragments

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.datastore.model.RegularColorMode
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults
import com.sapuseven.untis.core.ui.timetable.SubjectPalette
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.sapuseven.untis.feature.settings.R

/**
 * Fertiges Farb-Paket für den Stundenplan (MEGA Untis): setzt mit einem Tipp die Farben
 * für normale Stunden, Vertretung, Lehrkraft fehlt, Prüfung, Ausfall, Vorschau und das
 * Hausaufgaben-Haus.
 *
 * @property regular `null` = jedes Fach in seiner eigenen Farbe (aus [palette]), sonst eine Farbe für alle Stunden
 * @property palette Palette der Fächerfarben (nur bei `regular == null`)
 * @property projected `null` = aufgehellte Farbe der normalen Stunde
 * @property homework Farbe des Hausaufgaben-Hauses
 */
data class ColorPreset(
	val id: String,
	@StringRes val name: Int,
	val regular: Int?,
	val irregular: Int,
	val teacherAbsent: Int,
	val exam: Int,
	val cancelled: Int,
	val projected: Int?,
	val homework: Int = TimetableColorDefaults.HOMEWORK,
	val palette: SubjectPalette = SubjectPalettes.STANDARD,
) {
	val perSubject get() = regular == null

	/** Passt das Paket zu den aktuellen Einstellungen? */
	fun matches(s: UserSettings): Boolean {
		val regularMatches = if (regular == null) s.timetableRegularColorMode == RegularColorMode.COLOR_MODE_SUBJECT &&
				SubjectPalettes.byId(s.subjectPalette).id == palette.id
		else s.timetableRegularColorMode == RegularColorMode.COLOR_MODE_CUSTOM &&
				(if (s.hasBackgroundRegular()) s.backgroundRegular else TimetableColorDefaults.REGULAR) == regular
		return regularMatches &&
				(if (s.hasBackgroundIrregular()) s.backgroundIrregular else TimetableColorDefaults.IRREGULAR) == irregular &&
				(if (s.hasBackgroundTeacherAbsent()) s.backgroundTeacherAbsent else TimetableColorDefaults.TEACHER_ABSENT) == teacherAbsent &&
				(if (s.hasBackgroundExam()) s.backgroundExam else TimetableColorDefaults.EXAM) == exam &&
				(if (s.hasBackgroundCancelled()) s.backgroundCancelled else TimetableColorDefaults.CANCELLED) == cancelled &&
				(if (s.hasBackgroundProjected()) s.backgroundProjected else null) == projected &&
				(if (s.hasHomeworkIconColor()) s.homeworkIconColor else TimetableColorDefaults.HOMEWORK) == homework
	}

	/** Schreibt das Paket in die Einstellungen. Eigene Fächerfarben bleiben erhalten. */
	fun applyTo(b: UserSettings.Builder) {
		if (regular == null) {
			b.timetableRegularColorMode = RegularColorMode.COLOR_MODE_SUBJECT
			b.clearBackgroundRegular()
			b.subjectPalette = palette.id
		} else {
			b.timetableRegularColorMode = RegularColorMode.COLOR_MODE_CUSTOM
			b.backgroundRegular = regular
		}
		b.backgroundIrregular = irregular
		b.backgroundTeacherAbsent = teacherAbsent
		b.backgroundExam = exam
		b.backgroundCancelled = cancelled
		if (projected == null) b.clearBackgroundProjected() else b.backgroundProjected = projected
		if (homework == TimetableColorDefaults.HOMEWORK) b.clearHomeworkIconColor() else b.homeworkIconColor = homework
		// alte "vergangen"-Farben zurücksetzen, damit das Paket überall greift
		b.clearBackgroundRegularPast()
		b.clearBackgroundIrregularPast()
		b.clearBackgroundExamPast()
		b.clearBackgroundCancelledPast()
	}

	companion object {
		private fun c(v: Long) = v.toInt()

		/** Jedes Fach in seiner eigenen Farbe */
		val PER_SUBJECT = listOf(
			ColorPreset(
				"mega", R.string.feature_settings_mega_preset_mega, null,
				TimetableColorDefaults.IRREGULAR, TimetableColorDefaults.TEACHER_ABSENT,
				TimetableColorDefaults.EXAM, TimetableColorDefaults.CANCELLED, null,
				palette = SubjectPalettes.STANDARD
			),
			ColorPreset(
				"vibrant", R.string.feature_settings_mega_preset_vibrant, null,
				c(0xFFAA00FF), c(0xFF00C853), c(0xFFFFAB00), c(0xFFD50000), null,
				homework = c(0xFFFFEA00), palette = SubjectPalettes.VIBRANT
			),
			ColorPreset(
				"pastel", R.string.feature_settings_mega_preset_pastel, null,
				c(0xFFAB47BC), c(0xFF66BB6A), c(0xFFFFA726), c(0xFFEF5350), c(0xFFE0E0E0),
				homework = c(0xFFFF7043), palette = SubjectPalettes.PASTEL
			),
			ColorPreset(
				"candy", R.string.feature_settings_mega_preset_candy, null,
				c(0xFF7C4DFF), c(0xFF00C853), c(0xFFFF9100), c(0xFFFF1744), null,
				homework = c(0xFFFF4081), palette = SubjectPalettes.CANDY
			),
			ColorPreset(
				"sea", R.string.feature_settings_mega_preset_sea, null,
				c(0xFF7209B7), c(0xFF2B9348), c(0xFFFF9F1C), c(0xFFE63946), null,
				homework = c(0xFFFFD60A), palette = SubjectPalettes.SEA
			),
			ColorPreset(
				"autumn", R.string.feature_settings_mega_preset_autumn, null,
				c(0xFF6A4C93), c(0xFF2D6A4F), c(0xFFF77F00), c(0xFFC1121F), null,
				homework = c(0xFFFFD166), palette = SubjectPalettes.AUTUMN
			),
			ColorPreset(
				"forest_subjects", R.string.feature_settings_mega_preset_forest_subjects, null,
				c(0xFF7B2CBF), c(0xFF00B4D8), c(0xFFFF9F1C), c(0xFFD62828), null,
				homework = c(0xFFFFD60A), palette = SubjectPalettes.FOREST
			),
			ColorPreset(
				"sunset_subjects", R.string.feature_settings_mega_preset_sunset_subjects, null,
				c(0xFF7209B7), c(0xFF2A9D8F), c(0xFFFFB703), c(0xFFC1121F), null,
				homework = c(0xFF00B4D8), palette = SubjectPalettes.SUNSET
			),
			ColorPreset(
				"berry_subjects", R.string.feature_settings_mega_preset_berry_subjects, null,
				c(0xFF0077B6), c(0xFF2B9348), c(0xFFFF9F1C), c(0xFFE63946), null,
				homework = c(0xFFFFD60A), palette = SubjectPalettes.BERRY
			),
			ColorPreset(
				"ice", R.string.feature_settings_mega_preset_ice, null,
				c(0xFF7E57C2), c(0xFF43A047), c(0xFFFFA000), c(0xFFE53935), c(0xFFECEFF1),
				homework = c(0xFFFF7043), palette = SubjectPalettes.ICE
			),
			ColorPreset(
				"rainbow", R.string.feature_settings_mega_preset_rainbow, null,
				c(0xFF6A1B9A), c(0xFF1B5E20), c(0xFFE65100), c(0xFFB71C1C), null,
				homework = c(0xFFFFFFFF), palette = SubjectPalettes.RAINBOW
			),
			ColorPreset(
				"night_subjects", R.string.feature_settings_mega_preset_night_subjects, null,
				c(0xFF9C27B0), c(0xFF2E7D32), c(0xFFFF8F00), c(0xFFD32F2F), null,
				homework = c(0xFFFFD740), palette = SubjectPalettes.NIGHT
			),
			ColorPreset(
				"retro", R.string.feature_settings_mega_preset_retro, null,
				c(0xFF6D597A), c(0xFF2A9D8F), c(0xFFF4A261), c(0xFFE63946), null,
				homework = c(0xFFFFD166), palette = SubjectPalettes.RETRO
			),
		)

		/** Eine Farbe für alle normalen Stunden */
		val UNIFORM = listOf(
			ColorPreset(
				"ocean", R.string.feature_settings_mega_preset_ocean, c(0xFF1E88E5),
				c(0xFF00ACC1), c(0xFF26A69A), c(0xFFFFB300), c(0xFFEF5350), c(0xFF90CAF9)
			),
			ColorPreset(
				"midnight", R.string.feature_settings_mega_preset_midnight, c(0xFF283593),
				c(0xFF7C4DFF), c(0xFF00BFA5), c(0xFFFFC400), c(0xFFFF5252), c(0xFF7986CB),
				homework = c(0xFFFFD740)
			),
			ColorPreset(
				"lagoon", R.string.feature_settings_mega_preset_lagoon, c(0xFF00897B),
				c(0xFF5E35B1), c(0xFF7CB342), c(0xFFFFB300), c(0xFFE53935), c(0xFF80CBC4)
			),
			ColorPreset(
				"forest", R.string.feature_settings_mega_preset_forest, c(0xFF558B2F),
				c(0xFF8D6E63), c(0xFF00897B), c(0xFFF9A825), c(0xFFC62828), c(0xFFA5D6A7),
				homework = c(0xFFFFD54F)
			),
			ColorPreset(
				"sunset", R.string.feature_settings_mega_preset_sunset, c(0xFFFF7043),
				c(0xFFAB47BC), c(0xFF66BB6A), c(0xFFFFCA28), c(0xFFD32F2F), c(0xFFFFCCBC),
				homework = c(0xFF00E5FF)
			),
			ColorPreset(
				"cherry", R.string.feature_settings_mega_preset_cherry, c(0xFFC62828),
				c(0xFF6A1B9A), c(0xFF2E7D32), c(0xFFFF8F00), c(0xFF212121), c(0xFFEF9A9A),
				homework = c(0xFFFFEB3B)
			),
			ColorPreset(
				"berry", R.string.feature_settings_mega_preset_berry, c(0xFFAD1457),
				c(0xFF5E35B1), c(0xFF00897B), c(0xFFFFA000), c(0xFF424242), c(0xFFF8BBD0),
				homework = c(0xFF64FFDA)
			),
			ColorPreset(
				"night", R.string.feature_settings_mega_preset_night, c(0xFF37474F),
				c(0xFF7E57C2), c(0xFF2E7D32), c(0xFFF57F17), c(0xFFB71C1C), c(0xFF263238),
				homework = c(0xFFFFD740)
			),
			ColorPreset(
				"neon", R.string.feature_settings_mega_preset_neon, c(0xFF2979FF),
				c(0xFFD500F9), c(0xFF00E676), c(0xFFFFEA00), c(0xFFFF1744), c(0xFF546E7A),
				homework = c(0xFFFFEA00)
			),
			ColorPreset(
				"mono", R.string.feature_settings_mega_preset_mono, c(0xFF616161),
				c(0xFF1565C0), c(0xFF2E7D32), c(0xFFEF6C00), c(0xFFC62828), c(0xFFBDBDBD)
			),
			ColorPreset(
				"lavender", R.string.feature_settings_mega_preset_lavender, c(0xFF7E57C2),
				c(0xFF00897B), c(0xFF7CB342), c(0xFFFFA000), c(0xFFE53935), c(0xFFD1C4E9),
				homework = c(0xFFFFD740)
			),
			ColorPreset(
				"mint", R.string.feature_settings_mega_preset_mint, c(0xFF26A69A),
				c(0xFF5C6BC0), c(0xFF9CCC65), c(0xFFFFA726), c(0xFFEF5350), c(0xFFB2DFDB)
			),
			ColorPreset(
				"coffee", R.string.feature_settings_mega_preset_coffee, c(0xFF6D4C41),
				c(0xFF5E35B1), c(0xFF558B2F), c(0xFFFFA000), c(0xFFC62828), c(0xFFD7CCC8),
				homework = c(0xFFFFD54F)
			),
			ColorPreset(
				"sky", R.string.feature_settings_mega_preset_sky, c(0xFF039BE5),
				c(0xFF8E24AA), c(0xFF43A047), c(0xFFFFB300), c(0xFFE53935), c(0xFFB3E5FC)
			),
			ColorPreset(
				"rose", R.string.feature_settings_mega_preset_rose, c(0xFFEC407A),
				c(0xFF7E57C2), c(0xFF26A69A), c(0xFFFFA726), c(0xFF424242), c(0xFFF8BBD0),
				homework = c(0xFF64FFDA)
			),
		)

		/** Durchsichtige Pakete: der Hintergrund (auch Fächer-Bilder, Dunkel/OLED) scheint durch */
		val TRANSPARENT = listOf(
			ColorPreset(
				"glass_light", R.string.feature_settings_mega_preset_glass_light, c(0x66B0C4DE),
				c(0x998E24AA), c(0x9943A047), c(0xA6F59E0B), c(0x99E53935), c(0x40B0BEC5)
			),
			ColorPreset(
				"glass_dark", R.string.feature_settings_mega_preset_glass_dark, c(0x8C263238),
				c(0xB36A1B9A), c(0xB31B5E20), c(0xB3E65100), c(0xB3B71C1C), c(0x59263238),
				homework = c(0xFFFFD740)
			),
			ColorPreset(
				"pastel_glass", R.string.feature_settings_mega_preset_pastel_glass, null,
				c(0x99CE93D8), c(0x99A5D6A7), c(0x99FFCC80), c(0x99EF9A9A), null,
				homework = c(0xFFFF7043), palette = SubjectPalettes.PASTEL_GLASS
			),
			ColorPreset(
				"neon_glass", R.string.feature_settings_mega_preset_neon_glass, null,
				c(0x99D500F9), c(0x9900E676), c(0x99FFEA00), c(0x99FF1744), null,
				homework = c(0xFFFFEA00), palette = SubjectPalettes.NEON_GLASS
			),
		)

		val ALL = PER_SUBJECT + UNIFORM + TRANSPARENT
	}
}

/**
 * Farb-Pakete in zwei Reitern: „Pro Fach“ (jedes Fach eigene Farbe) und „Eine Farbe“
 * (alle normalen Stunden gleich). Darunter steht, was der gewählte Reiter bedeutet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorPresetRow(settings: UserSettings?, modifier: Modifier = Modifier, onApply: (ColorPreset) -> Unit) {
	val haptics = LocalHapticFeedback.current
	val initialTab = when {
		settings != null && ColorPreset.TRANSPARENT.any { it.matches(settings) } -> TAB_TRANSPARENT
		settings?.timetableRegularColorMode == RegularColorMode.COLOR_MODE_CUSTOM -> TAB_UNIFORM
		else -> TAB_SUBJECT
	}
	var tab by rememberSaveable(settings != null) { mutableStateOf(initialTab) }

	Column(modifier.padding(vertical = 8.dp)) {
		Text(
			stringResource(R.string.feature_settings_mega_presets),
			style = MaterialTheme.typography.titleSmall,
			color = MaterialTheme.colorScheme.primary,
			modifier = Modifier.padding(horizontal = 16.dp)
		)

		SingleChoiceSegmentedButtonRow(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 16.dp, vertical = 8.dp)
		) {
			listOf(
				R.string.feature_settings_mega_presets_tab_subject,
				R.string.feature_settings_mega_presets_tab_uniform,
				R.string.feature_settings_mega_presets_tab_transparent,
			).forEachIndexed { index, label ->
				SegmentedButton(
					selected = tab == index,
					onClick = { tab = index },
					shape = SegmentedButtonDefaults.itemShape(index, 3),
					label = { Text(stringResource(label), maxLines = 1) }
				)
			}
		}

		AnimatedContent(
			targetState = tab,
			transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
			label = "presetTab"
		) { current ->
			Column {
				Text(
					stringResource(
						when (current) {
							TAB_UNIFORM -> R.string.feature_settings_mega_presets_desc_uniform
							TAB_TRANSPARENT -> R.string.feature_settings_mega_presets_desc_transparent
							else -> R.string.feature_settings_mega_presets_desc_subject
						}
					),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
				)
				LazyRow(
					contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
					horizontalArrangement = Arrangement.spacedBy(10.dp)
				) {
					val presets = when (current) {
						TAB_UNIFORM -> ColorPreset.UNIFORM
						TAB_TRANSPARENT -> ColorPreset.TRANSPARENT
						else -> ColorPreset.PER_SUBJECT
					}
					items(presets, key = { it.id }) { preset ->
						val selected = settings?.let { preset.matches(it) } == true
						PresetCard(preset, selected) {
							haptics.performHapticFeedback(HapticFeedbackType.LongPress)
							onApply(preset)
						}
					}
				}
			}
		}
	}
}

private const val TAB_SUBJECT = 0
private const val TAB_UNIFORM = 1
private const val TAB_TRANSPARENT = 2

@Composable
private fun PresetCard(preset: ColorPreset, selected: Boolean, onClick: () -> Unit) {
	val shape = RoundedCornerShape(18.dp)
	val borderColor by animateColorAsState(
		if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
		label = "presetBorder"
	)
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier
			.width(112.dp)
			.clip(shape)
			.background(MaterialTheme.colorScheme.surfaceContainer)
			.border(if (selected) 2.dp else 1.dp, borderColor, shape)
			.clickable(onClick = onClick)
			.padding(10.dp)
	) {
		Box {
			// Mini-Stundenplan: normale Stunde groß, Status-Farben als Streifen darunter
			// Durchsichtige Pakete: bunter Verlauf dahinter, damit man die Durchsicht sieht
			val glass = listOfNotNull(preset.regular, preset.irregular, preset.cancelled).any { TimetableColorDefaults.isTransparent(it) } ||
					(preset.regular == null && preset.palette.colors.any { TimetableColorDefaults.isTransparent(it) })
			Column(
				Modifier
					.width(92.dp)
					.then(
						if (glass) Modifier
							.clip(RoundedCornerShape(8.dp))
							.background(
								androidx.compose.ui.graphics.Brush.linearGradient(
									listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
								)
							)
						else Modifier
					)
			) {
				Box(Modifier.fillMaxWidth().height(30.dp)) {
					if (preset.regular != null) Box(
						Modifier
							.matchParentSize()
							.clip(RoundedCornerShape(8.dp))
							.background(Color(preset.regular))
					) else Row(
						horizontalArrangement = Arrangement.spacedBy(2.dp),
						modifier = Modifier.matchParentSize()
					) {
						// pro Fach: vier Fächer nebeneinander
						preset.palette.colors.take(4).forEach { c ->
							Box(
								Modifier
									.weight(1f)
									.fillMaxHeight()
									.clip(RoundedCornerShape(6.dp))
									.background(Color(c))
							)
						}
					}
					// Hausaufgaben-Haus in der Farbe des Pakets
					Box(
						Modifier
							.align(Alignment.TopEnd)
							.padding(3.dp)
							.size(10.dp)
							.background(Color(preset.homework), CircleShape)
							.border(1.dp, Color.White, CircleShape)
					)
				}
				Row(
					horizontalArrangement = Arrangement.spacedBy(3.dp),
					modifier = Modifier
						.fillMaxWidth()
						.padding(top = 3.dp)
				) {
					listOfNotNull(preset.irregular, preset.teacherAbsent, preset.exam, preset.cancelled, preset.projected)
						.forEach { c ->
							Box(
								Modifier
									.weight(1f)
									.height(16.dp)
									.clip(RoundedCornerShape(5.dp))
									.background(Color(c))
							)
						}
				}
			}
			if (selected) {
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.align(Alignment.TopEnd)
						.padding(3.dp)
						.size(18.dp)
						.background(MaterialTheme.colorScheme.primary, CircleShape)
				) {
					Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onPrimary)
				}
			}
		}
		Text(
			stringResource(preset.name),
			style = MaterialTheme.typography.labelLarge,
			fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
			textAlign = TextAlign.Center,
			maxLines = 1,
			modifier = Modifier.padding(top = 8.dp)
		)
	}
}
