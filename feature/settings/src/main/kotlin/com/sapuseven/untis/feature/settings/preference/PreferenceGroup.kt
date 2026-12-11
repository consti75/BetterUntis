package com.sapuseven.untis.feature.settings.preference

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sapuseven.compose.protostore.ui.utils.LocalListItemColors
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaGlassEverywhere

/**
 * MEGA Untis: Gruppe von Einstellungen als abgerundete Karte mit Überschrift darüber
 * (ersetzt `PreferenceGroup` der Bibliothek, gleiche Parameter).
 *
 * Mit „Glas-Optik überall“ ist die Karte aus Glas, sonst eine leicht abgesetzte Fläche – so sieht
 * man auf einen Blick, welche Einstellungen zusammengehören.
 */
@Composable
fun PreferenceGroup(
	title: String,
	modifier: Modifier = Modifier,
	children: @Composable () -> Unit,
) {
	val shape = RoundedCornerShape(24.dp)
	Column(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp)
			.padding(top = 16.dp, bottom = 4.dp)
	) {
		if (title.isNotBlank()) Text(
			title,
			style = MaterialTheme.typography.labelLarge,
			fontWeight = FontWeight.SemiBold,
			color = MaterialTheme.colorScheme.primary,
			modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
		)
		Column(
			Modifier
				.fillMaxWidth()
				.then(
					if (megaGlassEverywhere()) Modifier.glassCard(shape, panel = true)
					else Modifier.background(MaterialTheme.colorScheme.surfaceContainer, shape)
				)
				.clip(shape)
				.padding(vertical = 4.dp)
		) {
			// Einträge durchsichtig, damit die Karte durchscheint
			CompositionLocalProvider(
				LocalListItemColors provides ListItemDefaults.colors(containerColor = Color.Transparent)
			) {
				children()
			}
		}
	}
}
