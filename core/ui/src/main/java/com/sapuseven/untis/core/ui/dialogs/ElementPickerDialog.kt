package com.sapuseven.untis.core.ui.dialogs

import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.MegaTextField
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.functional.None
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaGlassEverywhere
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors

/*
 * MEGA Untis: Auswahl von Klassen, Lehrkräften und Räumen im neuen Design.
 *
 * - Suchfeld immer sichtbar (sucht auch im langen Namen)
 * - Art (Klassen/Lehrkräfte/Räume) als Knöpfe oben – unten liegt die schwebende Leiste der App
 * - Einträge als Kacheln (mit „Glas-Optik überall“ als Glas), langer Name darunter
 * - Stundenpläne, die die Schule nicht freigibt, stehen getrennt mit Schloss am Ende
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElementPickerDialogFullscreen(
	title: @Composable () -> Unit,
	elements: Map<ElementType, List<Element>>,
	initialType: ElementType? = null,
	multiSelect: Boolean = false,
	hideTypeSelection: Boolean = false,
	hideTypeSelectionPersonal: Boolean = false,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: Element?) -> Unit = {},
	onMultiSelect: (selectedItems: List<Element>) -> Unit = {},
	additionalActions: (@Composable () -> Unit) = {}
) {
	val selection = remember { mutableStateSetOf<Element>() }
	var selectedType by remember { mutableStateOf(initialType) }
	var search by remember { mutableStateOf("") }

	BackHandler {
		onDismiss(false)
	}

	// Deckender Grund, damit die Seite darunter nicht durchscheint
	Box(
		Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background)
	) {
		MegaGlassPage {
			MegaScaffold(
				containerColor = megaScreenColor(),
				contentColor = MaterialTheme.colorScheme.onBackground,
				topBar = {
					TopAppBar(
						colors = megaTopBarColors(TopAppBarDefaults.topAppBarColors()),
						title = title,
						navigationIcon = {
							MegaBarIconButton(onClick = { onDismiss(false) }) {
								Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.core_ui_picker_close))
							}
						},
						actions = {
							additionalActions()
							if (multiSelect) {
								MegaBarIconButton(
									onClick = {
										onMultiSelect(selection.toList())
										onDismiss(true)
									},
									enabled = selection.isNotEmpty()
								) {
									Icon(Icons.Outlined.Check, stringResource(R.string.core_ui_picker_done))
								}
							}
						}
					)
				},
				contentWindowInsets = WindowInsets.None
			) { innerPadding ->
				Column(
					modifier = Modifier
						.padding(innerPadding)
						.fillMaxSize()
				) {
					PickerSearchField(
						value = search,
						onValueChange = { search = it },
						type = selectedType,
						modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
					)

					if (!hideTypeSelection)
						ElementPickerTypeSelection(
							selectedType = selectedType,
							hideTypeSelectionPersonal = hideTypeSelectionPersonal,
							onTypeChange = { selectedType = it },
							onDismiss = onDismiss,
							onSelect = onSelect,
							modifier = Modifier.padding(vertical = 8.dp)
						)

					val bottom = LocalMegaDesign.current.bottomBarSpace +
						WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
					ElementPickerElements(
						selectedType = selectedType,
						multiSelect = multiSelect,
						onDismiss = onDismiss,
						onSelect = onSelect,
						elements = elements,
						selection = selection,
						filter = search,
						modifier = Modifier
							.fillMaxWidth()
							.weight(1f),
						contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom + 16.dp)
					)
				}
			}
		}
	}
}

@Composable
fun ElementPickerDialog(
	title: (@Composable () -> Unit)?,
	elements: Map<ElementType, List<Element>>,
	initialType: ElementType? = null,
	hideTypeSelection: Boolean = false,
	hideTypeSelectionPersonal: Boolean = false,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: Element?) -> Unit = {}
) {
	val selection = remember { mutableStateSetOf<Element>() }
	var selectedType by remember { mutableStateOf(initialType) }
	var search by remember { mutableStateOf("") }

	Dialog(onDismissRequest = { onDismiss(false) }) {
		com.sapuseven.untis.core.ui.mega.MegaDialogSurface(
			modifier = Modifier.padding(vertical = 24.dp),
			shape = AlertDialogDefaults.shape,
			color = AlertDialogDefaults.containerColor,
			tonalElevation = AlertDialogDefaults.TonalElevation
		) {
			Column {
				title?.let {
					ProvideTextStyle(value = MaterialTheme.typography.headlineSmall) {
						Box(
							Modifier
								.padding(top = 24.dp, bottom = 12.dp)
								.padding(horizontal = 24.dp)
						) {
							title()
						}
					}
				}

				PickerSearchField(
					value = search,
					onValueChange = { search = it },
					type = selectedType,
					modifier = Modifier.padding(horizontal = 16.dp)
				)

				if (!hideTypeSelection)
					ElementPickerTypeSelection(
						selectedType = selectedType,
						hideTypeSelectionPersonal = hideTypeSelectionPersonal,
						onTypeChange = { selectedType = it },
						onDismiss = onDismiss,
						onSelect = onSelect,
						modifier = Modifier.padding(vertical = 8.dp)
					)

				ElementPickerElements(
					selectedType = selectedType,
					onDismiss = onDismiss,
					onSelect = onSelect,
					elements = elements,
					selection = selection,
					filter = search,
					modifier = Modifier
						.fillMaxWidth()
						.weight(1f, fill = false)
						.heightIn(min = 160.dp),
					contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
				)
			}
		}
	}
}

/** Suchfeld als runde Pille (bei Glas-Optik auf Glas) */
@Composable
private fun PickerSearchField(
	value: String,
	onValueChange: (String) -> Unit,
	type: ElementType?,
	modifier: Modifier = Modifier,
) {
	val glass = megaGlassEverywhere()
	val shape = RoundedCornerShape(28.dp)
	MegaTextField(
		value = value,
		onValueChange = onValueChange,
		singleLine = true,
		placeholder = {
			Text(
				stringResource(
					when (type) {
						ElementType.CLASS -> R.string.core_ui_picker_search_classes
						ElementType.TEACHER -> R.string.core_ui_picker_search_teachers
						ElementType.ROOM -> R.string.core_ui_picker_search_rooms
						else -> R.string.core_ui_picker_search
					}
				)
			)
		},
		leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
		trailingIcon = {
			if (value.isNotEmpty()) IconButton(onClick = { onValueChange("") }) {
				Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.core_ui_picker_search_clear))
			}
		},
		shape = shape,
		colors = if (glass) OutlinedTextFieldDefaults.colors(
			focusedContainerColor = Color.Transparent,
			unfocusedContainerColor = Color.Transparent,
			unfocusedBorderColor = Color.Transparent,
		) else OutlinedTextFieldDefaults.colors(
			focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
			unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
			unfocusedBorderColor = Color.Transparent,
		),
		modifier = modifier
			.fillMaxWidth()
			.then(if (glass && !LocalMegaDesign.current.liquidAll) Modifier.glassCard(shape, panel = true) else Modifier)
	)
}

@Composable
fun ElementPickerElements(
	selectedType: ElementType?,
	multiSelect: Boolean = false,
	modifier: Modifier,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: Element?) -> Unit = {},
	elements: Map<ElementType, List<Element>>,
	selection: MutableSet<Element>,
	filter: String = "",
	contentPadding: PaddingValues = PaddingValues(0.dp)
) {
	// MEGA Untis: beim Wechsel Klassen/Lehrkräfte/Räume seitlich hinein- bzw. herausgleiten –
	// wie zwischen „Prüfungen“ und „Noten“ (Richtung je nach Reihenfolge in der Leiste)
	androidx.compose.animation.AnimatedContent(
		targetState = selectedType,
		transitionSpec = {
			val direction = if (typeOrder(targetState) >= typeOrder(initialState)) 1 else -1
			(androidx.compose.animation.slideInHorizontally { it / 4 * direction } + androidx.compose.animation.fadeIn()) togetherWith
				(androidx.compose.animation.slideOutHorizontally { -it / 4 * direction } + androidx.compose.animation.fadeOut())
		},
		label = "pickerType",
		modifier = modifier
	) { type ->
		ElementPickerElementsContent(
			selectedType = type,
			multiSelect = multiSelect,
			modifier = Modifier.fillMaxSize(),
			onDismiss = onDismiss,
			onSelect = onSelect,
			elements = elements,
			selection = selection,
			filter = filter,
			contentPadding = contentPadding
		)
	}
}

private fun typeOrder(type: ElementType?): Int = when (type) {
	ElementType.CLASS -> 1
	ElementType.TEACHER -> 2
	ElementType.SUBJECT -> 3
	ElementType.ROOM -> 4
	else -> 0
}

@Composable
private fun ElementPickerElementsContent(
	selectedType: ElementType?,
	multiSelect: Boolean,
	modifier: Modifier,
	onDismiss: (success: Boolean) -> Unit,
	onSelect: (selectedItem: Element?) -> Unit,
	elements: Map<ElementType, List<Element>>,
	selection: MutableSet<Element>,
	filter: String,
	contentPadding: PaddingValues,
) {
	val (allowed, locked) = remember(selectedType, filter, elements) {
		elements[selectedType]
			?.filter { it.shortName.contains(filter.trim(), true) || it.longName.contains(filter.trim(), true) }
			?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.shortName })
			.orEmpty()
			.partition { it.timetableAllowed }
	}

	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
	) {
		if (selectedType == null) {
			PickerHint(Icons.Outlined.Info, stringResource(R.string.core_ui_picker_select_type))
			return@Box
		}
		if (allowed.isEmpty() && locked.isEmpty()) {
			PickerHint(
				Icons.Outlined.Search,
				stringResource(if (filter.isBlank()) R.string.core_ui_picker_empty else R.string.core_ui_picker_no_results)
			)
			return@Box
		}

		LazyVerticalGrid(
			columns = GridCells.Adaptive(104.dp),
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
			contentPadding = contentPadding,
			modifier = Modifier.fillMaxSize()
		) {
			// Überschriften nur, wenn es beide Gruppen gibt
			val showHeaders = allowed.isNotEmpty() && locked.isNotEmpty()
			if (showHeaders) item(key = "header_allowed", span = { GridItemSpan(maxLineSpan) }) {
				PickerHeader(stringResource(R.string.core_ui_picker_available, allowed.size))
			}
			items(items = allowed, key = { "${it.type}_${it.id}" }) { item ->
				ElementTile(
					element = item,
					selected = multiSelect && selection.contains(item),
					multiSelect = multiSelect,
					onClick = {
						if (multiSelect) {
							if (selection.contains(item)) selection -= item else selection += item
						} else {
							onSelect(item)
							onDismiss(true)
						}
					}
				)
			}
			if (locked.isNotEmpty()) {
				item(key = "header_locked", span = { GridItemSpan(maxLineSpan) }) {
					Column(Modifier.padding(top = if (allowed.isEmpty()) 0.dp else 12.dp)) {
						PickerHeader(stringResource(R.string.core_ui_picker_locked, locked.size))
						Text(
							stringResource(R.string.core_ui_picker_locked_desc),
							style = MaterialTheme.typography.bodySmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant,
							modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
						)
					}
				}
				items(items = locked, key = { "${it.type}_${it.id}" }) { item ->
					ElementTile(element = item, selected = false, multiSelect = multiSelect, onClick = null)
				}
			}
		}
	}
}

@Composable
private fun PickerHeader(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.titleSmall,
		color = MaterialTheme.colorScheme.primary,
		modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
	)
}

@Composable
private fun PickerHint(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.padding(32.dp)
	) {
		Icon(
			imageVector = icon,
			contentDescription = null,
			tint = MaterialTheme.colorScheme.primary,
			modifier = Modifier
				.size(72.dp)
				.padding(bottom = 16.dp)
		)
		Text(
			text,
			style = MaterialTheme.typography.bodyLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
	}
}

/** Eine Kachel: Kürzel groß, langer Name klein darunter; gesperrte blass mit Schloss */
@Composable
private fun ElementTile(
	element: Element,
	selected: Boolean,
	multiSelect: Boolean,
	onClick: (() -> Unit)?,
) {
	val shape = RoundedCornerShape(18.dp)
	val glass = megaGlassEverywhere()
	val locked = onClick == null
	val scheme = MaterialTheme.colorScheme
	val background = when {
		glass -> Modifier.glassCard(shape, selected = selected, panel = true)
		selected -> Modifier
			.clip(shape)
			.background(scheme.primaryContainer)
		else -> Modifier
			.clip(shape)
			.background(scheme.surfaceContainerHigh)
	}
	val longName = element.longName.takeIf { it.isNotBlank() && !it.equals(element.shortName, ignoreCase = true) }

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 64.dp)
			.then(background)
			.then(if (selected && !glass) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
			.clip(shape)
			.then(
				if (onClick != null) Modifier.clickable(
					role = if (multiSelect) Role.Checkbox else Role.Button,
					onClick = onClick
				) else Modifier
			)
			.alpha(if (locked) 0.6f else 1f)
			.padding(horizontal = 12.dp, vertical = 10.dp)
	) {
		Column(Modifier.align(Alignment.CenterStart)) {
			Text(
				element.shortName,
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold,
				color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
			if (longName != null || locked || selected) Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier.padding(top = 2.dp)
			) {
				if (locked || selected) {
					Icon(
						imageVector = if (locked) Icons.Outlined.Lock else Icons.Outlined.CheckCircle,
						contentDescription = stringResource(if (locked) R.string.core_ui_picker_locked_item else R.string.core_ui_picker_selected),
						tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
						modifier = Modifier
							.padding(end = 4.dp)
							.size(12.dp)
					)
				}
				longName?.let {
					Text(
						it,
						style = MaterialTheme.typography.bodySmall,
						color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
				}
			}
		}
	}
}

/** Art wählen: eigener Plan, Klassen, Lehrkräfte, Räume – als Knöpfe in einer Reihe */
@Composable
fun ElementPickerTypeSelection(
	selectedType: ElementType?,
	hideTypeSelectionPersonal: Boolean = false,
	onTypeChange: (ElementType?) -> Unit,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: Element?) -> Unit = {},
	modifier: Modifier = Modifier,
) {
	val glass = megaGlassEverywhere()
	val shape = RoundedCornerShape(24.dp)
	Row(
		horizontalArrangement = Arrangement.spacedBy(4.dp),
		modifier = modifier
			.padding(horizontal = 16.dp)
			.fillMaxWidth()
			.then(
				if (glass) Modifier.glassCard(shape, panel = true)
				else Modifier
					.clip(shape)
					.background(MaterialTheme.colorScheme.surfaceContainerHigh)
			)
			.padding(4.dp)
	) {
		if (!hideTypeSelectionPersonal)
			TypeSegment(painterResource(R.drawable.core_ui_personal), stringResource(R.string.core_ui_picker_personal), selected = false) {
				onSelect(null)
				onDismiss(true)
			}
		TypeSegment(painterResource(R.drawable.core_ui_classes), stringResource(R.string.core_ui_picker_classes), selectedType == ElementType.CLASS) {
			onTypeChange(ElementType.CLASS)
		}
		TypeSegment(painterResource(R.drawable.core_ui_teachers), stringResource(R.string.core_ui_picker_teachers), selectedType == ElementType.TEACHER) {
			onTypeChange(ElementType.TEACHER)
		}
		TypeSegment(painterResource(R.drawable.core_ui_rooms), stringResource(R.string.core_ui_picker_rooms), selectedType == ElementType.ROOM) {
			onTypeChange(ElementType.ROOM)
		}
	}
}

@Composable
private fun RowScope.TypeSegment(icon: Painter, label: String, selected: Boolean, onClick: () -> Unit) {
	val scheme = MaterialTheme.colorScheme
	val shape = RoundedCornerShape(20.dp)
	// MEGA Untis: Markierung und Schrift blenden weich um
	val content by androidx.compose.animation.animateColorAsState(if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant, label = "segmentContent")
	val fill by androidx.compose.animation.animateColorAsState(if (selected) scheme.primaryContainer else scheme.primaryContainer.copy(alpha = 0f), label = "segmentFill")
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier
			.weight(1f)
			.clip(shape)
			.background(fill)
			.clickable(role = Role.Tab, onClick = onClick)
			.padding(vertical = 8.dp, horizontal = 2.dp)
	) {
		Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
		Text(
			label,
			style = MaterialTheme.typography.labelMedium,
			fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
			color = content,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(top = 2.dp)
		)
	}
}
