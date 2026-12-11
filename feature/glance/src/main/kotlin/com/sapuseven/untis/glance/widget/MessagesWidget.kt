package com.sapuseven.untis.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.sapuseven.untis.glance.MegaWidgets
import com.sapuseven.untis.glance.R
import com.sapuseven.untis.glance.WidgetData
import com.sapuseven.untis.glance.WidgetDataStore

/** Widget „Mitteilungen des Tages“ (MEGA Untis) */
class MessagesWidget : GlanceAppWidget() {
	override suspend fun provideGlance(context: Context, id: GlanceId) {
		val userId = MegaWidgets.resolveUserId(context, id)
		val data = userId?.let { WidgetDataStore.read(context, it) }
		if (userId != null && data?.messages == null) {
			runCatching { MegaWidgets.entryPoint(context).widgetController().refresh() }
		}

		provideContent {
			GlanceTheme {
				Content(userId, data)
			}
		}
	}

	@Composable
	private fun Content(userId: Long?, data: WidgetData?) {
		val context = LocalContext.current
		val open = MegaWidgets.launchIntent(context)
		WidgetFrame(
			title = com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_messages_widget_name),
			subtitle = data?.let {
				com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(if (it.stale) R.string.feature_glance_offline else R.string.feature_glance_updated, formatTime(context, it.generatedAt))
			},
			icon = R.drawable.feature_glance_message,
		) {
			val messages = data?.messages
			when {
				userId == null -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_widget_no_profile))
				messages == null -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_widget_loading))
				messages.isEmpty() -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_no_messages))
				else -> LazyColumn {
					itemsIndexed(messages) { _, message ->
						Column {
							Column(
								modifier = GlanceModifier.fillMaxWidth()
									.background(GlanceTheme.colors.secondaryContainer)
									.cornerRadius(12.dp)
									.padding(10.dp)
									.let { if (open != null) it.clickable(actionStartActivity(open)) else it }
							) {
								if (message.subject.isNotBlank()) {
									Text(
										message.subject,
										style = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Bold)
									)
								}
								if (message.body.isNotBlank()) {
									Text(
										message.body,
										maxLines = 8,
										style = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 13.sp)
									)
								}
							}
							Spacer(GlanceModifier.height(6.dp))
						}
					}
				}
			}
		}
	}
}

class MessagesWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = MessagesWidget()

	override fun onEnabled(context: Context) {
		super.onEnabled(context)
		runCatching { MegaWidgets.entryPoint(context).widgetController().refresh() }
	}
}
