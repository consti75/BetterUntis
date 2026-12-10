package com.sapuseven.untis.feature.settings.fragments

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.appicon.AppIcon
import kotlinx.coroutines.launch

/** Vorschau eines App-Symbols (rund, wie auf den meisten Startbildschirmen) */
@Composable
internal fun AppIconPreview(icon: AppIcon, size: Int = 56) {
	Box(
		modifier = Modifier
			.size(size.dp)
			.clip(CircleShape)
			.background(colorResource(icon.background))
	) {
		icon.backgroundDrawable?.let {
			Image(
				painter = painterResource(it),
				contentDescription = null,
				contentScale = androidx.compose.ui.layout.ContentScale.Crop,
				modifier = Modifier.matchParentSize()
			)
		}
		// Vordergrund ist 108x108 groß; sichtbar ist (wie beim echten Symbol) die Mitte
		Image(
			painter = painterResource(icon.foreground),
			contentDescription = null,
			modifier = Modifier
				.align(Alignment.Center)
				.size((size * 1.5f).dp)
		)
	}
}

@Composable
internal fun AppIconDialog(onDismiss: () -> Unit) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	var current by remember { mutableStateOf(AppIcon.current(context)) }
	var customMessage by remember { mutableStateOf<Int?>(null) }
	val appName = stringResource(R.string.app_name)

	val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
		if (uri != null) scope.launch {
			val ok = AppIcon.pinShortcutFromImage(context, uri, appName)
			customMessage = if (ok) R.string.core_ui_app_icon_custom_requested else R.string.core_ui_app_icon_custom_failed
		}
	}

	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.core_ui_app_icon_title)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
				LazyVerticalGrid(
					columns = GridCells.Adaptive(76.dp),
					verticalArrangement = Arrangement.spacedBy(8.dp),
					horizontalArrangement = Arrangement.spacedBy(4.dp),
					modifier = Modifier
						.fillMaxWidth()
						.heightIn(max = 320.dp)
				) {
					items(AppIcon.entries) { icon ->
						val selected = icon == current
						Column(
							horizontalAlignment = Alignment.CenterHorizontally,
							modifier = Modifier
								.clip(MaterialTheme.shapes.medium)
								.clickable {
									if (!selected) {
										AppIcon.apply(context, icon)
										current = icon
										Toast.makeText(context, R.string.core_ui_app_icon_changed, Toast.LENGTH_SHORT).show()
									}
								}
								.padding(4.dp)
						) {
							Box(
								modifier = Modifier
									.border(
										BorderStroke(3.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
										CircleShape
									)
									.padding(4.dp)
							) {
								AppIconPreview(icon)
							}
							Text(
								stringResource(icon.label),
								style = MaterialTheme.typography.labelSmall,
								textAlign = TextAlign.Center,
								maxLines = 2,
								modifier = Modifier.padding(top = 4.dp)
							)
						}
					}
				}

				Text(
					stringResource(R.string.core_ui_app_icon_hint),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)

				HorizontalDivider()

				OutlinedButton(
					onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
					modifier = Modifier.fillMaxWidth()
				) {
					Text(stringResource(R.string.core_ui_app_icon_custom))
				}
				Text(
					stringResource(R.string.core_ui_app_icon_custom_desc),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)

				customMessage?.let { message ->
					Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
					TextButton(onClick = {
						context.startActivity(
							Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
								.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
						)
					}) {
						Text(stringResource(R.string.core_ui_app_icon_open_app_info))
					}
				}
			}
		},
		confirmButton = {
			TextButton(onClick = onDismiss) { Text(stringResource(R.string.core_ui_app_icon_close)) }
		}
	)
}
