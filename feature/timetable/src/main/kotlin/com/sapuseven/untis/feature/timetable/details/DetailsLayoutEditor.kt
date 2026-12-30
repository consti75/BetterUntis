package com.sapuseven.untis.feature.timetable.details

import com.sapuseven.untis.core.ui.mega.MegaBarTextButton
import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.MegaFilterChip
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import androidx.compose.runtime.CompositionLocalProvider
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import com.sapuseven.untis.core.ui.mega.pageBackdrop
import com.sapuseven.untis.core.ui.mega.LocalMenuBackdrop
import com.sapuseven.untis.core.ui.mega.MegaDropdownMenu
import com.sapuseven.untis.core.ui.mega.MegaSlider
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import com.sapuseven.untis.core.ui.mega.MegaSwitch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.sapuseven.untis.core.ui.mega.DetailsLayouts
import com.sapuseven.untis.core.model.timetable.Element
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.style.TextOverflow
import kotlin.reflect.KProperty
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
 * wie es später aussieht). Blöcke lassen sich dort mit dem Finger verschieben (gedrückt halten) und
 * am Griff in der Breite ziehen; unten die Einstellungen für den gewählten Block: anzeigen, verschieben,
 * Breite und Größe. Gespeichert wird erst mit „Speichern“.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailsLayoutEditor(
	initial: DetailsLayouts,
	/** Fach, dessen Anordnung zuerst offen ist (null = Standard für alle Fächer) */
	initialSubject: String?,
	/** Fächer für „Gilt für“ */
	subjects: List<SubjectChoice>,
	initialShowEmpty: Boolean,
	period: Period,
	details: LessonDetailsState?,
	note: LessonNote?,
	lateness: TeacherLatenessData?,
	latenessEnabled: Boolean,
	onCancel: () -> Unit,
	onSave: (DetailsLayouts, Boolean) -> Unit,
) {
	// alle Anordnungen (Standard + je Fach); „layout“ ist die gerade bearbeitete
	val scoped = remember { ScopedLayouts(initial, initialSubject) }
	var layout by scoped
	val scope = scoped.subject
	var showEmpty by remember { mutableStateOf(initialShowEmpty) }
	var selected by remember { mutableStateOf(DetailsBlock.entries.first()) }

	// Ziehen in der Vorschau: Lage der Blöcke (bezogen auf die Fläche der Blöcke) und Finger
	var grid by remember { mutableStateOf<LayoutCoordinates?>(null) }
	val coords = remember { HashMap<DetailsBlock, LayoutCoordinates>() }
	val bounds = remember { mutableStateMapOf<DetailsBlock, Rect>() }
	var dragged by remember { mutableStateOf<DetailsBlock?>(null) }
	var finger by remember { mutableStateOf(Offset.Zero) }
	var grab by remember { mutableStateOf(Offset.Zero) }
	var lastTarget by remember { mutableStateOf<DetailsBlock?>(null) }
	val haptics = LocalHapticFeedback.current
	val gapPx = with(LocalDensity.current) { BlockGap.toPx() }

	MegaGlassPage {
		MegaScaffold(
			containerColor = megaScreenColor(),
			contentColor = MaterialTheme.colorScheme.onBackground,
			topBar = {
				CenterAlignedTopAppBar(
					colors = megaTopBarColors(TopAppBarDefaults.centerAlignedTopAppBarColors()),
					title = { Text(stringResource(CoreR.string.core_ui_mega_details_layout_title)) },
					navigationIcon = {
						MegaBarIconButton(onClick = onCancel) {
							Icon(Icons.Outlined.Close, stringResource(CoreR.string.core_ui_mega_details_layout_cancel))
						}
					},
					actions = {
						MegaBarTextButton(
							onClick = {
								// Fach: wieder den Standard nehmen; Standard: Werkszustand
								if (scope != null) scoped.layouts = scoped.layouts.without(scope)
								else {
									layout = DetailsLayout()
									showEmpty = true
								}
							},
							enabled = if (scope != null) scoped.layouts.hasOwn(scope) else !layout.isDefault() || !showEmpty,
						) { Text(stringResource(R.string.feature_timetable_mega_layout_reset), maxLines = 1) }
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
					modifier = Modifier.padding(start = 24.dp, end = 24.dp)
				)
				Text(
					stringResource(R.string.feature_timetable_mega_layout_hint),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 6.dp)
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
							.verticalScroll(rememberScrollState(), enabled = dragged == null)
							.padding(vertical = 12.dp)
					) {
						Text(
							subjects.firstOrNull { it.short == scope }?.long
								?: period.subjects.joinToString(", ") { it.longName.ifBlank { it.shortName } },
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
							front = dragged,
							modifier = Modifier.onGloballyPositioned { grid = it },
							emptyContent = { block -> EmptyBlockPlaceholder(block) },
							wrap = { block, content ->
								val isDragged = dragged == block
								Box(
									Modifier.onGloballyPositioned { c ->
										coords[block] = c
										grid?.takeIf { it.isAttached }?.let { g -> bounds[block] = g.localBoundingBoxOf(c, false) }
									}
								) {
									// sichtbarer Block – folgt beim Ziehen dem Finger
									PreviewFrame(
										selected = block == selected,
										lifted = isDragged,
										modifier = Modifier.graphicsLayer {
											if (isDragged) {
												val b = bounds[block] ?: return@graphicsLayer
												translationX = finger.x - grab.x - b.left
												translationY = finger.y - grab.y - b.top
											}
										},
										content = content,
									)
									// fängt Antippen und Ziehen ab (die Knöpfe in der Vorschau reagieren nicht)
									Box(
										Modifier
											.matchParentSize()
											.pointerInput(block) { detectTapGestures { selected = block } }
											.pointerInput(block) {
												fun toGrid(local: Offset): Offset {
													val g = grid
													val c = coords[block]
													return if (g != null && c != null && g.isAttached && c.isAttached) g.localPositionOf(c, local) else local
												}
												detectDragGesturesAfterLongPress(
													onDragStart = { start ->
														selected = block
														finger = toGrid(start)
														grab = finger - (bounds[block]?.topLeft ?: Offset.Zero)
														lastTarget = null
														dragged = block
														haptics.performHapticFeedback(HapticFeedbackType.LongPress)
													},
													onDragEnd = { dragged = null },
													onDragCancel = { dragged = null },
													onDrag = { change, _ ->
														change.consume()
														finger = toGrid(change.position)
														// über der Mitte eines anderen Blocks? → dorthin rücken
														val target = bounds.entries.firstOrNull { (other, rect) ->
															other != block && other in layout.visible && rect.deflate(minOf(rect.width, rect.height) * 0.2f).contains(finger)
														}?.key
														if (target != null && target != lastTarget) {
															layout = layout.moveTo(block, layout.order.indexOf(target))
															haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
														}
														lastTarget = target
													},
												)
											}
									)
									// Griff rechts: Breite ziehen (rastet bei ⅓, ½, ⅔ und ganz ein)
									if (block == selected && !isDragged) {
										var startWidth by remember { mutableStateOf(0f) }
										var moved by remember { mutableStateOf(0f) }
										WidthHandle(
											modifier = Modifier
												.align(Alignment.CenterEnd)
												.pointerInput(block) {
													detectHorizontalDragGestures(
														onDragStart = {
															startWidth = bounds[block]?.width ?: 0f
															moved = 0f
														},
														onHorizontalDrag = { change, amount ->
															change.consume()
															moved += amount
															val unit = ((grid?.size?.width ?: 0) + gapPx) / DetailsLayout.FULL
															if (unit > 0f) {
																val units = ((startWidth + moved + gapPx) / unit).roundToInt().coerceIn(1, DetailsLayout.FULL)
																val next = layout.withWidth(block, units)
																if (next.widthOf(block) != layout.widthOf(block)) {
																	layout = next
																	haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
																}
															}
														},
													)
												}
										)
									}
								}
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
						ScopeRow(
							scope = scope,
							layouts = scoped.layouts,
							subjects = subjects,
							onScope = { scoped.subject = it },
							onUseDefault = { subject -> scoped.layouts = scoped.layouts.without(subject) },
						)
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
								MegaFilterChip(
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
							MegaSwitch(checked = shown, onCheckedChange = { layout = layout.toggle(selected) })
						}

						// Breite: ein Drittel, halb, zwei Drittel, ganz
						Row(
							verticalAlignment = Alignment.CenterVertically,
							horizontalArrangement = Arrangement.spacedBy(6.dp),
							modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 4.dp)
						) {
							Text(stringResource(R.string.feature_timetable_mega_layout_width), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
							DetailsLayout.WIDTHS.forEach { width ->
								MegaFilterChip(
									selected = layout.widthOf(selected) == width,
									onClick = { layout = layout.withWidth(selected, width) },
									enabled = shown,
									label = {
										Text(
											when (width) {
												2 -> "⅓"
												3 -> "½"
												4 -> "⅔"
												else -> stringResource(R.string.feature_timetable_mega_layout_width_full)
											}
										)
									}
								)
							}
						}

						val size = layout.sizeOf(selected)
						Row(
							verticalAlignment = Alignment.CenterVertically,
							modifier = Modifier.padding(start = 20.dp, end = 20.dp)
						) {
							Text(stringResource(R.string.feature_timetable_mega_layout_size), style = MaterialTheme.typography.bodyLarge)
							MegaSlider(
								value = size.toFloat(),
								onValueChange = { layout = layout.withSize(selected, (it / 5f).roundToInt() * 5) },
								valueRange = DetailsLayout.MIN_SIZE.toFloat()..DetailsLayout.MAX_SIZE.toFloat(),
								steps = (DetailsLayout.MAX_SIZE - DetailsLayout.MIN_SIZE) / 5 - 1,
								enabled = shown,
								modifier = Modifier
									.weight(1f)
									.padding(horizontal = 12.dp)
							)
							Text("$size %", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
						}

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
							MegaSwitch(checked = !showEmpty, onCheckedChange = { showEmpty = !it })
						}

						Row(
							horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
							modifier = Modifier
								.fillMaxWidth()
								.padding(start = 16.dp, end = 16.dp, top = 4.dp)
						) {
							MegaOutlinedButton(onClick = onCancel) { Text(stringResource(CoreR.string.core_ui_mega_details_layout_cancel)) }
							MegaButton(onClick = { onSave(scoped.layouts, showEmpty) }) { Text(stringResource(CoreR.string.core_ui_mega_details_layout_save)) }
						}
					}
				}
			}
		}
	}
}

/** Block in der Vorschau: farbig umrandet, wenn gewählt; hebt sich beim Ziehen leicht an */
@Composable
private fun PreviewFrame(selected: Boolean, lifted: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
	val border by animateColorAsState(
		if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "previewBorder"
	)
	val lift by animateFloatAsState(if (lifted) 1f else 0f, label = "previewLift")
	val shape = RoundedCornerShape(22.dp)
	Box(
		modifier
			.graphicsLayer {
				scaleX = 1f + 0.04f * lift
				scaleY = 1f + 0.04f * lift
				shadowElevation = 14.dp.toPx() * lift
				this.shape = shape
				alpha = 1f - 0.1f * lift
			}
	) {
		content()
		Box(
			Modifier
				.matchParentSize()
				.border(2.dp, border, shape)
		)
	}
}

/** Griff am rechten Rand des gewählten Blocks */
@Composable
private fun WidthHandle(modifier: Modifier) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.padding(end = 2.dp)
			.size(width = 22.dp, height = 44.dp)
			.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp))
	) {
		Icon(
			painterResource(R.drawable.feature_timetable_mega_width_handle),
			contentDescription = stringResource(R.string.feature_timetable_mega_layout_resize),
			tint = MaterialTheme.colorScheme.onPrimary,
			modifier = Modifier.size(18.dp)
		)
	}
}

/** Platzhalter für einen Block, der bei dieser Stunde gerade nichts zu zeigen hat */
@Composable
private fun EmptyBlockPlaceholder(block: DetailsBlock) {
	val outline = MaterialTheme.colorScheme.outline
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center,
		modifier = Modifier
			.fillMaxWidth()
			.fillBlockHeight()
			.heightIn(min = 64.dp)
			.drawBehind {
				drawRoundRect(
					color = outline,
					cornerRadius = CornerRadius(20.dp.toPx()),
					style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
				)
			}
			.padding(12.dp)
	) {
		Text(
			stringResource(block.label),
			style = MaterialTheme.typography.titleSmall,
			textAlign = TextAlign.Center,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
		Text(
			stringResource(R.string.feature_timetable_mega_layout_empty),
			style = MaterialTheme.typography.bodySmall,
			textAlign = TextAlign.Center,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
	}
}

/** Ein Fach zur Auswahl bei „Gilt für“ */
internal data class SubjectChoice(val short: String, val long: String)

/** Fächer für „Gilt für“: das Fach der offenen Stunde zuerst, dann die eigenen Fächer nach Namen */
internal fun subjectChoices(current: Period?, mine: List<Element>?): List<SubjectChoice> {
	val list = LinkedHashMap<String, SubjectChoice>()
	current?.subjects?.forEach { list[it.shortName] = SubjectChoice(it.shortName, it.longName.ifBlank { it.shortName }) }
	mine.orEmpty().sortedBy { it.longName.ifBlank { it.shortName }.lowercase() }.forEach {
		if (it.shortName !in list) list[it.shortName] = SubjectChoice(it.shortName, it.longName.ifBlank { it.shortName })
	}
	return list.values.toList()
}

/** Gerade bearbeitete Anordnung: Standard oder die eines Fachs (Änderungen landen nur dort) */
private class ScopedLayouts(initial: DetailsLayouts, subject: String?) {
	var layouts by mutableStateOf(initial)
	var subject by mutableStateOf(subject)

	operator fun getValue(thisRef: Any?, property: KProperty<*>): DetailsLayout = layouts.forSubject(subject)
	operator fun setValue(thisRef: Any?, property: KProperty<*>, value: DetailsLayout) {
		layouts = layouts.with(subject, value)
	}
}

/** „Gilt für: Alle Fächer / nur Biologie“ – mit Hinweis, was gerade bearbeitet wird */
@Composable
private fun ScopeRow(
	scope: String?,
	layouts: DetailsLayouts,
	subjects: List<SubjectChoice>,
	onScope: (String?) -> Unit,
	onUseDefault: (String) -> Unit,
) {
	var open by remember { mutableStateOf(false) }
	// auch Fächer mit eigener Anordnung, die gerade nicht im Stundenplan stehen
	val all = subjects + layouts.subjects.keys.filter { key -> subjects.none { it.short == key } }.map { SubjectChoice(it, it) }
	val name = all.firstOrNull { it.short == scope }?.long ?: scope
	val allLabel = stringResource(R.string.feature_timetable_mega_layout_scope_all)
	Column(Modifier.padding(start = 20.dp, end = 16.dp, bottom = 10.dp)) {
		Row(verticalAlignment = Alignment.CenterVertically) {
			Text(
				stringResource(R.string.feature_timetable_mega_layout_scope),
				style = MaterialTheme.typography.bodyLarge,
				modifier = Modifier.padding(end = 12.dp)
			)
			Box(Modifier.weight(1f)) {
				MegaOutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
					Text(
						if (scope == null) allLabel else name.orEmpty(),
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
					Icon(Icons.Filled.ArrowDropDown, null)
				}
				MegaDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
					DropdownMenuItem(
						text = { Text(allLabel, fontWeight = if (scope == null) FontWeight.Bold else null) },
						onClick = {
							onScope(null)
							open = false
						}
					)
					if (all.isNotEmpty()) HorizontalDivider()
					all.forEach { choice ->
						DropdownMenuItem(
							text = { Text(choice.long, fontWeight = if (choice.short == scope) FontWeight.Bold else null) },
							trailingIcon = if (layouts.hasOwn(choice.short)) {
								{
									Text(
										stringResource(R.string.feature_timetable_mega_layout_scope_custom_mark),
										style = MaterialTheme.typography.labelMedium,
										color = MaterialTheme.colorScheme.primary
									)
								}
							} else null,
							onClick = {
								onScope(choice.short)
								open = false
							}
						)
					}
				}
			}
		}
		Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
			Text(
				when {
					scope == null -> stringResource(R.string.feature_timetable_mega_layout_scope_all_desc)
					layouts.hasOwn(scope) -> stringResource(R.string.feature_timetable_mega_layout_scope_own, name.orEmpty())
					else -> stringResource(R.string.feature_timetable_mega_layout_scope_new, name.orEmpty())
				},
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.weight(1f)
			)
			if (scope != null && layouts.hasOwn(scope)) {
				MegaTextButton(onClick = { onUseDefault(scope) }) {
					Text(stringResource(R.string.feature_timetable_mega_layout_use_default), maxLines = 1)
				}
			}
		}
		HorizontalDivider(Modifier.padding(top = 6.dp))
	}
}

/** Editor als Vollbild über den Stunden-Details (mit der gerade offenen Stunde als Vorschau) */
@Composable
internal fun DetailsLayoutEditorDialog(
	initial: DetailsLayouts,
	/** Fach, dessen Anordnung zuerst offen ist (null = Standard für alle Fächer) */
	initialSubject: String?,
	/** Fächer für „Gilt für“ */
	subjects: List<SubjectChoice>,
	initialShowEmpty: Boolean,
	period: Period,
	details: LessonDetailsState?,
	note: LessonNote?,
	lateness: TeacherLatenessData?,
	latenessEnabled: Boolean,
	onDismiss: () -> Unit,
	onSave: (DetailsLayouts, Boolean) -> Unit,
) {
	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
	) {
		// Eigenes Fenster: Das Menü darin zeigt durchs Glas den Editor, nicht die Seite unter dem Fenster
		val backdrop = rememberPageBackdrop()
		CompositionLocalProvider(LocalMenuBackdrop provides backdrop) {
			Box(Modifier.pageBackdrop(backdrop)) {
				DetailsLayoutEditor(
					initial = initial,
					initialSubject = initialSubject,
					subjects = subjects,
					initialShowEmpty = initialShowEmpty,
					period = period,
					details = details,
					note = note,
					lateness = lateness,
					latenessEnabled = latenessEnabled,
					onCancel = onDismiss,
					onSave = { layouts, showEmpty ->
						onSave(layouts, showEmpty)
						onDismiss()
					}
				)
			}
		}
	}
}
