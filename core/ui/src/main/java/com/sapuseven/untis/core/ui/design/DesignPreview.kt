package com.sapuseven.untis.core.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.mega.LocalGlassHaze
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaPill
import com.sapuseven.untis.core.ui.mega.MegaPillItem
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.liquidActive
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.liquidButtonOrNull
import com.sapuseven.untis.core.ui.mega.megaBackdrop
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.scrollEdge
import com.sapuseven.untis.core.ui.timetable.SubjectPalettes
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** So breit wäre der Bildschirm des kleinen Handys in Wirklichkeit; alles darin wird passend verkleinert */
private const val SCREEN_WIDTH = 380f

/**
 * Kleines Handy mit der App im umgebenden [LocalMegaDesign]: gebaut aus denselben Karten und derselben Leiste
 * wie die echte App, mit erfundenen Stunden. Die Leiste lässt sich antippen, die Seiten lassen sich scrollen.
 */
@Composable
internal fun DesignPreviewPhone(settings: UserSettings, modifier: Modifier = Modifier) {
	val design = LocalMegaDesign.current
	val frame = RoundedCornerShape(28.dp)
	var tab by rememberSaveable { mutableIntStateOf(0) }
	BoxWithConstraints(
		modifier
			.aspectRatio(0.56f, matchHeightConstraintsFirst = true)
			.border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), frame)
			.padding(3.dp)
			.clip(RoundedCornerShape(25.dp))
	) {
		val density = LocalDensity.current
		val scale = (maxWidth.value / SCREEN_WIDTH).coerceIn(0.2f, 1f)
		CompositionLocalProvider(LocalDensity provides Density(density.density * scale, 1f)) {
			// Jedes Design bekommt eigene Ebenen, damit vom anderen nichts übrig bleibt
			key(design.liquidAll) {
				val haze = rememberHazeState()
				Box(Modifier.fillMaxSize()) {
					Box(
						Modifier
							.fillMaxSize()
							.hazeSource(haze)
							.background(MaterialTheme.colorScheme.background)
							.megaBackdrop()
					) {
						when (tab) {
							0 -> TimetablePage(settings)
							1 -> HomeworkPage()
							else -> MorePage()
						}
					}
					if (tab == 1) PlusButton(haze, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp))
					CompositionLocalProvider(
						LocalGlassHaze provides if (design.glassBlur && (design.liquidActive || design.glassBlurRadius > 0.dp)) haze else null
					) {
						Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
							if (design.liquidAll) Box(Modifier.matchParentSize().scrollEdge(haze, top = false))
							MegaPill(
								items = listOf(
									rememberVectorPainter(Icons.Outlined.DateRange) to R.string.core_ui_design_timetable,
									painterResource(R.drawable.core_ui_document) to R.string.core_ui_mega_details_block_homework,
									painterResource(R.drawable.core_ui_nav_more) to R.string.core_ui_design_more,
								).mapIndexed { i, (icon, label) -> MegaPillItem(icon, stringResource(label), tab == i) { tab = i } },
								modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp).fillMaxWidth()
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun PlusButton(haze: dev.chrisbanes.haze.HazeState, modifier: Modifier) {
	val scheme = MaterialTheme.colorScheme
	val glass = Modifier.liquidButtonOrNull(haze)
	Box(
		modifier.size(56.dp).then(glass ?: Modifier.background(scheme.primaryContainer, RoundedCornerShape(16.dp))),
		contentAlignment = Alignment.Center
	) {
		Text("+", style = MaterialTheme.typography.headlineMedium, color = if (glass != null) scheme.primary else scheme.onPrimaryContainer)
	}
}

@Composable
private fun PageTitle(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.headlineMedium,
		fontWeight = FontWeight.Bold,
		color = MaterialTheme.colorScheme.onBackground,
		modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp)
	)
}

@Composable
private fun subjectColors(settings: UserSettings): List<Color> {
	val background = MaterialTheme.colorScheme.background
	return SubjectPalettes.byId(settings.subjectPalette).colors.map { Color(it).compositeOver(background) }
}

@Composable
private fun TimetablePage(settings: UserSettings) {
	val colors = subjectColors(settings)
	Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
		PageTitle(stringResource(R.string.core_ui_design_timetable))
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
			GlanceBox(R.string.core_ui_design_now, "10:35", R.string.core_ui_design_subject_1, "204", colors[1], true, Modifier.weight(1f))
			GlanceBox(R.string.core_ui_design_next, "10:50", R.string.core_ui_design_subject_2, "112", colors[4], false, Modifier.weight(1f))
		}
		// Stunden der Woche: 0 = frei, sonst Nummer der Farbe
		val plan = listOf(
			listOf(1, 1, 4, 7, 7, 0, 9), listOf(4, 2, 2, 0, 1, 5, 5), listOf(6, 6, 1, 4, 0, 3, 3),
			listOf(2, 7, 7, 5, 4, 1, 0), listOf(3, 4, 9, 9, 2, 0, 0),
		)
		val names = mapOf(1 to "M", 2 to "E", 3 to "Bio", 4 to "Ku", 5 to "Sp", 6 to "Ge", 7 to "D", 9 to "Mu")
		Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxSize()) {
			plan.forEach { day ->
				Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
					day.forEach { lesson ->
						val color = colors[lesson % colors.size]
						Box(
							contentAlignment = Alignment.Center,
							modifier = Modifier
								.fillMaxWidth()
								.height(64.dp)
								.then(if (lesson == 0) Modifier else Modifier.background(color, RoundedCornerShape(8.dp)))
						) {
							names[lesson]?.let {
								Text(
									it,
									style = MaterialTheme.typography.titleMedium,
									fontWeight = FontWeight.Bold,
									color = if (color.luminance() > 0.35f) Color.Black else Color.White
								)
							}
						}
					}
				}
			}
		}
	}
}

/** Kästchen „Jetzt“/„Nächste“ – wie im echten Stundenplan ohne Schatten und Glaskante */
@Composable
private fun GlanceBox(label: Int, time: String, subject: Int, room: String, accent: Color, selected: Boolean, modifier: Modifier) {
	val scheme = MaterialTheme.colorScheme
	Row(
		modifier
			.glassCard(RoundedCornerShape(16.dp), selected = selected, panel = true, flat = true)
			.padding(8.dp)
			.height(50.dp)
	) {
		Box(Modifier.width(4.dp).fillMaxHeight().background(accent, RoundedCornerShape(2.dp)))
		Column(Modifier.padding(start = 8.dp)) {
			Text(
				stringResource(label) + " · " + time,
				style = MaterialTheme.typography.labelSmall,
				fontWeight = FontWeight.Black,
				color = if (selected) scheme.primary else scheme.onSurfaceVariant,
				maxLines = 1
			)
			Text(
				stringResource(subject),
				style = MaterialTheme.typography.titleSmall,
				fontWeight = FontWeight.Bold,
				color = scheme.onSurface,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			Text(room, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
		}
	}
}

@Composable
private fun HomeworkPage() {
	Column(
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
	) {
		PageTitle(stringResource(R.string.core_ui_mega_details_block_homework))
		listOf(
			R.string.core_ui_design_subject_1, R.string.core_ui_design_subject_2, R.string.core_ui_design_subject_3,
			R.string.core_ui_design_subject_1, R.string.core_ui_design_subject_3, R.string.core_ui_design_subject_2,
		).forEachIndexed { i, subject ->
			Column(
				Modifier
					.fillMaxWidth()
					.glassCard(RoundedCornerShape(20.dp), panel = true)
					.padding(horizontal = 16.dp, vertical = 14.dp)
			) {
				Text(
					stringResource(subject),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold,
					color = MaterialTheme.colorScheme.onSurface
				)
				Text(
					stringResource(R.string.core_ui_design_homework, 42 + i * 7, i + 1),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
		Spacer(Modifier.height(90.dp))
	}
}

@Composable
private fun MorePage() {
	val entries = listOf(
		R.drawable.core_ui_classes to R.string.core_ui_mega_details_block_class,
		R.drawable.core_ui_teachers to R.string.core_ui_mega_details_block_teacher,
		R.drawable.core_ui_rooms to R.string.core_ui_mega_details_block_room,
		R.drawable.core_ui_document to R.string.core_ui_mega_details_block_homework,
	)
	Column(
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
	) {
		PageTitle(stringResource(R.string.core_ui_design_more))
		entries.chunked(2).forEach { row ->
			Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				row.forEach { (icon, label) ->
					Column(
						verticalArrangement = Arrangement.spacedBy(10.dp),
						modifier = Modifier.weight(1f).glassCard(RoundedCornerShape(20.dp), panel = true).padding(16.dp)
					) {
						IconSpot(painterResource(icon))
						Text(
							stringResource(label),
							style = MaterialTheme.typography.titleSmall,
							fontWeight = FontWeight.SemiBold,
							color = MaterialTheme.colorScheme.onSurface,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
					}
				}
			}
		}
		Column(Modifier.fillMaxWidth().glassCard(RoundedCornerShape(22.dp), panel = true)) {
			entries.forEachIndexed { i, (icon, label) ->
				if (i > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
				Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
					IconSpot(painterResource(icon))
					Text(
						stringResource(label),
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurface,
						modifier = Modifier.padding(start = 14.dp)
					)
				}
			}
		}
		Spacer(Modifier.height(90.dp))
	}
}

@Composable
private fun IconSpot(icon: Painter) {
	Box(Modifier.size(38.dp).background(megaSoftFill(0.12f), CircleShape), contentAlignment = Alignment.Center) {
		Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
	}
}
