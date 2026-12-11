package com.sapuseven.untis.wear.complication

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.sapuseven.untis.wear.MainActivity
import com.sapuseven.untis.wear.R
import com.sapuseven.untis.wear.Schedule
import com.sapuseven.untis.wear.Schedule.upcoming
import com.sapuseven.untis.wear.WatchStore
import java.time.LocalDate

/** Feld fürs Zifferblatt: nächste Stunde, z. B. "PH" + "09:50" (MEGA Untis) */
class NextLessonComplicationService : SuspendingComplicationDataSourceService() {
	override fun getPreviewData(type: ComplicationType): ComplicationData? =
		build(type, short = "PH", title = "09:50", long = "PH · 12-14 · 09:50")

	override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
		val next = WatchStore.load(this)?.upcoming()
			?: return build(request.complicationType, short = "–", title = getString(R.string.wear_free), long = getString(R.string.wear_no_more_lessons))
		val lesson = next.lesson
		val subject = lesson.title.substringBefore('\n').let { if (it.length > 7) it.take(6) + "." else it }
		val time = when {
			next.running -> getString(R.string.wear_until, lesson.end)
			next.date == LocalDate.now() -> lesson.start
			else -> "${Schedule.dayLabel(this, next.date)} ${lesson.start}"
		}
		val long = listOf(lesson.title.replace('\n', ' '), lesson.rooms, time).filter { it.isNotBlank() }.joinToString(" · ")
		return build(request.complicationType, short = subject, title = time, long = long)
	}

	private fun build(type: ComplicationType, short: String, title: String, long: String): ComplicationData {
		val tap = PendingIntent.getActivity(
			this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
			PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
		)
		val icon = MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_school)).build()
		return when (type) {
			ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
				PlainComplicationText.Builder(short).build(),
				PlainComplicationText.Builder(long).build()
			)
				.setTitle(PlainComplicationText.Builder(title).build())
				.setMonochromaticImage(icon)
				.setTapAction(tap)
				.build()

			ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
				PlainComplicationText.Builder(long).build(),
				PlainComplicationText.Builder(long).build()
			)
				.setTitle(PlainComplicationText.Builder(getString(R.string.complication_label)).build())
				.setMonochromaticImage(icon)
				.setTapAction(tap)
				.build()

			else -> NoDataComplicationData()
		}
	}
}
