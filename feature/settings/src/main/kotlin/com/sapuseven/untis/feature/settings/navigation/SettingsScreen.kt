package com.sapuseven.untis.feature.settings.navigation

import com.sapuseven.untis.core.ui.mega.MegaDecorStyle
import com.sapuseven.untis.core.ui.mega.megaSeasonTopDecor
import com.sapuseven.untis.feature.settings.search.searchSettings
import com.sapuseven.untis.feature.settings.search.SettingsSearchEntry
import com.sapuseven.untis.feature.settings.search.SettingsHighlight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItem
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.functional.bottomInsets
import com.sapuseven.untis.feature.settings.R
import com.sapuseven.untis.feature.settings.SettingsCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
	onBackPressed: () -> Unit,
	onNavigate: (route: Any) -> Unit,
) {
	com.sapuseven.untis.core.ui.mega.MegaGlassPage {
	Scaffold(
		containerColor = com.sapuseven.untis.core.ui.mega.megaScreenColor(),
		contentColor = MaterialTheme.colorScheme.onBackground,
		topBar = {
			CenterAlignedTopAppBar(
				modifier = Modifier.megaSeasonTopDecor(MegaDecorStyle.ORNAMENTS),
				colors = com.sapuseven.untis.core.ui.mega.megaTopBarColors(androidx.compose.material3.TopAppBarDefaults.centerAlignedTopAppBarColors()),
				title = {
					Text(stringResource(id = R.string.feature_settings_activity_title_settings))
				},
				navigationIcon = {
					IconButton(onClick = onBackPressed) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(id = com.sapuseven.untis.core.ui.R.string.all_back)
						)
					}
				}
			)
		}
	) { innerPadding ->
		var query by rememberSaveable { mutableStateOf("") }
		val context = LocalContext.current
		val results = remember(query) { searchSettings(query) { context.getString(it) } }

		Column(
			modifier = Modifier
				.verticalScroll(rememberScrollState())
				.padding(innerPadding)
				.bottomInsets()
				.fillMaxSize()
		) {
			// MEGA Untis: Einstellungen durchsuchen
			OutlinedTextField(
				value = query,
				onValueChange = { query = it },
				singleLine = true,
				placeholder = { Text(stringResource(R.string.feature_settings_mega_search)) },
				leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
				trailingIcon = {
					if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
						Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.feature_settings_mega_search_clear))
					}
				},
				shape = RoundedCornerShape(28.dp),
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 16.dp, vertical = 8.dp)
			)

			if (query.isNotBlank()) {
				SearchResults(results) { entry ->
					SettingsHighlight.request(entry.title)
					onNavigate(entry.route())
				}
				return@Column
			}

			Spacer(modifier = Modifier.height(8.dp))

			SettingsCategory(
				key = SettingsRoute.General,
				title = { Text(stringResource(id = R.string.feature_settings_preferences_general)) },
				summary = { Text(stringResource(id = R.string.feature_settings_preferences_general_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.feature_settings_general),
						contentDescription = null
					)
				},
				onNavigate = onNavigate,
				isFirst = true
			)

			SettingsCategory(
				key = SettingsRoute.Styling,
				title = { Text(stringResource(id = R.string.feature_settings_preferences_styling)) },
				summary = { Text(stringResource(id = R.string.feature_settings_preferences_styling_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.settings_styling),
						contentDescription = null
					)
				},
				onNavigate = onNavigate
			)

			SettingsCategory(
				key = SettingsRoute.Timetable(),
				title = { Text(stringResource(id = R.string.feature_settings_preferences_timetable)) },
				summary = { Text(stringResource(id = R.string.feature_settings_preferences_timetable_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.settings_timetable),
						contentDescription = null
					)
				},
				onNavigate = onNavigate
			)

			SettingsCategory(
				key = SettingsRoute.Notifications,
				title = { Text(stringResource(id = R.string.feature_settings_preferences_notifications)) },
				summary = { Text(stringResource(id = R.string.feature_settings_preferences_notifications_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.settings_notifications),
						contentDescription = null
					)
				},
				onNavigate = onNavigate
			)

			SettingsCategory(
				key = SettingsRoute.Backup,
				title = { Text(stringResource(id = R.string.feature_settings_mega_backup)) },
				summary = { Text(stringResource(id = R.string.feature_settings_mega_backup_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.settings_backup),
						contentDescription = null
					)
				},
				onNavigate = onNavigate
			)

			SettingsCategory(
				key = SettingsRoute.Ai,
				title = { Text(stringResource(id = R.string.feature_settings_mega_ai)) },
				summary = { Text(stringResource(id = R.string.feature_settings_mega_ai_summary)) },
				icon = {
					Icon(
						imageVector = com.sapuseven.untis.core.ui.mega.MegaIcons.AiSparkle,
						contentDescription = null
					)
				},
				onNavigate = onNavigate
			)

			SettingsCategory(
				key = SettingsRoute.About,
				title = { Text(stringResource(id = R.string.feature_settings_preferences_info)) },
				summary = { Text(stringResource(id = R.string.feature_settings_preferences_info_summary)) },
				icon = {
					Icon(
						painter = painterResource(id = R.drawable.feature_settings_info),
						contentDescription = null
					)
				},
				onNavigate = onNavigate,
				isLast = true
			)
		}
	}
	}
}

/** Treffer der Suche: Name der Einstellung und wo sie zu finden ist */
@Composable
private fun SearchResults(results: List<SettingsSearchEntry>, onClick: (SettingsSearchEntry) -> Unit) {
	if (results.isEmpty()) {
		Text(
			stringResource(R.string.feature_settings_mega_search_empty),
			style = MaterialTheme.typography.bodyLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(24.dp)
		)
		return
	}
	results.forEach { entry ->
		ListItem(
			headlineContent = { Text(stringResource(entry.title)) },
			supportingContent = {
				Text(
					listOfNotNull(stringResource(entry.category), entry.group?.let { stringResource(it) })
						.joinToString(" › ")
				)
			},
			leadingContent = { Icon(Icons.Outlined.Search, contentDescription = null) },
			modifier = Modifier.clickable { onClick(entry) }
		)
	}
}

