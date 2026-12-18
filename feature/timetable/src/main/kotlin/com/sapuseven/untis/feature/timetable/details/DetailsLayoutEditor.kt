package com.sapuseven.untis.feature.timetable.details

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.model.notes.LessonNote
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.mega.DetailsBlock
import com.sapuseven.untis.core.ui.mega.DetailsLayout
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors
import com.sapuseven.untis.feature.timetable.R
import kotlin.math.roundToInt
import com.sapuseven.untis.core.ui.R as CoreR

/**
 * MEGA Untis: Stunden-Details anordnen – oben eine Live-Vorschau mit den echten Karten (genau so,
 * wie es später aussieht), unten die Einstellungen für den angetippten Block: anzeigen, verschieben
 * und Größe. Gespeichert wird erst mit „Speichern“.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailsLayoutEditor(
	initial: DetailsLayout,
	initialShowEmpty: Boolean,
	period: Period,
	details: LessonDetailsState?,
	note: LessonNote?,
	lateness: TeacherLatenessData?,
	latenessEnabled: Boolean,
	onCancel: () -> Unit,
	onSave: (DetailsLayout, Boolean) -> Unit,
) {
	var layout by remember { mutableStateOf(initial) }
	var showEmpty by remember { mutableStateOf(initialShowEmpty) }
	var selected by remember { mutableStateOf(initial.order.first()) }

	MegaGlassPage {
		Scaffold(
			containerColor = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
			topBar = {
				CenterAlignedTopAppBar(
					colors = megaTopBarColors(TopAppBarDefaults.centerAlignedTopAppBarColors()),
					title = { Text(stringResource(CoreR.string.core_ui_mega_details_layout_title)) },
					navigationIcon = {
						IconButton(onClick = onCancel) {
							Icon(Icons.Outlined.Close, stringResource(CoreR.string.core_ui_mega_details_layout_cancel))
						}
					},
				)
			}
		) { padding ->
			Column(
				Modifier
					.padding(padding)
					.fillMaxSize()
					.navigationBarsPadding()
			) {
				// --- Live-Vorschau ---
				Text(
					stringResource(R.string.feature_timetable_mega_layout_preview),
					style = MaterialTheme.typography.labelLarge,
					color = MaterialTheme.colorScheme.primary,
					modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp)
				)
				Surface(
					shape = RoundedCornerShape(28.dp),
					color = MaterialTheme.colorScheme.surfaceContainerLow,
					border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
					modifier = Modifier
						.weight(1f)
						.fillMaxWidth()
						.padding(horizontal = 12.dp)
				) {
					Column(
						horizontalAlignment = Alignment.CenterHorizontally,
						modifier = Modifier
							.verticalScroll(rememberScrollState())
							.padding(vertical = 12.dp)
					) {
						Text(
							period.subjects.joinToString(", ") { it.longName.ifBlank { it.shortName } },
							style = MaterialTheme.typography.titleLarge,
							textAlign = TextAlign.Center,
							modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
						)
						LessonDetailBlocks(
							period = period,
							details = details,
							layout = layout,
							showEmpty = showEmpty,
							note = note,
							lateness = lateness,
							latenessAskAll = false,
							latenessEnabled = latenessEnabled,
							wrap = { block, content ->
								PreviewBlock(selected = block == selected, onClick = { selected = block }, content = content)
							}
						)
					}
				}

				// --- Einstellungen für den gewählten Block ---
				Surface(
					shape = RoundedCornerShape(28.dp),
					color = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)).containerColor,
					border = megaCardBorder(),
					modifier = Modifier
						.fillMaxWidth()
						.padding(12.dp)
				) {
					Column(Modifier.padding(vertical = 12.dp)) {
						val chipState = rememberLazyListState()
						LaunchedEffect(selected) {
							chipState.animateScrollToItem(layout.order.indexOf(selected).coerceAtLeast(0))
						}
						LazyRow(
							state = chipState,
							horizontalArrangement = Arrangement.spacedBy(8.dp),
							contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
						) {
							items(layout.order, key = { it.name }) { block ->
								val hidden = block in layout.hidden
								FilterChip(
									selected = block == selected,
									onClick = { selected = block },
									label = {
										Text(
											stringResource(block.label),
											textDecoration = if (hidden) TextDecoration.LineThrough else null
										)
									},
									modifier = Modifier.animateItem()
								)
							}
						}

						val index = layout.order.indexOf(selected)
						val shown = selected !in layout.hidden
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp)
						) {
							Text(
								stringResource(selected.label),
								style = MaterialTheme.typography.titleMedium,
								fontWeight = FontWeight.Bold,
								modifier = Modifier.weight(1f)
							)
							FilledTonalIconButton(onClick = { layout = layout.move(selected, -1) }, enabled = index > 0) {
								Icon(Icons.Filled.KeyboardArrowUp, stringResource(CoreR.string.core_ui_mega_details_layout_up))
							}
							FilledTonalIconButton(onClick = { layout = layout.move(selected, 1) }, enabled = index < layout.order.lastIndex) {
								Icon(Icons.Filled.KeyboardArrowDown, stringResource(CoreR.string.core_ui_mega_details_layout_down))
							}
							Spacer(Modifier.width(8.dp))
							Switch(checked = shown, onCheckedChange = { layout = layout.toggle(selected) })
						}

						val size = layout.sizeOf(selected)
						Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
							Text(stringResource(R.string.feature_timetable_mega_layout_size), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
							Text("$size %", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
						}
						Slider(
							value = size.toFloat(),
							onValueChange = { layout = layout.withSize(selected, (it / 5f).roundToInt() * 5) },
							valueRange = DetailsLayout.MIN_SIZE.toFloat()..DetailsLayout.MAX_SIZE.toFloat(),
							steps = (DetailsLayout.MAX_SIZE - DetailsLayout.MIN_SIZE) / 5 - 1,
							enabled = shown,
							modifier = Modifier.padding(horizontal = 16.dp)
						)

						HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier
								.fillMaxWidth()
								.clickable { showEmpty = !showEmpty }
								.padding(horizontal = 20.dp, vertical = 8.dp)
						) {
							Column(Modifier.weight(1f)) {
								Text(stringResource(CoreR.string.core_ui_mega_details_layout_hide_empty), style = MaterialTheme.typography.bodyLarge)
								Text(
									stringResource(CoreR.string.core_ui_mega_details_layout_hide_empty_desc),
									style = MaterialTheme.typography.bodySmall,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
							}
							Switch(checked = !showEmpty, onCheckedChange = { showEmpty = !it })
						}

						Row(
							horizontalArrangement = Arrangement.spacedBy(8.dp),
							modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
						) {
							OutlinedButton(
								onClick = {
									layout = DetailsLayout()
									showEmpty = false
								},
								enabled = !layout.isDefault() || showEmpty,
								modifier = Modifier.weight(1f)
							) { Text(stringResource(CoreR.string.core_ui_mega_details_layout_reset), maxLines = 1) }
							OutlinedButton(onClick = onCancel) { Text(stringResource(CoreR.string.core_ui_mega_details_layout_cancel)) }
							Button(onClick = { onSave(layout, showEmpty) }) { Text(stringResource(CoreR.string.core_ui_mega_details_layout_save)) }
						}
					}
				}
			}
		}
	}
}

/** Block in der Vorschau: antippbar (die Knöpfe darin reagieren nicht) und farbig umrandet, wenn gewählt */
@Composable
private fun PreviewBlock(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
	val border by animateColorAsState(
		if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "previewBorder"
	)
	Box(Modifier.padding(horizontal = 4.dp)) {
		content()
		Box(
			Modifier
				.matchParentSize()
				.border(2.dp, border, RoundedCornerShape(24.dp))
				.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
		)
	}
}

/** Editor als Vollbild über den Stunden-Details (mit der gerade offenen Stunde als Vorschau) */
@Composable
internal fun DetailsLayoutEditorDialog(
	initial: DetailsLayout,
	initialShowEmpty: Boolean,
	period: Period,
	details: LessonDetailsState?,
	note: LessonNote?,
	lateness: TeacherLatenessData?,
	latenessEnabled: Boolean,
	onDismiss: () -> Unit,
	onSave: (DetailsLayout, Boolean) -> Unit,
) {
	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
	) {
		DetailsLayoutEditor(
			initial = initial,
			initialShowEmpty = initialShowEmpty,
			period = period,
			details = details,
			note = note,
			lateness = lateness,
			latenessEnabled = latenessEnabled,
			onCancel = onDismiss,
			onSave = { layout, showEmpty ->
				onSave(layout, showEmpty)
				onDismiss()
			}
		)
	}
}
