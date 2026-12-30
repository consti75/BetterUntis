package com.sapuseven.untis.core.ui.ai

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog
import com.sapuseven.untis.core.ui.mega.MegaIcons

/**
 * MEGA Untis: einmaliger Hinweis auf die KI-Funktionen. Nach „Nein danke“ kommt er nie wieder;
 * man findet alles weiterhin unter Einstellungen → KI.
 */
@Composable
fun AiHintDialog(onEnable: () -> Unit, onDecline: () -> Unit) {
	MegaAlertDialog(
		onDismissRequest = {},
		icon = { AiSparkleIcon() },
		title = { Text(stringResource(R.string.core_ui_ai_hint_title)) },
		text = {
			Column {
				Text(stringResource(R.string.core_ui_ai_hint_text))
				Text(
					stringResource(R.string.core_ui_ai_hint_later),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 12.dp)
				)
			}
		},
		confirmButton = { MegaTextButton(onClick = onEnable) { Text(stringResource(R.string.core_ui_ai_hint_enable)) } },
		dismissButton = { MegaTextButton(onClick = onDecline) { Text(stringResource(R.string.core_ui_ai_hint_decline)) } },
	)
}

/** KI-Symbol mit Farbverlauf */
@Composable
fun AiSparkleIcon(modifier: Modifier = Modifier) {
	Icon(
		MegaIcons.AiSparkle,
		contentDescription = null,
		modifier = modifier
			.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
			.drawWithCache {
				onDrawWithContent {
					drawContent()
					drawRect(MegaIcons.AiBrush, blendMode = BlendMode.SrcAtop)
				}
			}
	)
}
