package com.sapuseven.untis.feature.timetable.details

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ai.AiEntryPoint
import com.sapuseven.untis.core.ai.TeamsChannels
import com.sapuseven.untis.core.ai.TeamsInfo
import com.sapuseven.untis.core.ui.mega.MegaIcons
import com.sapuseven.untis.feature.timetable.R
import dagger.hilt.android.EntryPointAccessors

/**
 * MEGA Untis: Teams-Knopf in den Stunden-Details. Erscheint, wenn ein Infotext auf Teams verweist
 * (lokale KI) oder für das Fach ein Teams-Kanal hinterlegt ist.
 */
@Composable
internal fun TeamsCard(subject: String?, texts: List<String>) {
	val context = LocalContext.current
	var info by remember { mutableStateOf<TeamsInfo?>(null) }
	LaunchedEffect(subject, texts) {
		val lookup = EntryPointAccessors.fromApplication(context.applicationContext, AiEntryPoint::class.java).teamsLookup()
		info = runCatching { lookup.lookup(subject, texts) }.getOrNull()
	}

	AnimatedVisibility(visible = info != null, enter = fadeIn() + expandVertically()) {
		val current = info ?: return@AnimatedVisibility
		SectionCard(
			icon = rememberVectorPainter(MegaIcons.Group),
			title = stringResource(
				if (current.hint != null) R.string.feature_timetable_mega_teams_hint else R.string.feature_timetable_mega_teams
			),
		) {
			current.hint?.let { hint ->
				Text(
					"„${hint.sentence}“",
					style = MaterialTheme.typography.bodyMedium,
					fontStyle = FontStyle.Italic,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(bottom = 10.dp)
				)
			}
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
				FilledTonalButton(onClick = {
					val ok = current.channel?.let { TeamsChannels.open(context, it) } ?: TeamsChannels.openApp(context)
					if (!ok) Toast.makeText(context, R.string.feature_timetable_mega_teams_missing, Toast.LENGTH_LONG).show()
				}) {
					Icon(MegaIcons.Group, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
					Text(
						stringResource(
							if (current.channel != null) R.string.feature_timetable_mega_teams_open_channel
							else R.string.feature_timetable_mega_teams_open
						)
					)
				}
			}
			if (current.channel == null) {
				Text(
					stringResource(R.string.feature_timetable_mega_teams_channel_tip),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 8.dp)
				)
			}
		}
	}
}
