package com.sapuseven.untis.glance.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.sapuseven.untis.core.model.wear.WearLessonState
import com.sapuseven.untis.glance.MegaWidgets
import com.sapuseven.untis.glance.R
import com.sapuseven.untis.glance.WidgetData
import com.sapuseven.untis.glance.WidgetDataStore
import com.sapuseven.untis.glance.WidgetDay
import com.sapuseven.untis.glance.WidgetDaySelector
import com.sapuseven.untis.glance.WidgetLesson
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toLocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Widget „Stundenplan heute“ (MEGA Untis): die restlichen Stunden von heute bzw. den nächsten
 * Schultag – mit den Fach- und Statusfarben aus den Design-Einstellungen und dem Hausaufgaben-Haus.
 */
class TimetableWidget : GlanceAppWidget() {
	override suspend fun provideGlance(context: Context, id: GlanceId) {
		val userId = MegaWidgets.resolveUserId(context, id)
		val data = userId?.let { WidgetDataStore.read(context, it) }
		if (userId != null && data?.timetable == null) {
			// Noch keine Daten: im Hintergrund laden lassen
			runCatching { MegaWidgets.entryPoint(context).widgetController().refresh() }
		}
		val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
		val day = data?.timetable?.let { WidgetDaySelector.select(it, now) }

		provideContent {
			GlanceTheme {
				Content(userId, data, day)
			}
		}
	}

	@Composable
	private fun Content(userId: Long?, data: WidgetData?, day: WidgetDay?) {
		val context = LocalContext.current
		val payload = data?.timetable
		val subtitle = when {
			payload == null -> null
			day == null -> payload.profileName
			else -> listOf(dayLabel(context, day), payload.profileName).filter { it.isNotBlank() }.joinToString(" · ")
		}
		WidgetFrame(
			title = com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_timetable_widget_name),
			subtitle = subtitle,
			icon = R.drawable.feature_glance_schedule,
		) {
			when {
				userId == null -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_widget_no_profile))
				payload == null -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_widget_loading))
				day == null -> WidgetMessage(com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_no_lessons))
				else -> DayContent(data, day, payload.style.homeworkColor ?: 0xFFFFC107.toInt())
			}
		}
	}

	@Composable
	private fun DayContent(data: WidgetData, day: WidgetDay, homeworkColor: Int) {
		val context = LocalContext.current
		val open = MegaWidgets.launchIntent(context)
		LazyColumn {
			day.holiday?.let { holiday ->
				item {
					Text(
						if (day.lessons.isEmpty()) holiday else "$holiday · ${com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_free_day)}",
						style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
						modifier = GlanceModifier.padding(vertical = 4.dp)
					)
				}
			}
			items(day.lessons, itemId = { it.lesson.id * 31 + it.lesson.start.hashCode() }) { lesson ->
				Column {
					LessonRow(lesson, homeworkColor, open)
					Spacer(GlanceModifier.height(4.dp))
				}
			}
			if (data.stale) {
				item {
					Text(
						com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_offline, formatDateTime(data.generatedAt)),
						style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
						modifier = GlanceModifier.padding(top = 2.dp)
					)
				}
			}
		}
	}

	@Composable
	private fun LessonRow(item: WidgetLesson, homeworkColor: Int, open: android.content.Intent?) {
		val context = LocalContext.current
		val lesson = item.lesson
		val base = lesson.color
		val light = base?.let { WidgetColors.opaque(it, dark = false) }
		val dark = base?.let { WidgetColors.opaque(it, dark = true) }
		val background = if (light != null && dark != null)
			ColorProvider(day = WidgetColors.color(light), night = WidgetColors.color(dark))
		else GlanceTheme.colors.primaryContainer
		val textColor = if (light != null && dark != null)
			ColorProvider(day = WidgetColors.color(WidgetColors.onColor(light)), night = WidgetColors.color(WidgetColors.onColor(dark)))
		else GlanceTheme.colors.onPrimaryContainer
		val cancelled = lesson.state == WearLessonState.CANCELLED
		val strike = cancelled && lesson.strike

		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = GlanceModifier.fillMaxWidth()
				.let { if (open != null) it.clickable(actionStartActivity(open)) else it }
		) {
			// Uhrzeit (und „JETZT“ bei der laufenden Stunde)
			Column(modifier = GlanceModifier.width(52.dp)) {
				if (item.isCurrent) {
					Text(
						com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_now),
						style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
					)
				}
				Text(lesson.start, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium))
				Text(lesson.end, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
			}

			Row(
				verticalAlignment = Alignment.CenterVertically,
				modifier = GlanceModifier.defaultWeight()
					.background(background)
					.cornerRadius(12.dp)
					.padding(horizontal = 10.dp, vertical = 6.dp)
			) {
				Column(modifier = GlanceModifier.defaultWeight()) {
					Text(
						lesson.title,
						maxLines = 1,
						style = TextStyle(
							color = textColor,
							fontSize = 14.sp,
							fontWeight = FontWeight.Bold,
							textDecoration = if (strike) TextDecoration.LineThrough else null
						)
					)
					val details = listOf(lesson.rooms, lesson.teachers).filter { it.isNotBlank() }.joinToString(" · ")
					if (details.isNotBlank()) {
						Text(
							details,
							maxLines = 1,
							style = TextStyle(
								color = textColor,
								fontSize = 12.sp,
								textDecoration = if (strike) TextDecoration.LineThrough else null
							)
						)
					}
					lesson.info?.let {
						Text(it, maxLines = 1, style = TextStyle(color = textColor, fontSize = 11.sp))
					}
				}
				if (lesson.hasHomework) {
					Image(
						provider = ImageProvider(R.drawable.feature_glance_homework),
						contentDescription = com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_homework),
						colorFilter = ColorFilter.tint(ColorProvider(day = WidgetColors.color(homeworkColor), night = WidgetColors.color(homeworkColor))),
						modifier = GlanceModifier.size(18.dp)
					)
				}
			}
		}
	}

	private fun dayLabel(context: Context, day: WidgetDay): String {
		val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
		return when (day.date) {
			today -> com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_today)
			today.plus(1, DateTimeUnit.DAY) -> com.sapuseven.untis.core.ui.utils.AppLanguage.localized(context).getString(R.string.feature_glance_tomorrow)
			else -> day.date.toJavaLocalDate().format(DateTimeFormatter.ofPattern("EEEE, ").withLocale(java.util.Locale.getDefault())) +
				day.date.toJavaLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
		}
	}
}

class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = TimetableWidget()

	override fun onEnabled(context: Context) {
		super.onEnabled(context)
		runCatching { MegaWidgets.entryPoint(context).widgetController().refresh() }
	}
}
