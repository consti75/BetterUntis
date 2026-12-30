package com.sapuseven.untis.feature.timetable.user

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.timetable.R

/** Kann für dieses Profil ein QR-Code erstellt werden? (nicht für anonyme Profile) */
internal fun User.canExportQr(): Boolean = credentials?.key?.isNotBlank() == true

/**
 * Zuerst ein Warnhinweis (der Code enthält den Zugangsschlüssel), danach der QR-Code.
 * Der Inhalt bleibt nur im Speicher dieses Dialogs.
 */
@Composable
internal fun ProfileQrDialog(user: User, onDismiss: () -> Unit) {
	var confirmed by remember { mutableStateOf(false) }

	if (!confirmed) {
		MegaAlertDialog(
			onDismissRequest = onDismiss,
			icon = { Icon(Icons.Outlined.Warning, contentDescription = null) },
			title = { Text(stringResource(R.string.feature_timetable_mega_qr_warning_title)) },
			text = { Text(stringResource(R.string.feature_timetable_mega_qr_warning_text)) },
			confirmButton = {
				MegaTextButton(onClick = { confirmed = true }) { Text(stringResource(R.string.feature_timetable_mega_qr_warning_confirm)) }
			},
			dismissButton = {
				MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_timetable_mega_qr_cancel)) }
			}
		)
		return
	}

	val bitmap = remember(user.id) {
		runCatching {
			qrBitmap(
				ProfileQrExport.buildUri(
					url = ProfileQrExport.hostOf(user.school.api.base),
					school = user.school.name,
					user = user.credentials?.user,
					key = user.credentials?.key,
				)
			)
		}.getOrNull()
	}

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.feature_timetable_mega_qr_title)) },
		text = {
			Column(horizontalAlignment = Alignment.CenterHorizontally) {
				Text(
					user.displayName.ifBlank { user.name } + " · " + user.school.displayName,
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(bottom = 12.dp)
				)
				if (bitmap != null) Image(
					bitmap = bitmap.asImageBitmap(),
					contentDescription = stringResource(R.string.feature_timetable_mega_qr_title),
					filterQuality = FilterQuality.None,
					modifier = Modifier
						.fillMaxWidth()
						.aspectRatio(1f)
						.clip(RoundedCornerShape(12.dp))
						.background(Color.White)
						.padding(8.dp)
				)
				Text(
					stringResource(R.string.feature_timetable_mega_qr_hint),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 12.dp)
				)
			}
		},
		confirmButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_timetable_mega_qr_close)) }
		}
	)
}

private fun qrBitmap(content: String, size: Int = 720): Bitmap {
	val matrix = QRCodeWriter().encode(
		content, BarcodeFormat.QR_CODE, size, size,
		mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 1, EncodeHintType.CHARACTER_SET to "UTF-8")
	)
	val pixels = IntArray(matrix.width * matrix.height) { i ->
		if (matrix.get(i % matrix.width, i / matrix.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
	}
	return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}
