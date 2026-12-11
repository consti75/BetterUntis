package com.sapuseven.untis.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.sapuseven.untis.core.ui.mega.glassCard
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
fun <T : Any> SettingsCategory(
	key: T,
	title: (@Composable () -> Unit),
	summary: (@Composable () -> Unit),
	icon: (@Composable () -> Unit) = {},
	isFirst: Boolean = false,
	isLast: Boolean = false,
	onNavigate: (T) -> Unit,
) {
	val headlineTextStyle = MaterialTheme.typography.titleLarge
	val supportingTextStyle = MaterialTheme.typography.bodyMedium

	val innerRadius = 4.dp
	val outerRadius = 24.dp

	val shape = RoundedCornerShape(
		if (isFirst) outerRadius else innerRadius,
		if (isFirst) outerRadius else innerRadius,
		if (isLast) outerRadius else innerRadius,
		if (isLast) outerRadius else innerRadius
	)
	// MEGA Untis: mit „Glas-Optik überall“ getönte Glasfläche mit feinem Rand
	val glass = com.sapuseven.untis.core.ui.mega.megaGlassEverywhere()
	Surface(
		modifier = Modifier
			.padding(horizontal = 16.dp, vertical = 1.dp)
			.then(if (glass) Modifier.glassCard(shape, panel = true) else Modifier.clip(shape)),
		color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surface,
		contentColor = MaterialTheme.colorScheme.onSurface,
		tonalElevation = if (glass) 0.dp else 3.dp
	) {
		ListItem(
			headlineContent = {
				CompositionLocalProvider(
					LocalTextStyle provides LocalTextStyle.current.merge(headlineTextStyle),
					content = title
				)
			},
			supportingContent = {
				CompositionLocalProvider(
					LocalTextStyle provides LocalTextStyle.current.merge(supportingTextStyle),
					content = summary
				)
			},
			leadingContent = icon,
			modifier = Modifier
				.clickable {
					onNavigate(key)
				}
				.padding(horizontal = 8.dp, vertical = 4.dp)
		)
	}
}
