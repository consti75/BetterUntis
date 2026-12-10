package com.sapuseven.untis.feature.timetable.drawer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import com.sapuseven.untis.core.domain.navigation.FeatureRouteGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationEnter
import com.sapuseven.untis.core.ui.animation.fullscreenDialogAnimationExit
import com.sapuseven.untis.core.ui.dialogs.ElementPickerDialogFullscreen
import com.sapuseven.untis.feature.timetable.R
import kotlinx.coroutines.launch

@Composable
fun TimetableDrawer(
	viewModel: TimetableDrawerViewModel = hiltViewModel(),
	navRoutes: List<NavItemNavigation> = emptyList(),
	drawerState: DrawerState = rememberDrawerState(initialValue = DrawerValue.Closed),
	personalTimetableSelected: Boolean = false,
	displayedElement: Element? = null,
	/** Im neuen Design ersetzt die „Mehr“-Seite die Seitenleiste */
	enabled: Boolean = true,
	onNavigate: (Any) -> Unit,
	onElementPicked: (Element?) -> Unit,
	content: @Composable () -> Unit
) {
	val scope = rememberCoroutineScope()
	val drawerScrollState = rememberScrollState()

	var showElementPicker by remember {
		mutableStateOf<ElementType?>(
			null
		)
	}

	var bookmarksElementPicker by remember {
		mutableStateOf<ElementType?>(
			null
		)
	}

	val elements by viewModel.elements.collectAsStateWithLifecycle()

	/*val shortcutLauncher =
		rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { activityResult ->
			val periodElement: PeriodElement? = activityResult.data?.let { intent ->
				Json.decodeFromString(
					PeriodElement.serializer(),
					intent.getStringExtra(MainActivity.EXTRA_STRING_PERIOD_ELEMENT) ?: ""
				)
			}

			periodElement?.let {
				//onShowTimetable(it to state.timetableDatabaseInterface.getLongName(it))
			}
		}*/

	BackHandler(enabled = drawerState.isOpen) {
		scope.launch {
			drawerState.close()
		}
	}

	ModalNavigationDrawer(
		gesturesEnabled = enabled && viewModel.enableDrawerGestures,
		drawerState = drawerState,
		drawerContent = {
			ModalDrawerSheet(
				modifier = Modifier
					.width(320.dp) // default: 360.dp
					.fillMaxHeight()
					.verticalScroll(drawerScrollState)
			) {
				Spacer(modifier = Modifier.height(24.dp))

				DrawerText(stringResource(id = R.string.feature_timetable_favourites))

				NavigationDrawerItem(
					icon = {
						Icon(
							painterResource(id = com.sapuseven.untis.core.ui.R.drawable.core_ui_personal),
							contentDescription = null
						)
					},
					label = { Text(stringResource(id = R.string.feature_timetable_personal_timetable)) },
					selected = personalTimetableSelected,
					onClick = {
						scope.launch {
							drawerState.close()
							onElementPicked(null)
						}
					},
					modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
				)

				val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
				val isBookmarkSelected = bookmarks.any { bookmark ->
					displayedElement?.equals(bookmark) == true
				}
				bookmarks.forEach { bookmark ->
					NavigationDrawerItem(
						icon = {
							Icon(
								painter = painterResource(
									id = when (bookmark.type) {
										ElementType.CLASS -> com.sapuseven.untis.core.ui.R.drawable.core_ui_classes
										ElementType.TEACHER -> com.sapuseven.untis.core.ui.R.drawable.core_ui_teachers
										ElementType.SUBJECT -> com.sapuseven.untis.core.ui.R.drawable.core_ui_subject
										ElementType.ROOM -> com.sapuseven.untis.core.ui.R.drawable.core_ui_rooms
										else -> com.sapuseven.untis.core.ui.R.drawable.core_ui_personal
									}
								),
								contentDescription = null
							)
						},
						badge = {
							IconButton(
								onClick = { viewModel.showBookmarkDeleteDialog(bookmark) }
							) {
								Icon(
									painter = painterResource(id = R.drawable.feature_timetable_bookmark_remove),
									contentDescription = "Remove Bookmark"
								) //TODO: Extract String resource
							}
						},
						label = { Text(text = viewModel.getBookmarkDisplayName(bookmark)) },
						selected = !personalTimetableSelected && displayedElement?.equals(bookmark) == true,
						onClick = {
							scope.launch {
								scope.launch { drawerState.close() }
								onElementPicked(bookmark)
							}
						},
						modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
					)
				}

				NavigationDrawerItem(
					icon = {
						Icon(
							painterResource(id = R.drawable.feature_timetable_add),
							contentDescription = null
						)
					},
					label = { Text(stringResource(id = R.string.feature_timetable_add_bookmark)) },
					selected = false,
					onClick = {
						bookmarksElementPicker = ElementType.CLASS
					},
					modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
				)

				val onNavigationClick: (NavItemNavigation) -> Unit = { item ->
					scope.launch { drawerState.close() }
					onNavigate(item.route)
				}

				// Prüfungen, Hausaufgaben, Fehlzeiten, Nachrichten – gleich unter den Favoriten
				DrawerDivider()
				navRoutes.filter { it.group == FeatureRouteGroup.MAIN }.forEach { item ->
					NavigationDrawerItem(
						icon = { Icon(item.icon, contentDescription = null) },
						label = { Text(item.label) },
						selected = false,
						onClick = { onNavigationClick(item) },
						modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
					)
				}

				// Klassen, Lehrer, Räume und Freie Räume in einem aufklappbaren Punkt
				DrawerDivider()
				SchoolSection(
					extraItems = navRoutes.filter { it.group == FeatureRouteGroup.SCHOOL },
					disableTypeSelection = displayedElement == null || isBookmarkSelected || personalTimetableSelected,
					displayedElement = displayedElement,
					onElementTypeClick = {
						scope.launch { drawerState.close() }
						showElementPicker = it
					},
					onNavigationClick = onNavigationClick
				)

				// Einstellungen ganz unten
				val bottom = navRoutes.filter { it.group == FeatureRouteGroup.BOTTOM }
				if (bottom.isNotEmpty()) {
					DrawerDivider()
					bottom.forEach { item ->
						NavigationDrawerItem(
							icon = { Icon(item.icon, contentDescription = null) },
							label = { Text(item.label) },
							selected = false,
							onClick = { onNavigationClick(item) },
							modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
						)
					}
				}
				Spacer(modifier = Modifier.height(16.dp))
			}
		},
		content = content
	)

	AnimatedVisibility(
		visible = showElementPicker != null,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ElementPickerDialogFullscreen(
			title = { Text(stringResource(R.string.feature_timetable_elementpicker_timetable_select)) },
			elements = elements,
			onDismiss = { showElementPicker = null },
			onSelect = onElementPicked,
			initialType = showElementPicker
		)
	}

	AnimatedVisibility(
		visible = bookmarksElementPicker != null,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ElementPickerDialogFullscreen(
			title = { Text(stringResource(R.string.feature_timetable_add_bookmark)) },
			elements = elements,
			hideTypeSelectionPersonal = true,
			onDismiss = { bookmarksElementPicker = null },
			onSelect = { item ->
				item?.let {
					viewModel.onBookmarkAdd(it)
				}
			},
			initialType = bookmarksElementPicker
		)
	}

	viewModel.bookmarkDeleteDialog?.let { bookmark ->
		AlertDialog(
			text = { Text(stringResource(id = R.string.feature_timetable_delete_bookmark_dialog_message)) },
			onDismissRequest = { viewModel.dismissBookmarkDeleteDialog() },
			confirmButton = {
				TextButton(
					onClick = {
						viewModel.onBookmarkRemove(bookmark)
					}) {
					Text(stringResource(id = R.string.feature_timetable_delete))
				}
			},
			dismissButton = {
				TextButton(
					onClick = { viewModel.dismissBookmarkDeleteDialog() }) {
					Text(stringResource(id = R.string.feature_timetable_cancel))
				}
			}
		)
	}
}

/**
 * Aufklappbarer Punkt „Klassen, Lehrer & Räume“ (MEGA Untis): darin die Stundenpläne der Schule
 * und die Suche nach freien Räumen. Klappt von selbst auf, wenn gerade so ein Stundenplan offen ist.
 */
@Composable
fun SchoolSection(
	extraItems: List<NavItemNavigation> = emptyList(),
	disableTypeSelection: Boolean = false,
	displayedElement: Element? = null,
	onElementTypeClick: (ElementType) -> Unit,
	onNavigationClick: (item: NavItemNavigation) -> Unit,
) {
	val navItemsElementTypes = listOf(
		NavItemTimetable(
			icon = painterResource(id = com.sapuseven.untis.core.ui.R.drawable.core_ui_classes),
			label = stringResource(id = R.string.feature_timetable_classes),
			elementType = ElementType.CLASS
		),
		NavItemTimetable(
			icon = painterResource(id = com.sapuseven.untis.core.ui.R.drawable.core_ui_teachers),
			label = stringResource(id = R.string.feature_timetable_teachers),
			elementType = ElementType.TEACHER
		),
		NavItemTimetable(
			icon = painterResource(id = com.sapuseven.untis.core.ui.R.drawable.core_ui_rooms),
			label = stringResource(id = R.string.feature_timetable_rooms),
			elementType = ElementType.ROOM
		),
	)
	val showingSchoolTimetable = !disableTypeSelection && navItemsElementTypes.any { it.elementType == displayedElement?.type }
	var expanded by rememberSaveable { mutableStateOf(showingSchoolTimetable) }
	val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "schoolArrow")

	NavigationDrawerItem(
		icon = { Icon(painterResource(R.drawable.feature_timetable_school), contentDescription = null) },
		label = { Text(stringResource(R.string.feature_timetable_mega_school_section)) },
		badge = {
			Icon(
				painterResource(R.drawable.feature_timetable_expand),
				contentDescription = null,
				modifier = Modifier.rotate(rotation)
			)
		},
		selected = !expanded && showingSchoolTimetable,
		onClick = { expanded = !expanded },
		modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
	)

	AnimatedVisibility(
		visible = expanded,
		enter = expandVertically() + fadeIn(),
		exit = shrinkVertically() + fadeOut()
	) {
		Column(Modifier.padding(start = 16.dp)) {
			navItemsElementTypes.forEach { item ->
				NavigationDrawerItem(
					icon = { Icon(item.icon, contentDescription = null) },
					label = { Text(item.label) },
					selected = !disableTypeSelection && item.elementType == displayedElement?.type,
					onClick = { onElementTypeClick(item.elementType) },
					modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
				)
			}
			extraItems.forEach { item ->
				NavigationDrawerItem(
					icon = { Icon(item.icon, contentDescription = null) },
					label = { Text(item.label) },
					selected = false,
					onClick = { onNavigationClick(item) },
					modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
				)
			}
		}
	}
}

@Composable
fun DrawerDivider() {
	HorizontalDivider(
		color = MaterialTheme.colorScheme.outline,
		modifier = Modifier.padding(vertical = 8.dp)
	)
}

@Composable
fun DrawerText(text: String) {
	Text(
		text = text,
		style = MaterialTheme.typography.labelMedium,
		modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp)
	)
}

@Preview
@Composable
fun NavigationDrawerItemWithBadgePreview() {
	NavigationDrawerItem(
		icon = { Icon(painterResource(com.sapuseven.untis.core.ui.R.drawable.core_ui_classes), contentDescription = null) },
		badge = {
			IconButton(
				onClick = { }
			) {
				Icon(
					painter = painterResource(id = R.drawable.feature_timetable_bookmark_remove),
					contentDescription = "Remove Bookmark"
				) //TODO: Extract String resource
			}
		},
		label = { Text(text = "Drawer item") },
		selected = true,
		onClick = {},
		modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
	)
}

open class NavItem(
	open val icon: Painter,
	open val label: String
)

data class NavItemTimetable(
	override val icon: Painter,
	override val label: String,
	val elementType: ElementType
) : NavItem(icon, label)

data class NavItemNavigation(
	override val icon: Painter,
	override val label: String,
	val route: Any,
	val group: FeatureRouteGroup = FeatureRouteGroup.MAIN,
) : NavItem(icon, label)
