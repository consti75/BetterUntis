package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaTonalButton
import com.sapuseven.untis.core.ui.mega.MegaSlider
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.toArgb
import com.sapuseven.compose.protostore.ui.utils.colorpicker.ColorPicker
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults
import com.sapuseven.untis.core.ui.timetable.TimetableColors
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsViewModel

/**
 * Liste aller Fächer der Schule; jedes Fach kann eine eigene Farbe bekommen.
 */
@Composable
fun SettingsSubjectColors(viewModel: SettingsViewModel) {
	val elements by viewModel.elements.collectAsState()
	val settings by viewModel.userSettingsDataSource.getSettings().collectAsState(initial = null)
	val colors = TimetableColors.from(settings)

	val mySubjects by viewModel.mySubjects.collectAsState()
	LaunchedEffect(Unit) { viewModel.loadMySubjects() }
	var showAll by rememberSaveable { mutableStateOf(false) }

	val schoolSubjects = elements[ElementType.SUBJECT].orEmpty().distinctBy { it.shortName }
	val schoolByShort = schoolSubjects.associateBy { it.shortName }
	// Eigene Fächer mit vollem Namen aus der Schulliste
	val own = mySubjects.orEmpty().map { mine ->
		schoolByShort[mine.shortName]?.takeIf { it.longName.isNotBlank() } ?: mine
	}
	val subjects = (if (showAll || own.isEmpty()) schoolSubjects else own)
		.sortedBy { it.longName.ifBlank { it.shortName }.lowercase() }

	var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
	var customColorFor by remember { mutableStateOf<String?>(null) }
	var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
	val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
		val subject = pickingFor
		if (uri != null && subject != null) viewModel.setSubjectImage(subject, uri)
		pickingFor = null
	}

	Text(
		stringResource(R.string.feature_settings_mega_subject_colors_hint),
		style = MaterialTheme.typography.bodyMedium,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
	)

	if (mySubjects == null) {
		LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
	} else if (own.isNotEmpty()) {
		Text(
			stringResource(if (showAll) R.string.feature_settings_mega_subjects_all else R.string.feature_settings_mega_subjects_mine),
			style = MaterialTheme.typography.titleSmall,
			color = MaterialTheme.colorScheme.primary,
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
		)
	}

	if (subjects.isEmpty()) {
		Text(
			stringResource(R.string.feature_settings_mega_subject_colors_empty),
			modifier = Modifier.padding(16.dp)
		)
	}

	subjects.forEach { subject ->
		val custom = colors.subjectColors[subject.shortName]
		val image = colors.subjectImageFor(subject.shortName)
		val color = Color(colors.subjectColorFor(subject.shortName))
		ListItem(
			headlineContent = { Text(subject.longName.ifBlank { subject.shortName }) },
			supportingContent = {
				Text(
					subject.shortName + " · " + stringResource(
						when {
							image != null -> R.string.feature_settings_mega_subject_image
							custom != null -> R.string.feature_settings_mega_subject_custom
							else -> R.string.feature_settings_mega_subject_auto
						}
					)
				)
			},
			leadingContent = { SubjectBadge(subject.shortName, color, image) },
			modifier = Modifier.clickable {
				editing = subject.shortName to subject.longName.ifBlank { subject.shortName }
			}
		)
	}

	if (own.isNotEmpty()) {
		MegaTextButton(
			onClick = { showAll = !showAll },
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
		) {
			Text(
				if (showAll) stringResource(R.string.feature_settings_mega_subjects_show_mine)
				else stringResource(R.string.feature_settings_mega_subjects_show_all, schoolSubjects.size)
			)
		}
	}

	editing?.let { (shortName, longName) ->
		val current = colors.subjectColors[shortName]
		var chosenHue by remember(shortName) {
			mutableIntStateOf(nearestHue(current ?: colors.subjectColorFor(shortName)))
		}
		var opacity by remember(shortName) {
			mutableFloatStateOf((((current ?: colors.subjectColorFor(shortName)) ushr 24) and 0xFF) / 255f)
		}
		MegaAlertDialog(
			onDismissRequest = { editing = null },
			title = { Text(longName) },
			text = {
				val image = colors.subjectImageFor(shortName)
				Column(Modifier.verticalScroll(rememberScrollState())) {
				// Eigenes Bild
				Text(
					stringResource(R.string.feature_settings_mega_subject_image),
					style = MaterialTheme.typography.titleSmall,
					color = MaterialTheme.colorScheme.primary,
				)
				Text(
					stringResource(R.string.feature_settings_mega_subject_image_desc),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
				)
				if (image != null) {
					Box(
						contentAlignment = Alignment.Center,
						modifier = Modifier
							.fillMaxWidth()
							.height(96.dp)
							.clip(RoundedCornerShape(14.dp))
					) {
						AsyncImage(
							model = File(image),
							contentDescription = null,
							contentScale = ContentScale.Crop,
							modifier = Modifier.matchParentSize()
						)
						Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.25f)))
						Text(
							shortName,
							style = MaterialTheme.typography.titleLarge.copy(
								shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1f), 6f)
							),
							fontWeight = FontWeight.Bold,
							color = Color.White
						)
					}
					Spacer(Modifier.height(8.dp))
				}
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					MegaTonalButton(onClick = {
						pickingFor = shortName
						editing = null
						imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
					}) {
						Text(stringResource(if (image != null) R.string.feature_settings_mega_subject_image_change else R.string.feature_settings_mega_subject_image_pick))
					}
					if (image != null) {
						MegaOutlinedButton(onClick = { viewModel.removeSubjectImage(shortName) }) {
							Text(stringResource(R.string.feature_settings_mega_subject_image_remove))
						}
					}
				}

				// Deckkraft (durchsichtige Fachfarben)
				Text(
					stringResource(R.string.feature_settings_mega_subject_opacity, (opacity * 100).roundToInt()),
					style = MaterialTheme.typography.titleSmall,
					color = MaterialTheme.colorScheme.primary,
					modifier = Modifier.padding(top = 16.dp)
				)
				MegaSlider(
					value = opacity,
					onValueChange = { opacity = it },
					valueRange = 0.2f..1f,
					onValueChangeFinished = {
						viewModel.setSubjectColor(shortName, withAlpha(current ?: colors.subjectColorFor(shortName), opacity))
					}
				)

				Text(
					stringResource(R.string.feature_settings_mega_subject_color),
					style = MaterialTheme.typography.titleSmall,
					color = MaterialTheme.colorScheme.primary,
					modifier = Modifier.padding(top = 16.dp)
				)

				// Vorschläge (ruhige Farben, die sich gut von den Statusfarben abheben)
				Text(
					stringResource(R.string.feature_settings_mega_subject_suggestions),
					style = MaterialTheme.typography.labelMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
				)
				FlowRow(
					horizontalArrangement = Arrangement.spacedBy(6.dp),
					verticalArrangement = Arrangement.spacedBy(6.dp),
				) {
					TimetableColorDefaults.PICKER_COLORS.forEach { argb ->
						ColorDot(argb, selected = current.sameColor(argb), size = 36.dp) {
							viewModel.setSubjectColor(shortName, withAlpha(argb, opacity))
							editing = null
						}
					}
				}

				// Mehr Farben: erst den Farbton wählen, dann hell bis dunkel
				Text(
					stringResource(R.string.feature_settings_mega_subject_more_colors),
					style = MaterialTheme.typography.labelMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
				)
				LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
					items(TimetableColorDefaults.HUES.toList()) { hue ->
						ColorDot(hue, selected = hue == chosenHue, size = 32.dp) { chosenHue = hue }
					}
				}
				Row(
					horizontalArrangement = Arrangement.spacedBy(4.dp),
					modifier = Modifier
						.fillMaxWidth()
						.padding(top = 8.dp)
				) {
					TimetableColorDefaults.shadesOf(chosenHue).forEach { argb ->
						Box(Modifier.weight(1f)) {
							ColorDot(argb, selected = current.sameColor(argb), size = null) {
								viewModel.setSubjectColor(shortName, withAlpha(argb, opacity))
								editing = null
							}
						}
					}
				}

				// Freie Wahl aus dem ganzen Farbspektrum (mit Farbcode)
				MegaOutlinedButton(
					onClick = { customColorFor = shortName },
					modifier = Modifier.padding(top = 12.dp)
				) {
					Text(stringResource(R.string.feature_settings_mega_subject_custom_color))
				}
				}
			},
			confirmButton = {
				MegaTextButton(onClick = {
					viewModel.setSubjectColor(shortName, null)
					editing = null
				}) { Text(stringResource(R.string.feature_settings_mega_subject_auto)) }
			},
			dismissButton = {
				MegaTextButton(onClick = { editing = null }) {
					Text(stringResource(R.string.feature_settings_mega_cancel))
				}
			}
		)
	}

	// Ganzes Farbspektrum mit Helligkeit, Deckkraft und Farbcode
	customColorFor?.let { shortName ->
		var picked by remember(shortName) {
			mutableStateOf(Color(colors.subjectColors[shortName] ?: colors.subjectColorFor(shortName)))
		}
		MegaAlertDialog(
			onDismissRequest = { customColorFor = null },
			title = { Text(stringResource(R.string.feature_settings_mega_subject_custom_color_title)) },
			text = {
				Column(Modifier.verticalScroll(rememberScrollState())) {
					ColorPicker(
						alphaChannel = true,
						initialColor = picked,
						onColorChanged = { picked = it },
						showPreviewText = true,
					)
				}
			},
			confirmButton = {
				MegaTextButton(onClick = {
					viewModel.setSubjectColor(shortName, picked.toArgb())
					customColorFor = null
					editing = null
				}) { Text(stringResource(R.string.feature_settings_mega_subject_apply)) }
			},
			dismissButton = {
				MegaTextButton(onClick = { customColorFor = null }) {
					Text(stringResource(R.string.feature_settings_mega_cancel))
				}
			}
		)
	}
}

/** Runder Farbknopf; [size] = null füllt die verfügbare Breite */
@Composable
private fun ColorDot(argb: Int, selected: Boolean, size: androidx.compose.ui.unit.Dp?, onClick: () -> Unit) {
	Box(
		modifier = Modifier
			.then(if (size != null) Modifier.size(size) else Modifier.fillMaxWidth().aspectRatio(1f))
			.clip(CircleShape)
			.background(Color(argb))
			.border(
				width = if (selected) 3.dp else 1.dp,
				color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
				shape = CircleShape
			)
			.clickable(onClick = onClick)
	)
}

/** Gleiche Farbe (ohne Deckkraft verglichen)? */
private fun Int?.sameColor(argb: Int): Boolean = this != null && (this and 0xFFFFFF) == (argb and 0xFFFFFF)

/** Farbton aus [TimetableColorDefaults.HUES], der [argb] am nächsten kommt (für den Startwert) */
private fun nearestHue(argb: Int): Int {
	fun hsv(c: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(c, it) }
	val target = hsv(argb)
	// Fast ohne Farbe: Grau
	if (target[1] < 0.15f) return TimetableColorDefaults.HUES.last()
	return TimetableColorDefaults.HUES.dropLast(2).minBy { hue ->
		val h = hsv(hue)[0]
		val d = kotlin.math.abs(h - target[0])
		minOf(d, 360f - d)
	}
}

@Composable
private fun SubjectBadge(shortName: String, color: Color, image: String? = null) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(width = 48.dp, height = 36.dp)
			.clip(RoundedCornerShape(8.dp))
			.background(color)
	) {
		if (image != null) {
			AsyncImage(
				model = File(image),
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier.matchParentSize()
			)
			Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.3f)))
		}
		Text(
			shortName.take(4),
			fontWeight = FontWeight.Bold,
			style = MaterialTheme.typography.labelLarge.copy(
				shadow = if (image != null) Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1f), 4f) else null
			),
			color = if (image != null || color.luminance() <= 0.4f) Color.White else Color.Black
		)
	}
}

/** Setzt die Deckkraft (0..1) einer ARGB-Farbe */
private fun withAlpha(argb: Int, alpha: Float): Int =
	((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or (argb and 0xFFFFFF)
