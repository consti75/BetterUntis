package com.sapuseven.untis.glance

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.user.User
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Profil für ein neues Widget wählen (MEGA Untis). Gibt es nur ein Profil, wird es ohne Nachfrage genommen.
 */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {
	@Inject
	lateinit var userRepository: UserRepository

	private val appWidgetId by lazy {
		intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
			?: AppWidgetManager.INVALID_APPWIDGET_ID
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		// Abbrechen = kein Widget anlegen
		setResult(RESULT_CANCELED, resultIntent())
		if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
			finish()
			return
		}

		val users = runCatching { userRepository.getAllUsers() }.getOrDefault(emptyList())
		if (users.size <= 1) {
			choose(users.firstOrNull())
			return
		}

		setContent {
			val context = LocalContext.current
			val dark = isSystemInDarkTheme()
			val colors = when {
				Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
				dark -> darkColorScheme()
				else -> lightColorScheme()
			}
			MaterialTheme(colorScheme = colors) {
				Surface(modifier = Modifier.fillMaxSize()) {
					Column(Modifier.systemBarsPadding()) {
						Text(
							stringResource(R.string.feature_glance_config_title),
							style = MaterialTheme.typography.titleLarge,
							modifier = Modifier.padding(24.dp)
						)
						ListItem(
							headlineContent = { Text(stringResource(R.string.feature_glance_config_active)) },
							modifier = Modifier.clickable { choose(null) }
						)
						users.forEach { user ->
							ListItem(
								headlineContent = { Text(user.displayName.ifBlank { user.name }) },
								supportingContent = { Text(user.school.displayName) },
								modifier = Modifier.clickable { choose(user) }
							)
						}
					}
				}
			}
		}
	}

	private fun choose(user: User?) {
		lifecycleScope.launch {
			runCatching {
				val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
				if (user != null) MegaWidgets.setUserId(this@WidgetConfigActivity, glanceId, user.id)
				MegaWidgets.entryPoint(this@WidgetConfigActivity).widgetController().refresh()
				MegaWidgets.updateAll(this@WidgetConfigActivity)
			}
			setResult(RESULT_OK, resultIntent())
			finish()
		}
	}

	private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}
