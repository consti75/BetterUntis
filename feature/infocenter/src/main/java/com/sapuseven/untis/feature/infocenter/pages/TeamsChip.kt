package com.sapuseven.untis.feature.infocenter.pages

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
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
 * MEGA Untis: Teams-Knopf an einer Hausaufgabe, wenn ihr Text auf Teams verweist (lokale KI).
 * Öffnet den hinterlegten Kanal des Fachs oder sonst die Teams-App.
 */
@Composable
internal fun TeamsChip(subject: String?, texts: List<String>, modifier: Modifier = Modifier) {
	val context = LocalContext.current
	var info by remember { mutableStateOf<TeamsInfo?>(null) }
	LaunchedEffect(subject, texts) {
		val lookup = EntryPointAccessors.fromApplication(context.applicationContext, AiEntryPoint::class.java).teamsLookup()
		info = runCatching { lookup.lookup(subject, texts) }.getOrNull()?.takeIf { it.hint != null }
	}
	val current = info ?: return
	AssistChip(
		onClick = {
			val ok = current.channel?.let { TeamsChannels.open(context, it) } ?: TeamsChannels.openApp(context)
			if (!ok) Toast.makeText(context, R.string.feature_infocenter_mega_teams_missing, Toast.LENGTH_LONG).show()
		},
		label = {
			Text(
				stringResource(
					if (current.channel != null) R.string.feature_infocenter_mega_teams_open_channel
					else R.string.feature_infocenter_mega_teams_open
				)
			)
		},
		leadingIcon = { Icon(MegaIcons.Group, contentDescription = null, modifier = Modifier.size(18.dp)) },
		modifier = modifier.padding(top = 4.dp)
	)
}
