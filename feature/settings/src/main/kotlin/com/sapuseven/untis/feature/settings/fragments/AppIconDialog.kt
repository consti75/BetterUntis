package com.sapuseven.untis.feature.settings.fragments

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.appicon.AppIcon
import kotlinx.coroutines.launch

/** Vorschau eines App-Symbols (rund, wie auf den meisten Startbildschirmen) */
@Composable
internal fun AppIconPreview(icon: AppIcon, size: Int = 56, shape: Shape = CircleShape) {
	Box(
		modifier = Modifier
			.size(size.dp)
			.clip(shape)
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

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.core_ui_app_icon_title)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
				// Liste wie bei Firefox: Gruppen mit Überschrift, je Zeile Vorschau + Name + Auswahlpunkt
				LazyColumn(
					modifier = Modifier
						.fillMaxWidth()
						.heightIn(max = 380.dp)
				) {
					AppIcon.Category.entries.forEach { category ->
						val icons = AppIcon.entries.filter { it.category == category }
						if (icons.isEmpty()) return@forEach
						item(key = "header_${category.name}") {
							Text(
								stringResource(category.label),
								style = MaterialTheme.typography.titleSmall,
								color = MaterialTheme.colorScheme.primary,
								modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
							)
						}
						items(icons, key = { it.name }) { icon ->
							val selected = icon == current
							Row(
								verticalAlignment = Alignment.CenterVertically,
								modifier = Modifier
									.fillMaxWidth()
									.clip(MaterialTheme.shapes.medium)
									.selectable(selected = selected, role = Role.RadioButton) {
										if (!selected) {
											AppIcon.apply(context, icon)
											current = icon
											Toast.makeText(context, R.string.core_ui_app_icon_changed, Toast.LENGTH_SHORT).show()
										}
									}
									.padding(horizontal = 4.dp, vertical = 6.dp)
							) {
								AppIconPreview(icon, size = 40, shape = RoundedCornerShape(12.dp))
								Text(
									stringResource(icon.label),
									style = MaterialTheme.typography.bodyLarge,
									modifier = Modifier
										.weight(1f)
										.padding(horizontal = 16.dp)
								)
								RadioButton(selected = selected, onClick = null)
							}
						}
					}
				}

				Text(
					stringResource(R.string.core_ui_app_icon_hint),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)

				HorizontalDivider()

				MegaOutlinedButton(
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
					MegaTextButton(onClick = {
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
			MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.core_ui_app_icon_close)) }
		}
	)
}
