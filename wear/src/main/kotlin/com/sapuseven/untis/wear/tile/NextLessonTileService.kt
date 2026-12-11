package com.sapuseven.untis.wear.tile

import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.sapuseven.untis.core.model.wear.WearLessonState
import com.sapuseven.untis.wear.MainActivity
import com.sapuseven.untis.wear.R
import com.sapuseven.untis.wear.Schedule
import com.sapuseven.untis.wear.Schedule.upcoming
import com.sapuseven.untis.wear.WatchStore
import java.time.LocalDate

/**
 * Kachel "Nächste Stunde" (MEGA Untis): laufende oder nächste Stunde mit Raum und Uhrzeit,
 * in der Farbe des Fachs. Antippen öffnet die App.
 */
class NextLessonTileService : TileService() {
	private companion object {
		const val RESOURCES_VERSION = "1"
		const val FRESHNESS_MILLIS = 5 * 60 * 1000L
		const val DEFAULT_COLOR = 0xFF5C6BC0.toInt()
		const val MUTED = 0xFFBDBDBD.toInt()
	}

	override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
		val device = requestParams.deviceConfiguration
		val tile = TileBuilders.Tile.Builder()
			.setResourcesVersion(RESOURCES_VERSION)
			.setFreshnessIntervalMillis(FRESHNESS_MILLIS)
			.setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(device)))
			.build()
		return ResolvableFuture.create<TileBuilders.Tile>().apply { set(tile) }
	}

	override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
		ResolvableFuture.create<ResourceBuilders.Resources>().apply {
			set(ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build())
		}

	private fun openApp() = ModifiersBuilders.Clickable.Builder()
		.setId("open")
		.setOnClick(
			ActionBuilders.LaunchAction.Builder()
				.setAndroidActivity(
					ActionBuilders.AndroidActivity.Builder()
						.setPackageName(packageName)
						.setClassName(MainActivity::class.java.name)
						.build()
				)
				.build()
		)
		.build()

	private fun text(value: String, typography: Int, color: Int, maxLines: Int = 1) =
		Text.Builder(this, value)
			.setTypography(typography)
			.setColor(argb(color))
			.setMaxLines(maxLines)
			.build()

	private fun layout(device: DeviceParameters): LayoutElementBuilders.LayoutElement {
		val payload = WatchStore.load(this)
		val next = payload?.upcoming()

		val builder = PrimaryLayout.Builder(device)
			.setPrimaryChipContent(
				CompactChip.Builder(this, getString(R.string.wear_timetable), openApp(), device)
					.setChipColors(ChipColors.primaryChipColors(androidx.wear.protolayout.material.Colors.DEFAULT))
					.build()
			)

		if (next == null) {
			return builder
				.setPrimaryLabelTextContent(text("MEGA Untis", Typography.TYPOGRAPHY_CAPTION1, MUTED))
				.setContent(
					text(
						getString(if (payload == null) R.string.wear_open_phone_app else R.string.wear_no_more_lessons),
						Typography.TYPOGRAPHY_BODY1, 0xFFFFFFFF.toInt(), 3
					)
				)
				.build()
		}

		val lesson = next.lesson
		val label = when {
			next.running -> getString(R.string.wear_tile_now_until, lesson.end)
			next.date == LocalDate.now() -> getString(R.string.wear_tile_soon, lesson.start)
			else -> "${Schedule.dayLabel(this, next.date)} · ${lesson.start}"
		}
		val color = lesson.color ?: DEFAULT_COLOR
		val onColor = Schedule.onColor(color)
		val details = listOf(lesson.rooms, lesson.teachers).filter { it.isNotBlank() }.joinToString(" · ")

		val card = LayoutElementBuilders.Column.Builder()
			.setWidth(expand())
			.setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
			.setModifiers(
				ModifiersBuilders.Modifiers.Builder()
					.setBackground(
						ModifiersBuilders.Background.Builder()
							.setColor(argb(color))
							.setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(18f)).build())
							.build()
					)
					.setPadding(ModifiersBuilders.Padding.Builder().setAll(dp(8f)).build())
					.setClickable(openApp())
					.build()
			)
			.addContent(text(lesson.title.replace('\n', ' '), Typography.TYPOGRAPHY_TITLE2, onColor, 2))
			.apply {
				if (details.isNotBlank()) addContent(text(details, Typography.TYPOGRAPHY_CAPTION1, onColor))
				Schedule.stateLabel(this@NextLessonTileService, lesson.state)?.takeIf { lesson.state != WearLessonState.NORMAL }?.let {
					addContent(text(it, Typography.TYPOGRAPHY_CAPTION2, onColor))
				}
				if (lesson.hasHomework) addContent(text("🏠 " + this@NextLessonTileService.getString(R.string.wear_homework_due), Typography.TYPOGRAPHY_CAPTION2, onColor))
			}
			.build()

		return builder
			.setPrimaryLabelTextContent(text(label, Typography.TYPOGRAPHY_CAPTION1, 0xFFFFFFFF.toInt()))
			.setContent(
				LayoutElementBuilders.Box.Builder()
					.setWidth(expand())
					.setHeight(wrap())
					.addContent(card)
					.build()
			)
			.build()
	}
}
