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
import androidx.compose.ui.graphics.Brush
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
import com.sapuseven.untis.feature.settings.R

/**
 * Fertiges Farb-Paket für den Stundenplan (MEGA Untis): setzt mit einem Tipp die Farben
 * für normale Stunden, Vertretung, Lehrkraft fehlt, Prüfung, Ausfall und Vorschau.
 *
 * @property regular `null` = jedes Fach in seiner eigenen Farbe, sonst eine Farbe für alle Stunden
 * @property projected `null` = aufgehellte Farbe der normalen Stunde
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
) {
	/** Passt das Paket zu den aktuellen Einstellungen? */
	fun matches(s: UserSettings): Boolean {
		val regularMatches = if (regular == null) s.timetableRegularColorMode == RegularColorMode.COLOR_MODE_SUBJECT
		else s.timetableRegularColorMode == RegularColorMode.COLOR_MODE_CUSTOM &&
				(if (s.hasBackgroundRegular()) s.backgroundRegular else TimetableColorDefaults.REGULAR) == regular
		return regularMatches &&
				(if (s.hasBackgroundIrregular()) s.backgroundIrregular else TimetableColorDefaults.IRREGULAR) == irregular &&
				(if (s.hasBackgroundTeacherAbsent()) s.backgroundTeacherAbsent else TimetableColorDefaults.TEACHER_ABSENT) == teacherAbsent &&
				(if (s.hasBackgroundExam()) s.backgroundExam else TimetableColorDefaults.EXAM) == exam &&
				(if (s.hasBackgroundCancelled()) s.backgroundCancelled else TimetableColorDefaults.CANCELLED) == cancelled &&
				(if (s.hasBackgroundProjected()) s.backgroundProjected else null) == projected
	}

	/** Schreibt das Paket in die Einstellungen. Eigene Fächerfarben bleiben erhalten. */
	fun applyTo(b: UserSettings.Builder) {
		if (regular == null) {
			b.timetableRegularColorMode = RegularColorMode.COLOR_MODE_SUBJECT
			b.clearBackgroundRegular()
		} else {
			b.timetableRegularColorMode = RegularColorMode.COLOR_MODE_CUSTOM
			b.backgroundRegular = regular
		}
		b.backgroundIrregular = irregular
		b.backgroundTeacherAbsent = teacherAbsent
		b.backgroundExam = exam
		b.backgroundCancelled = cancelled
		if (projected == null) b.clearBackgroundProjected() else b.backgroundProjected = projected
		// alte "vergangen"-Farben zurücksetzen, damit das Paket überall greift
		b.clearBackgroundRegularPast()
		b.clearBackgroundIrregularPast()
		b.clearBackgroundExamPast()
		b.clearBackgroundCancelledPast()
	}

	companion object {
		val ALL = listOf(
			ColorPreset(
				"mega", R.string.feature_settings_mega_preset_mega, null,
				TimetableColorDefaults.IRREGULAR.toInt(), TimetableColorDefaults.TEACHER_ABSENT.toInt(),
				TimetableColorDefaults.EXAM.toInt(), TimetableColorDefaults.CANCELLED.toInt(), null
			),
			ColorPreset(
				"pastel", R.string.feature_settings_mega_preset_pastel, null,
				0xFFCE93D8.toInt(), 0xFFA5D6A7.toInt(), 0xFFFFE082.toInt(), 0xFFEF9A9A.toInt(), 0xFFE0E0E0.toInt()
			),
			ColorPreset(
				"ocean", R.string.feature_settings_mega_preset_ocean, 0xFF1E88E5.toInt(),
				0xFF00ACC1.toInt(), 0xFF26A69A.toInt(), 0xFFFFB300.toInt(), 0xFFEF5350.toInt(), 0xFF90CAF9.toInt()
			),
			ColorPreset(
				"forest", R.string.feature_settings_mega_preset_forest, 0xFF558B2F.toInt(),
				0xFF8D6E63.toInt(), 0xFF00897B.toInt(), 0xFFF9A825.toInt(), 0xFFC62828.toInt(), 0xFFA5D6A7.toInt()
			),
			ColorPreset(
				"sunset", R.string.feature_settings_mega_preset_sunset, 0xFFFF7043.toInt(),
				0xFFAB47BC.toInt(), 0xFF66BB6A.toInt(), 0xFFFFCA28.toInt(), 0xFFD32F2F.toInt(), 0xFFFFCCBC.toInt()
			),
			ColorPreset(
				"berry", R.string.feature_settings_mega_preset_berry, 0xFFAD1457.toInt(),
				0xFF5E35B1.toInt(), 0xFF00897B.toInt(), 0xFFFFA000.toInt(), 0xFF424242.toInt(), 0xFFF8BBD0.toInt()
			),
			ColorPreset(
				"night", R.string.feature_settings_mega_preset_night, 0xFF37474F.toInt(),
				0xFF7E57C2.toInt(), 0xFF2E7D32.toInt(), 0xFFF57F17.toInt(), 0xFFB71C1C.toInt(), 0xFF263238.toInt()
			),
			ColorPreset(
				"neon", R.string.feature_settings_mega_preset_neon, 0xFF2979FF.toInt(),
				0xFFD500F9.toInt(), 0xFF00E676.toInt(), 0xFFFFEA00.toInt(), 0xFFFF1744.toInt(), 0xFF546E7A.toInt()
			),
			ColorPreset(
				"mono", R.string.feature_settings_mega_preset_mono, 0xFF616161.toInt(),
				0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFFEF6C00.toInt(), 0xFFC62828.toInt(), 0xFFBDBDBD.toInt()
			),
		)
	}
}

/** Waagrechte Liste der Farb-Pakete mit kleiner Farbvorschau; das aktive Paket hat einen Haken. */
@Composable
internal fun ColorPresetRow(settings: UserSettings?, onApply: (ColorPreset) -> Unit) {
	val haptics = LocalHapticFeedback.current
	Column(Modifier.padding(vertical = 8.dp)) {
		Text(
			stringResource(R.string.feature_settings_mega_presets),
			style = MaterialTheme.typography.titleSmall,
			color = MaterialTheme.colorScheme.primary,
			modifier = Modifier.padding(horizontal = 16.dp)
		)
		Text(
			stringResource(R.string.feature_settings_mega_presets_desc),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
		)
		LazyRow(
			contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
			horizontalArrangement = Arrangement.spacedBy(10.dp)
		) {
			items(ColorPreset.ALL, key = { it.id }) { preset ->
				val selected = settings?.let { preset.matches(it) } == true
				PresetCard(preset, selected) {
					haptics.performHapticFeedback(HapticFeedbackType.LongPress)
					onApply(preset)
				}
			}
		}
	}
}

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
			Column(Modifier.width(92.dp)) {
				val regularBrush = preset.regular?.let { Brush.linearGradient(listOf(Color(it), Color(it))) }
					?: Brush.linearGradient(TimetableColorDefaults.SUBJECT_PALETTE.take(4).map { Color(it) })
				Box(
					Modifier
						.fillMaxWidth()
						.height(30.dp)
						.clip(RoundedCornerShape(8.dp))
						.background(regularBrush)
				)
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
