package com.sapuseven.untis.feature.infocenter.pages.messages

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sapuseven.untis.core.model.timetable.Attachment
import com.sapuseven.untis.core.ui.files.FileSharing
import com.sapuseven.untis.feature.infocenter.R
import kotlinx.coroutines.launch

/**
 * Anhänge einer Nachricht: Bilder direkt als Vorschau (Tippen öffnet die Vollbild-Ansicht
 * mit Wischen zwischen den Bildern), andere Dateien als Liste mit Öffnen und Teilen.
 */
@Composable
internal fun MessageAttachments(
	messageId: String,
	attachments: List<Attachment>,
	modifier: Modifier = Modifier,
	viewModel: MessageAttachmentsViewModel = hiltViewModel(),
) {
	if (attachments.isEmpty()) return
	val context = LocalContext.current
	val uriHandler = LocalUriHandler.current
	val states by viewModel.states.collectAsStateWithLifecycle()

	val images = attachments.filter { it.isImage() && it.isDownloadable() }
	val files = attachments - images.toSet()
	var viewerIndex by remember { mutableStateOf<Int?>(null) }

	// Bilder gleich laden, damit sie in der Nachricht zu sehen sind
	LaunchedEffect(messageId, images) {
		images.forEach { viewModel.load(messageId, it) }
	}

	val noApp = stringResource(R.string.feature_infocenter_mega_attachment_no_app)
	fun open(attachment: Attachment) {
		if (!attachment.isDownloadable()) {
			runCatching { uriHandler.openUri(attachment.url) }
			return
		}
		viewModel.load(messageId, attachment, retry = true) { file ->
			if (!FileSharing.open(context, file, attachment.name))
				Toast.makeText(context, noApp, Toast.LENGTH_LONG).show()
		}
	}

	fun share(attachment: Attachment) {
		viewModel.load(messageId, attachment, retry = true) { file ->
			runCatching { FileSharing.share(context, file, attachment.name) }
		}
	}

	Column(modifier = modifier.fillMaxWidth()) {
		images.forEachIndexed { index, image ->
			val state = states[viewModel.key(messageId, image)]
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 16.dp, vertical = 4.dp)
					.heightIn(min = 120.dp, max = 360.dp)
					.clip(RoundedCornerShape(12.dp))
					.background(MaterialTheme.colorScheme.surfaceVariant)
					.clickable {
						if (state is MessageAttachmentsViewModel.State.Failed) viewModel.load(messageId, image, retry = true)
						else viewerIndex = index
					}
			) {
				when (state) {
					is MessageAttachmentsViewModel.State.Ready -> AsyncImage(
						model = state.file,
						contentDescription = image.name,
						contentScale = ContentScale.FillWidth,
						modifier = Modifier.fillMaxWidth()
					)

					is MessageAttachmentsViewModel.State.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
						Icon(Icons.Outlined.Refresh, contentDescription = null)
						Text(
							stringResource(R.string.feature_infocenter_mega_attachment_failed),
							style = MaterialTheme.typography.bodySmall,
							modifier = Modifier.padding(8.dp)
						)
					}

					else -> CircularProgressIndicator(modifier = Modifier.size(32.dp))
				}
			}
		}

		files.forEach { attachment ->
			val state = states[viewModel.key(messageId, attachment)]
			ListItem(
				colors = ListItemDefaults.colors(containerColor = Color.Transparent),
				headlineContent = {
					Text(
						text = attachment.name,
						style = MaterialTheme.typography.labelLarge,
						color = MaterialTheme.colorScheme.onSecondaryContainer,
						maxLines = 2,
						overflow = TextOverflow.Ellipsis
					)
				},
				supportingContent = (state as? MessageAttachmentsViewModel.State.Failed)?.let {
					{ Text(stringResource(R.string.feature_infocenter_mega_attachment_failed), color = MaterialTheme.colorScheme.error) }
				},
				leadingContent = {
					if (state is MessageAttachmentsViewModel.State.Loading)
						CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
					else Icon(
						painter = painterResource(id = com.sapuseven.untis.core.ui.R.drawable.core_ui_document),
						tint = MaterialTheme.colorScheme.onSecondaryContainer,
						contentDescription = null
					)
				},
				trailingContent = if (attachment.isDownloadable()) {
					{
						IconButton(onClick = { share(attachment) }) {
							Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.feature_infocenter_mega_attachment_share))
						}
					}
				} else null,
				modifier = Modifier.clickable { open(attachment) }
			)
		}
	}

	viewerIndex?.let { start ->
		ImageViewer(
			messageId = messageId,
			images = images,
			startIndex = start,
			viewModel = viewModel,
			onOpen = ::open,
			onShare = ::share,
			onDismiss = { viewerIndex = null }
		)
	}
}

/** Vollbild-Ansicht der Bilder: Wischen wechselt das Bild, Doppeltippen oder zwei Finger zoomen */
@Composable
private fun ImageViewer(
	messageId: String,
	images: List<Attachment>,
	startIndex: Int,
	viewModel: MessageAttachmentsViewModel,
	onOpen: (Attachment) -> Unit,
	onShare: (Attachment) -> Unit,
	onDismiss: () -> Unit,
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val states by viewModel.states.collectAsStateWithLifecycle()
	val pagerState = rememberPagerState(initialPage = startIndex) { images.size }
	val savedText = stringResource(R.string.feature_infocenter_mega_attachment_saved)
	val saveFailedText = stringResource(R.string.feature_infocenter_mega_attachment_save_failed)

	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
	) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.background(Color.Black)
		) {
			HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
				val image = images[page]
				when (val state = states[viewModel.key(messageId, image)]) {
					is MessageAttachmentsViewModel.State.Ready -> ZoomableImage(state.file, image.name)
					is MessageAttachmentsViewModel.State.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
						Text(stringResource(R.string.feature_infocenter_mega_attachment_failed), color = Color.White)
					}

					else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
						CircularProgressIndicator(color = Color.White)
					}
				}
			}

			val current = images.getOrNull(pagerState.currentPage)
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(4.dp),
				modifier = Modifier
					.fillMaxWidth()
					.background(Color.Black.copy(alpha = 0.5f))
					.statusBarsPadding()
					.padding(4.dp)
			) {
				IconButton(onClick = onDismiss) {
					Icon(Icons.Outlined.Close, contentDescription = stringResource(com.sapuseven.untis.core.ui.R.string.all_close), tint = Color.White)
				}
				Text(
					text = (current?.name ?: "") + if (images.size > 1) "  ·  ${pagerState.currentPage + 1}/${images.size}" else "",
					color = Color.White,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.weight(1f)
				)
				if (current != null) {
					IconButton(onClick = {
						val file = (states[viewModel.key(messageId, current)] as? MessageAttachmentsViewModel.State.Ready)?.file
							?: return@IconButton
						scope.launch {
							val ok = viewModel.saveToDownloads(file, current.name)
							Toast.makeText(context, if (ok) savedText else saveFailedText, Toast.LENGTH_SHORT).show()
						}
					}) {
						Icon(painterResource(R.drawable.feature_infocenter_mega_download), contentDescription = stringResource(R.string.feature_infocenter_mega_attachment_save), tint = Color.White)
					}
					IconButton(onClick = { onOpen(current) }) {
						Icon(painterResource(com.sapuseven.untis.core.ui.R.drawable.core_ui_open_in_new), contentDescription = stringResource(R.string.feature_infocenter_mega_attachment_open), tint = Color.White)
					}
					IconButton(onClick = { onShare(current) }) {
						Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.feature_infocenter_mega_attachment_share), tint = Color.White)
					}
				}
			}
		}
	}
}

@Composable
private fun ZoomableImage(file: java.io.File, name: String) {
	var scale by remember { mutableFloatStateOf(1f) }
	var offset by remember { mutableStateOf(Offset.Zero) }

	AsyncImage(
		model = file,
		contentDescription = name,
		contentScale = ContentScale.Fit,
		modifier = Modifier
			.fillMaxSize()
			.pointerInput(Unit) {
				detectTapGestures(onDoubleTap = {
					if (scale > 1f) {
						scale = 1f; offset = Offset.Zero
					} else scale = 2.5f
				})
			}
			.pointerInput(Unit) {
				// Mit zwei Fingern zoomen; vergrößert auch mit einem Finger verschieben.
				// Bei normaler Größe bleibt das Wischen für den Bildwechsel frei.
				awaitEachGesture {
					awaitFirstDown(requireUnconsumed = false)
					do {
						val event = awaitPointerEvent()
						val fingers = event.changes.count { it.pressed }
						if (fingers >= 2 || scale > 1f) {
							scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
							offset = if (scale > 1f) offset + event.calculatePan() else Offset.Zero
							event.changes.forEach { if (it.positionChanged()) it.consume() }
						}
					} while (event.changes.any { it.pressed })
				}
			}
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
				translationX = offset.x
				translationY = offset.y
			}
	)
}
