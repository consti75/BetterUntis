package com.sapuseven.untis.feature.timetable.more

import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import kotlin.math.roundToInt
import dev.chrisbanes.haze.HazeState
import com.sapuseven.untis.core.ui.mega.liquidPanel
import com.sapuseven.untis.core.ui.mega.liquidTouch
import com.sapuseven.untis.core.ui.mega.liquidAll
import androidx.compose.foundation.layout.add
import com.sapuseven.untis.core.ui.mega.scrollEdge
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import com.sapuseven.untis.core.ui.mega.pageBackdrop
import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.megaSeasonCap
import com.sapuseven.untis.core.ui.mega.megaSeasonOrnaments
import androidx.compose.ui.layout.layout
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import com.sapuseven.untis.core.ui.mega.megaBackdrop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.navigation.FeatureRouteGroup
import com.sapuseven.untis.core.domain.navigation.FeatureRouteItem
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationEnter
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationExit
import com.sapuseven.untis.core.ui.dialogs.ElementPickerDialogFullscreen
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaGlassDefaults
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.pressScale
import com.sapuseven.untis.feature.timetable.R
import com.sapuseven.untis.feature.timetable.drawer.TimetableDrawerViewModel
import com.sapuseven.untis.core.ui.R as CoreUiR

/**
 * „Mehr“-Seite im neuen Design (MEGA Untis): alles, was sonst in der Seitenleiste steht und nicht
 * in der schwebenden Leiste unten Platz hat – Profil, Favoriten, Stundenpläne der Schule,
 * Freie Räume, Nachrichten und Einstellungen.
 */
@Composable
internal fun MoreScreen(
	viewModel: TimetableDrawerViewModel = hiltViewModel(),
	routes: List<FeatureRouteItem>,
	onNavigate: (Any) -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	onUserListClick: () -> Unit,
) {
	val user by viewModel.activeUser.collectAsStateWithLifecycle()
	val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
	val elements by viewModel.elements.collectAsStateWithLifecycle()
	val latenessEnabled by viewModel.latenessEnabled.collectAsStateWithLifecycle()

	var elementPicker by remember { mutableStateOf<ElementType?>(null) }
	var bookmarkPicker by remember { mutableStateOf(false) }
	var latenessOverview by remember { mutableStateOf(false) }
	var showReport by remember { mutableStateOf(false) }
	var statistics by remember { mutableStateOf(false) }
	val scroll = rememberScrollState()
	// Liquid Glass: Beim Scrollen löst sich der Inhalt unter der Statusleiste weich auf
	val edge = rememberPageBackdrop()
	// Die Profil-Karte ist dann echtes Glas: Sie bleibt oben hängen, die Seite läuft darunter durch
	val density = LocalDensity.current
	var profileY by remember { mutableIntStateOf(0) }
	var profileHeight by remember { mutableIntStateOf(with(density) { 84.dp.roundToPx() }) }

	// MEGA Untis: „Mehr“ unten erneut angetippt → alle Untermenüs schließen und nach oben springen
	val reselected = com.sapuseven.untis.core.ui.mega.LocalMegaBarState.current.moreReselected
	val handledReselect = remember { androidx.compose.runtime.mutableIntStateOf(reselected) }
	androidx.compose.runtime.LaunchedEffect(reselected) {
		if (reselected == handledReselect.intValue) return@LaunchedEffect
		handledReselect.intValue = reselected
		val anyOpen = elementPicker != null || bookmarkPicker || latenessOverview || statistics
		elementPicker = null
		bookmarkPicker = false
		latenessOverview = false
		statistics = false
		if (!anyOpen) scroll.animateScrollTo(0)
	}

	val schoolRoutes = routes.filter { it.group == FeatureRouteGroup.SCHOOL }
	val otherRoutes = routes.filter { it.group != FeatureRouteGroup.SCHOOL }

	// Grundfarbe für Schrift und Symbole – ohne sie wäre der Text im dunklen Design schwarz
	androidx.compose.runtime.CompositionLocalProvider(
		androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground
	) {
	Box(
		Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background)
			.megaBackdrop()
	) {
		Column(
			modifier = Modifier
				.fillMaxSize()
				.pageBackdrop(edge)
				.verticalScroll(scroll)
				.padding(horizontal = 16.dp)
		) {
			Spacer(
				Modifier
					.windowInsetsTopHeight(WindowInsets.statusBars)
					// Festtags-Deko über die ganze Breite (der Rand der Spalte wird ausgeglichen)
					.layout { measurable, constraints ->
						val extra = 32.dp.roundToPx()
						val full = constraints.maxWidth + extra
						val placeable = measurable.measure(constraints.copy(minWidth = full, maxWidth = full))
						layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
					}
					.megaSeasonOrnaments(calmStart = 150.dp)
			)
			Text(
				text = stringResource(R.string.feature_timetable_mega_more_title),
				style = MaterialTheme.typography.headlineMedium,
				fontWeight = FontWeight.Bold,
				modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 16.dp)
			)

			// Profil
			if (edge != null) Spacer(
				Modifier
					.fillMaxWidth()
					.height(if (user == null) 0.dp else with(density) { profileHeight.toDp() })
					.onPlaced { profileY = it.positionInParent().y.roundToInt() }
			)
			else user?.let { u ->
				ProfileCard(
					name = u.displayName.ifBlank { u.name },
					school = u.school.displayName,
					onClick = onUserListClick
				)
			}

			// Stundenpläne: eigener + Favoriten
			SectionLabel(stringResource(R.string.feature_timetable_mega_more_timetables))
			GlassGroup {
				MoreRow(
					icon = painterResource(CoreUiR.drawable.core_ui_personal),
					label = stringResource(R.string.feature_timetable_personal_timetable),
					onClick = { onElementClick(null, null) }
				)
				bookmarks.forEach { bookmark ->
					GroupDivider()
					MoreRow(
						icon = painterResource(elementIcon(bookmark.type)),
						label = viewModel.getBookmarkDisplayName(bookmark),
						onClick = { onElementClick(bookmark.id, bookmark.type) },
						trailing = {
							IconButton(onClick = { viewModel.showBookmarkDeleteDialog(bookmark) }) {
								Icon(
									painter = painterResource(R.drawable.feature_timetable_bookmark_remove),
									contentDescription = stringResource(R.string.feature_timetable_mega_more_remove_bookmark),
									tint = MaterialTheme.colorScheme.onSurfaceVariant
								)
							}
						}
					)
				}
				GroupDivider()
				MoreRow(
					icon = painterResource(R.drawable.feature_timetable_add),
					label = stringResource(R.string.feature_timetable_add_bookmark),
					onClick = { bookmarkPicker = true },
					showChevron = false
				)
			}

			// Schule: Klassen, Lehrer, Räume, Freie Räume als Kacheln
			SectionLabel(stringResource(R.string.feature_timetable_mega_more_school))
			val tiles = buildList<Tile> {
				add(Tile(painterResource(CoreUiR.drawable.core_ui_classes), stringResource(R.string.feature_timetable_classes)) { elementPicker = ElementType.CLASS })
				add(Tile(painterResource(CoreUiR.drawable.core_ui_teachers), stringResource(R.string.feature_timetable_teachers)) { elementPicker = ElementType.TEACHER })
				add(Tile(painterResource(CoreUiR.drawable.core_ui_rooms), stringResource(R.string.feature_timetable_rooms)) { elementPicker = ElementType.ROOM })
				schoolRoutes.forEach { route ->
					add(Tile(painterResource(route.icon), stringResource(route.label)) { onNavigate(route.route) })
				}
				// MEGA Untis: Wie spät kommen die Lehrkräfte im Schnitt?
				if (latenessEnabled) add(Tile(painterResource(R.drawable.feature_timetable_mega_lateness), stringResource(R.string.feature_timetable_mega_lateness_tile)) { latenessOverview = true })
				// MEGA Untis: Statistik – wer war wie oft nicht da?
				add(Tile(painterResource(R.drawable.feature_timetable_mega_statistics), stringResource(R.string.feature_timetable_mega_stats_tile)) { statistics = true })
			}
			tiles.chunked(2).forEach { row ->
				Row(
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					modifier = Modifier
						.fillMaxWidth()
						.padding(bottom = 12.dp)
				) {
					row.forEach { tile -> GlassTile(tile, Modifier.weight(1f)) }
					if (row.size == 1) Spacer(Modifier.weight(1f))
				}
			}

			// Weitere: Nachrichten, Einstellungen, … und „Fehler melden / Idee senden“
			SectionLabel(stringResource(R.string.feature_timetable_mega_more_other))
			GlassGroup {
				otherRoutes.forEach { route ->
					MoreRow(
						icon = painterResource(route.icon),
						label = stringResource(route.label),
						onClick = { onNavigate(route.route) }
					)
					GroupDivider()
				}
				MoreRow(
					icon = painterResource(R.drawable.feature_timetable_mega_feedback),
					label = stringResource(CoreUiR.string.core_ui_report_entry),
					onClick = { showReport = true }
				)
			}

			Spacer(Modifier.height(LocalMegaDesign.current.bottomBarSpace + 8.dp))
			Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
		}
		if (edge != null && scroll.value > 0) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = 44.dp))).scrollEdge(edge))
		if (edge != null) user?.let { u ->
			val stop = WindowInsets.statusBars.getTop(density) + with(density) { 6.dp.roundToPx() }
			Box(
				Modifier
					.offset { IntOffset(0, maxOf(profileY - scroll.value, stop)) }
					// auch auf der Karte lässt sich die Seite scrollen
					.scrollable(scroll, Orientation.Vertical, reverseDirection = true)
					.onSizeChanged { profileHeight = it.height }
					.padding(horizontal = 16.dp)
			) {
				ProfileCard(
					name = u.displayName.ifBlank { u.name },
					school = u.school.displayName,
					onClick = onUserListClick,
					backdrop = edge
				)
			}
		}
	}
	}

	if (showReport) com.sapuseven.untis.core.ui.report.ErrorReportDialog(afterCrash = false, onDismiss = { showReport = false })

	if (latenessOverview) {
		com.sapuseven.untis.feature.timetable.lateness.TeacherLatenessOverviewDialog(onDismiss = { latenessOverview = false })
	}

	AnimatedVisibility(
		visible = statistics,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		com.sapuseven.untis.feature.timetable.statistics.StatisticsScreen(onDismiss = { statistics = false })
	}

	AnimatedVisibility(
		visible = elementPicker != null,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ElementPickerDialogFullscreen(
			title = { Text(stringResource(R.string.feature_timetable_elementpicker_timetable_select)) },
			elements = elements,
			onDismiss = { elementPicker = null },
			onSelect = { onElementClick(it?.id, it?.type) },
			initialType = elementPicker
		)
	}

	AnimatedVisibility(
		visible = bookmarkPicker,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ElementPickerDialogFullscreen(
			title = { Text(stringResource(R.string.feature_timetable_add_bookmark)) },
			elements = elements,
			hideTypeSelectionPersonal = true,
			onDismiss = { bookmarkPicker = false },
			onSelect = { item -> item?.let { viewModel.onBookmarkAdd(it) } },
			initialType = ElementType.CLASS
		)
	}

	viewModel.bookmarkDeleteDialog?.let { bookmark ->
		MegaAlertDialog(
			text = { Text(stringResource(R.string.feature_timetable_delete_bookmark_dialog_message)) },
			onDismissRequest = { viewModel.dismissBookmarkDeleteDialog() },
			confirmButton = {
				MegaTextButton(onClick = { viewModel.onBookmarkRemove(bookmark) }) {
					Text(stringResource(R.string.feature_timetable_delete))
				}
			},
			dismissButton = {
				MegaTextButton(onClick = { viewModel.dismissBookmarkDeleteDialog() }) {
					Text(stringResource(R.string.feature_timetable_cancel))
				}
			}
		)
	}
}

private class Tile(val icon: Painter, val label: String, val onClick: () -> Unit)

private fun elementIcon(type: ElementType?): Int = when (type) {
	ElementType.CLASS -> CoreUiR.drawable.core_ui_classes
	ElementType.TEACHER -> CoreUiR.drawable.core_ui_teachers
	ElementType.SUBJECT -> CoreUiR.drawable.core_ui_subject
	ElementType.ROOM -> CoreUiR.drawable.core_ui_rooms
	else -> CoreUiR.drawable.core_ui_personal
}

@Composable
private fun ProfileCard(name: String, school: String, onClick: () -> Unit, backdrop: HazeState? = null) {
	val shape = RoundedCornerShape(28.dp)
	val interaction = remember { MutableInteractionSource() }
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.then(if (backdrop != null) Modifier.liquidTouch(shape, 1.03f) else Modifier.pressScale(interaction, 0.98f))
			.megaSeasonCap(28.dp)
			.then(if (backdrop != null) Modifier.liquidPanel(backdrop, 28.dp) else Modifier.glassCard(shape, selected = true, panel = true))
			.clickable(interaction, ripple(), onClick = onClick)
			.padding(16.dp)
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.size(52.dp)
				.clip(CircleShape)
				.background(MaterialTheme.colorScheme.primary)
		) {
			Text(
				text = initials(name),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				color = MaterialTheme.colorScheme.onPrimary
			)
		}
		Column(
			Modifier
				.weight(1f)
				.padding(horizontal = 16.dp)
		) {
			Text(
				text = name,
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis
			)
			Text(
				text = school,
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis
			)
		}
		Text(
			text = stringResource(R.string.feature_timetable_mega_more_profiles),
			style = MaterialTheme.typography.labelMedium,
			color = MaterialTheme.colorScheme.primary
		)
		Icon(
			Icons.AutoMirrored.Outlined.KeyboardArrowRight,
			contentDescription = null,
			tint = MaterialTheme.colorScheme.primary
		)
	}
}

private fun initials(name: String): String =
	name.split(' ', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

@Composable
private fun SectionLabel(text: String) {
	Text(
		text = text,
		style = MaterialTheme.typography.labelLarge,
		color = MaterialTheme.colorScheme.primary,
		modifier = Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp)
	)
}

@Composable
private fun GlassGroup(content: @Composable () -> Unit) {
	Column(
		Modifier
			.fillMaxWidth()
			.megaSeasonCap(24.dp)
			.glassCard(RoundedCornerShape(24.dp), panel = true)
	) {
		content()
	}
}

@Composable
private fun GroupDivider() {
	HorizontalDivider(
		color = MegaGlassDefaults.borderColor().copy(alpha = 0.25f),
		modifier = Modifier.padding(start = 64.dp)
	)
}

@Composable
private fun MoreRow(
	icon: Painter,
	label: String,
	onClick: () -> Unit,
	showChevron: Boolean = true,
	trailing: (@Composable () -> Unit)? = null,
) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 56.dp)
			.clickable(onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 6.dp)
	) {
		IconBadge(icon)
		Text(
			text = label,
			style = MaterialTheme.typography.bodyLarge,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier
				.weight(1f)
				.padding(horizontal = 16.dp)
		)
		when {
			trailing != null -> trailing()
			showChevron -> Icon(
				Icons.AutoMirrored.Outlined.KeyboardArrowRight,
				contentDescription = null,
				tint = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun IconBadge(icon: Painter) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(40.dp)
			.then(
				// Liquid Glass: kleine Glasperle
				if (LocalMegaDesign.current.liquidAll) Modifier.glassCard(CircleShape)
				else Modifier.clip(RoundedCornerShape(12.dp)).background(megaSoftFill(0.14f))
			)
	) {
		Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
	}
}

@Composable
private fun GlassTile(tile: Tile, modifier: Modifier = Modifier) {
	val interaction = remember { MutableInteractionSource() }
	Column(
		modifier = modifier
			.then(if (LocalMegaDesign.current.liquidAll) Modifier.liquidTouch(RoundedCornerShape(24.dp), 1.05f) else Modifier.pressScale(interaction))
			.glassCard(RoundedCornerShape(24.dp), panel = true)
			.clickable(interaction, ripple(), onClick = tile.onClick)
			.padding(16.dp)
	) {
		IconBadge(tile.icon)
		Text(
			text = tile.label,
			style = MaterialTheme.typography.titleSmall,
			fontWeight = FontWeight.SemiBold,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.padding(top = 12.dp)
		)
	}
}
