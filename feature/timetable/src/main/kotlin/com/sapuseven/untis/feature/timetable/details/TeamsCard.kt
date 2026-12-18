package com.sapuseven.untis.feature.timetable.details

import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ai.AiEntryPoint
import com.sapuseven.untis.core.ai.TeamsChannels
import com.sapuseven.untis.core.ai.TeamsPlacement
import com.sapuseven.untis.core.ui.mega.MegaIcons
import com.sapuseven.untis.feature.timetable.R
import dagger.hilt.android.EntryPointAccessors

/**
 * MEGA Untis: Wo erscheint der Teams-Knopf in den Stunden-Details? Wann er überhaupt erscheint,
 * stellt man je Fach in den KI-Einstellungen ein (nie / nur wenn ein Hinweis erkannt wurde / immer).
 * Während neue Texte geprüft werden, bleibt das alte Ergebnis stehen (kein Flackern).
 */
@Composable
internal fun rememberTeamsPlacement(subject: String?, texts: Map<String, String>): TeamsPlacement? {
	val context = LocalContext.current
	var placement by remember(subject) { mutableStateOf<TeamsPlacement?>(null) }
	LaunchedEffect(subject, texts) {
		val lookup = EntryPointAccessors.fromApplication(context.applicationContext, AiEntryPoint::class.java).teamsLookup()
		placement = runCatching { lookup.place(subject, texts) }.getOrNull()
	}
	return placement
}

/** Kleiner, dezenter Teams-Knopf – sitzt direkt in der Karte, in der Teams erwähnt wird */
@Composable
internal fun TeamsPill(channel: String?, modifier: Modifier = Modifier) {
	val context = LocalContext.current
	Surface(
		onClick = {
			val ok = channel?.let { TeamsChannels.open(context, it) } ?: TeamsChannels.openApp(context)
			if (!ok) Toast.makeText(context, R.string.feature_timetable_mega_teams_missing, Toast.LENGTH_LONG).show()
		},
		shape = CircleShape,
		color = MaterialTheme.colorScheme.secondaryContainer,
		contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
		modifier = modifier,
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
		) {
			Icon(MegaIcons.Group, contentDescription = null, modifier = Modifier.size(16.dp))
			Spacer(Modifier.width(6.dp))
			Text(
				stringResource(
					if (channel != null) R.string.feature_timetable_mega_teams_open_channel
					else R.string.feature_timetable_mega_teams_open
				),
				style = MaterialTheme.typography.labelMedium
			)
		}
	}
}
