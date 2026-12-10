package com.sapuseven.untis.feature.timetable.user

import com.sapuseven.untis.core.ui.mega.pressScale
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.ui.functional.None
import com.sapuseven.untis.core.ui.functional.insetsPaddingValues
import com.sapuseven.untis.feature.timetable.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserListDialogContent(
	viewModel: UserListViewModel = hiltViewModel(),
	onBackClick: () -> Unit,
	onUserEdit: (userId: Long?) -> Unit,
	onUserDelete: (userId: Long) -> Unit,
) {
	val uiState by viewModel.uiState.collectAsStateWithLifecycle()

	// Neues Design: Profile als Glas-Karten
	if (LocalMegaDesign.current.enabled) {
		MegaUserList(uiState, onBackClick, onUserEdit, onUserDelete)
		return
	}

	Scaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(id = R.string.feature_timetable_user_list)) },
				navigationIcon = {
					IconButton(onClick = onBackClick) {
						Icon(
							imageVector = Icons.Outlined.Close,
							contentDescription = stringResource(id = R.string.feature_timetable_close)
						)
					}
				}
			)
		},
		contentWindowInsets = WindowInsets.None
	) { innerPadding ->
		LazyColumn(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize(),
			contentPadding = insetsPaddingValues()
		) {
			item {
				ListItem(
					headlineContent = { Text(stringResource(R.string.feature_timetable_user_edit_hint)) },
					leadingContent = {
						Icon(
							imageVector = Icons.Outlined.Info,
							contentDescription = null
						)
					}
				)

				HorizontalDivider(
					Modifier,
					DividerDefaults.Thickness,
					color = MaterialTheme.colorScheme.outline
				)
			}

			items(uiState.users, key = { it.id }) { user ->
				ListItem(
					headlineContent = { Text(user.displayName) },
					supportingContent = { Text(user.school.displayName) },
					leadingContent = {
						Icon(
							imageVector = Icons.Outlined.Person,
							contentDescription = null
						)
					},
					trailingContent = {
						IconButton(onClick = {
							onUserDelete(user.id)
						}) {
							Icon(
								imageVector = Icons.Outlined.Delete,
								contentDescription = stringResource(id = R.string.feature_timetable_delete)
							)
						}
					},
					modifier = Modifier
						.animateItem()
						.clickable {
							onUserEdit(user.id)
						}
				)
			}

			item(key = 0) {
				ListItem(
					headlineContent = { Text(stringResource(id = R.string.feature_timetable_user_add)) },
					leadingContent = {
						Icon(
							imageVector = Icons.Outlined.Add,
							contentDescription = null
						)
					},
					modifier = Modifier
						.animateItem()
						.clickable {
							onUserEdit(null)
						}
				)
			}
		}
	}
}

/** „Profile bearbeiten“ im neuen Design: jedes Profil als Glas-Karte (MEGA Untis) */
@Composable
private fun MegaUserList(
	uiState: UserListUiState,
	onBackClick: () -> Unit,
	onUserEdit: (userId: Long?) -> Unit,
	onUserDelete: (userId: Long) -> Unit,
) {
	LazyColumn(
		modifier = Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background),
		contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		item {
			Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
				Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
					val interaction = remember { MutableInteractionSource() }
					Box(
						contentAlignment = Alignment.Center,
						modifier = Modifier
							.size(44.dp)
							.pressScale(interaction)
							.glassCard(CircleShape)
							.clickable(interaction, ripple(), onClick = onBackClick)
					) {
						Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.feature_timetable_close))
					}
				}
				Text(
					text = stringResource(R.string.feature_timetable_user_list),
					style = MaterialTheme.typography.headlineMedium,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp)
				)
				Text(
					text = stringResource(R.string.feature_timetable_user_edit_hint),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
				)
			}
		}

		items(uiState.users, key = { it.id }) { user ->
			val active = user.id == uiState.activeUserId
			val interaction = remember { MutableInteractionSource() }
			val shape = RoundedCornerShape(24.dp)
			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.animateItem()
					.fillMaxWidth()
					.pressScale(interaction, 0.97f)
					.glassCard(shape, selected = active)
					.clickable(interaction, ripple()) { onUserEdit(user.id) }
					.padding(14.dp)
			) {
				val name = user.displayName.ifBlank { user.name }
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.size(48.dp)
						.background(
							if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
							CircleShape
						)
				) {
					Text(
						text = initialsOf(name),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
					)
				}
				Column(
					Modifier
						.weight(1f)
						.padding(horizontal = 14.dp)
				) {
					Text(
						name,
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
					Text(
						user.school.displayName,
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
					if (active) Text(
						stringResource(R.string.feature_timetable_mega_profile_active),
						style = MaterialTheme.typography.labelSmall,
						fontWeight = FontWeight.Bold,
						color = MaterialTheme.colorScheme.primary,
						modifier = Modifier.padding(top = 2.dp)
					)
				}
				IconButton(onClick = { onUserDelete(user.id) }) {
					Icon(
						imageVector = Icons.Outlined.Delete,
						contentDescription = stringResource(id = R.string.feature_timetable_delete),
						tint = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
		}

		item(key = 0) {
			val interaction = remember { MutableInteractionSource() }
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.Center,
				modifier = Modifier
					.animateItem()
					.fillMaxWidth()
					.pressScale(interaction, 0.97f)
					.glassCard(RoundedCornerShape(24.dp))
					.clickable(interaction, ripple()) { onUserEdit(null) }
					.padding(vertical = 16.dp)
			) {
				Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
				Text(
					stringResource(id = R.string.feature_timetable_user_add),
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold,
					color = MaterialTheme.colorScheme.primary,
					modifier = Modifier.padding(start = 8.dp)
				)
			}
		}
	}
}

private fun initialsOf(name: String): String =
	name.split(' ', '-').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

