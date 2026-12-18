package com.sapuseven.untis.feature.infocenter.pages

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ai.AiEntryPoint
import com.sapuseven.untis.core.ai.TeamsChannels
import com.sapuseven.untis.core.ai.TeamsInfo
import com.sapuseven.untis.core.ui.mega.MegaIcons
import com.sapuseven.untis.feature.infocenter.R
import dagger.hilt.android.EntryPointAccessors

/**
 * MEGA Untis: kleiner Teams-Knopf an einer Hausaufgabe (wann er erscheint, stellt man je Fach ein).
 * Öffnet den hinterlegten Kanal des Fachs oder sonst die Teams-App.
 */
@Composable
internal fun TeamsChip(subject: String?, texts: List<String>, modifier: Modifier = Modifier) {
	val context = LocalContext.current
	var info by remember { mutableStateOf<TeamsInfo?>(null) }
	LaunchedEffect(subject, texts) {
		val lookup = EntryPointAccessors.fromApplication(context.applicationContext, AiEntryPoint::class.java).teamsLookup()
		info = runCatching { lookup.lookup(subject, texts) }.getOrNull()
	}
	val current = info ?: return
	Surface(
		onClick = {
			val ok = current.channel?.let { TeamsChannels.open(context, it) } ?: TeamsChannels.openApp(context)
			if (!ok) Toast.makeText(context, R.string.feature_infocenter_mega_teams_missing, Toast.LENGTH_LONG).show()
		},
		shape = CircleShape,
		color = MaterialTheme.colorScheme.surfaceContainerHigh,
		contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = modifier.padding(top = 6.dp)
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
		) {
			Icon(MegaIcons.Group, contentDescription = null, modifier = Modifier.size(14.dp))
			Spacer(Modifier.width(5.dp))
			Text(
				stringResource(
					if (current.channel != null) R.string.feature_infocenter_mega_teams_open_channel
					else R.string.feature_infocenter_mega_teams_open
				),
				style = MaterialTheme.typography.labelSmall
			)
		}
	}
}
