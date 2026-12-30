package com.sapuseven.untis.core.ui.dialogs

import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.MegaTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackDialog(
	visible: Boolean,
	onDismiss: () -> Unit
) {
	/*TODO val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
	val scope = rememberCoroutineScope()
	val context = LocalContext.current
	val view = LocalView.current

	var feedbackText by rememberSaveable { mutableStateOf("") }
	var screenshotState by rememberSaveable { mutableStateOf(false) }

	fun captureScreenshot() = ByteArrayOutputStream().use {
		val bitmap =
			Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).applyCanvas {
				view.draw(this)
			}
		bitmap.compress(Bitmap.CompressFormat.PNG, 0, it)
		it.toByteArray()
	}

	fun sendFeedback(includeScreenshot: Boolean) = scope.launch {
		if (BuildConfig.DEBUG) {
			Toast
				.makeText(context, "Feedback not sent (developer build).", Toast.LENGTH_LONG)
				.show()
		} else {
			val screenshot = if (includeScreenshot) captureScreenshot() else null

			val sentryId = Sentry.captureMessage("WeekView Feedback") { scope ->
				screenshot?.let {
					scope.addAttachment(Attachment.fromScreenshot(it))
				}
			}
			Sentry.captureUserFeedback(UserFeedback(sentryId).apply {
				comments = feedbackText
			})
			Toast
				.makeText(context, "Feedback sent. Thanks!", Toast.LENGTH_LONG)
				.show()
		}

		feedbackText = ""
		screenshotState = false
		onDismiss()
	}

	LaunchedEffect(visible) {
		if (visible) {
			sheetState.show()
		} else {
			sheetState.hide()
		}
	}

	if (visible)
		ModalBottomSheet(
			onDismissRequest = onDismiss,
			sheetState = sheetState
		) {
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.verticalScroll(rememberScrollState())
			) {
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.SpaceBetween,
					modifier = Modifier
						.fillMaxWidth()
						.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
				) {
					Text(
						text = "Feedback",
						style = MaterialTheme.typography.headlineLarge
					)

					Icon(
						painter = painterResource(id = R.drawable.all_feedback),
						modifier = Modifier
							.size(72.dp)
							.padding(start = 16.dp, end = 8.dp),
						contentDescription = null
					)
				}

				Text(
					text = "Please use this form to report any issues with the timetable display.",
					modifier = Modifier
						.padding(horizontal = 16.dp)
				)

				MegaTextField(
					value = feedbackText,
					onValueChange = { feedbackText = it },
					label = { Text("Your feedback") },
					minLines = 4,
					maxLines = 12,
					modifier = Modifier
						.fillMaxWidth()
						.padding(horizontal = 16.dp, vertical = 16.dp)
				)

				LabeledCheckbox(
					label = { Text(text = "Include screenshot") },
					modifier = Modifier
						.fillMaxWidth()
						.padding(horizontal = 16.dp),
					checked = screenshotState,
					onCheckedChange = { screenshotState = it }
				)

				Row(
					horizontalArrangement = Arrangement.End,
					modifier = Modifier
						.fillMaxWidth()
						.padding(16.dp)
						.bottomInsets()

				) {
					MegaButton(
						enabled = feedbackText.isNotBlank(),
						onClick = { sendFeedback(screenshotState) }
					) {
						Text(text = "Send")
					}
				}
			}
		}*/
}
