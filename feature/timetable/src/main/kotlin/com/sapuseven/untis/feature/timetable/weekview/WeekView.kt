@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.sapuseven.untis.feature.timetable.weekview

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.PaddingValues
import com.sapuseven.untis.core.ui.mega.rememberPageBackdrop
import com.sapuseven.untis.core.ui.mega.pageBackdrop
import com.sapuseven.untis.core.ui.mega.liquidRim
import com.sapuseven.untis.core.ui.mega.liquidPanel
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.LocalHeaderBackdrop
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.LocalMegaSeason
import com.sapuseven.untis.core.ui.mega.MegaSeason
import com.sapuseven.untis.core.ui.mega.drawMegaBreakDecor
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import com.sapuseven.untis.core.domain.timetable.WeekLogicService
import com.sapuseven.untis.core.model.timetable.TimeGridUnit
import com.sapuseven.untis.core.ui.common.conditional
import com.sapuseven.untis.core.ui.common.ifNotNull
import com.sapuseven.untis.core.ui.dialogs.DatePickerDialog
import com.sapuseven.untis.core.ui.functional.useDebounce
import com.sapuseven.untis.feature.timetable.R
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toLocalDateTime
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

private class EventDataModifier(
	val event: WeekViewEvent<*>,
) : ParentDataModifier {
	override fun Density.modifyParentData(parentData: Any?) = event
}

private fun Modifier.eventData(event: WeekViewEvent<*>) = this.then(EventDataModifier(event))

private val dayNameFormat = DateTimeFormatter.ofPattern("EEE")
/** MEGA Untis: „3. Nov.“ / „Nov 3“ / „3 nov.“ je nach Sprache */
private val dayDateFormat get() = com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("dMMM")
private val timeFormat12h = DateTimeFormatter.ofPattern("h:mm a")
private val timeFormat24h = DateTimeFormatter.ofPattern("H:mm")

@Composable
fun WeekViewHeaderDay(
	day: LocalDate,
	modifier: Modifier = Modifier,
	isToday: Boolean = false,
	/** MEGA Untis, neues Design: heutiger Tag als runde Fläche */
	modern: Boolean = false,
	onClick: ((day: LocalDate) -> Unit)? = null
) {
	Column(
		modifier = Modifier
			.padding(2.dp)
			.clip(RoundedCornerShape(if (modern) 14.dp else 4.dp))
			.then(
				when {
					!modern || !isToday -> Modifier
					// heutiger Tag als Linse in der Akzentfarbe
					LocalMegaDesign.current.liquidAll -> Modifier
						.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
						.liquidRim(RoundedCornerShape(14.dp))
					else -> Modifier.background(megaSoftFill(0.14f))
				}
			)
			.ifNotNull(onClick) {
				clickable { it(day) }
			}
			.padding(2.dp)
	) {
		Text(
			text = dayNameFormat.format(day),
			textAlign = TextAlign.Center,
			style = MaterialTheme.typography.titleLarge,
			maxLines = 1,
			color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
			modifier = modifier
				.fillMaxWidth()
		)
		Text(
			text = dayDateFormat.format(day),
			textAlign = TextAlign.Center,
			style = MaterialTheme.typography.titleSmall,
			maxLines = 1,
			color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = modifier
				.fillMaxWidth()
		)
	}
}

@Preview(showBackground = true)
@Composable
fun WeekViewHeaderDayPreview() {
	WeekViewHeaderDay(
		day = LocalDate.now(),
		modifier = Modifier.sizeIn(maxWidth = 72.dp)
	)
}

@Composable
fun WeekViewHeader(
	startDate: LocalDate,
	currentDate: LocalDate,
	numDays: Int,
	modifier: Modifier = Modifier,
	modern: Boolean = false,
	dayHeader: @Composable (day: LocalDate) -> Unit = { WeekViewHeaderDay(day = it, isToday = currentDate == it, modern = modern) },
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
	) {
		repeat(numDays) { i ->
			Box(modifier = Modifier.weight(1f)) {
				dayHeader(startDate.plusDays(i.toLong()))
			}
		}
	}
}

@Preview(showBackground = true)
@Composable
fun WeekViewHeaderPreview() {
	WeekViewHeader(
		startDate = LocalDate.now(),
		currentDate = LocalDate.now().plusDays(1),
		numDays = 5,
		modifier = Modifier.sizeIn(maxWidth = 360.dp)
	)
}

@Composable
fun WeekViewSidebarLabel(
	hour: TimeGridUnit,
	modifier: Modifier = Modifier,
) {
	val eventStyle = LocalWeekViewEventStyle.current
	val timeFormat = if (DateFormat.is24HourFormat(LocalContext.current)) timeFormat24h else timeFormat12h

	Box(
		modifier = modifier
			.padding(horizontal = 4.dp)
			.fillMaxSize()
	) {
		Text(
			text = timeFormat.format(hour.startTime.toJavaLocalTime()),
			style = eventStyle.lessonInfoStyle,
			maxLines = 1,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier
				.align(Alignment.TopStart)
				.padding(end = 4.dp)
		)
		Text(
			text = hour.label,
			style = eventStyle.lessonNameStyle,
			maxLines = 1,
			color = MaterialTheme.colorScheme.onSurface,
			modifier = Modifier
				.align(Alignment.Center)
		)
		Text(
			text = timeFormat.format(hour.endTime.toJavaLocalTime()),
			style = eventStyle.lessonInfoStyle,
			maxLines = 1,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier
				.align(Alignment.BottomEnd)
				.padding(start = 4.dp)
		)
	}
}

/**
 * MEGA Untis, neues Design: Stunde als runde Glas-Kachel – Nummer groß, Beginn und Ende klein darüber
 * und darunter. Ist die Kachel zu niedrig, steht nur die Nummer darin. Die laufende Stunde ist farbig.
 */
@Composable
fun WeekViewSidebarLabelModern(
	hour: TimeGridUnit,
	height: Dp,
	isNow: Boolean,
	modifier: Modifier = Modifier,
) {
	val timeFormat = if (DateFormat.is24HourFormat(LocalContext.current)) timeFormat24h else timeFormat12h
	val shape = RoundedCornerShape(12.dp)
	val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val glass = com.sapuseven.untis.core.ui.mega.megaGlassEverywhere()
	// Liquid Glass: Die ganze Spalte ist schon eine Glas-Kapsel, nur die laufende Stunde liegt als Linse darauf
	val liquid = LocalMegaDesign.current.liquidAll
	val showTimes = height >= MODERN_LABEL_TIMES_MIN_HEIGHT
	val timeStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)

	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.SpaceEvenly,
		modifier = modifier
			.fillMaxSize()
			.padding(start = 4.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
			.then(
				// MEGA Untis: mit „Glas-Optik überall“ kleine Milchglas-Kästchen mit Lichtkante
				if (liquid && !isNow) Modifier
				else if (glass) Modifier.glassCard(shape, selected = isNow, panel = true)
				else Modifier
					.background(
						if (isNow) MaterialTheme.colorScheme.primaryContainer
						else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.35f else 0.6f),
						shape
					)
					.border(
						1.dp,
						if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
						else MaterialTheme.colorScheme.outline.copy(alpha = if (dark) 0.3f else 0.35f),
						shape
					)
			)
			.padding(horizontal = 6.dp, vertical = 2.dp)
	) {
		if (showTimes) Text(
			text = timeFormat.format(hour.startTime.toJavaLocalTime()),
			style = timeStyle,
			maxLines = 1,
			color = if (isNow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
		)
		Text(
			text = hour.label,
			style = MaterialTheme.typography.titleMedium.copy(lineHeight = 20.sp),
			fontWeight = FontWeight.Bold,
			maxLines = 1,
			color = if (isNow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
		)
		if (showTimes) Text(
			text = timeFormat.format(hour.endTime.toJavaLocalTime()),
			style = timeStyle,
			maxLines = 1,
			color = if (isNow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
		)
	}
}

/** Ab dieser Höhe passen Beginn und Ende der Stunde in die neue Stunden-Kachel */
private val MODERN_LABEL_TIMES_MIN_HEIGHT = 50.dp

@Preview(showBackground = true)
@Composable
fun BasicSidebarLabelPreview() {
	WeekViewStyle {
		WeekViewSidebarLabel(
			hour = TimeGridUnit(
				"1",
				kotlinx.datetime.LocalTime(9, 45),
				kotlinx.datetime.LocalTime(10, 30)
			),
			Modifier.sizeIn(maxHeight = 64.dp, maxWidth = 72.dp)
		)
	}
}

@Preview(showBackground = true)
@Composable
fun CompactSidebarLabelPreview() {
	WeekViewStyle {
		WeekViewSidebarLabel(
			hour = TimeGridUnit(
				"1",
				kotlinx.datetime.LocalTime(9, 45),
				kotlinx.datetime.LocalTime(10, 30)
			),
			Modifier.sizeIn(maxHeight = 48.dp, maxWidth = 68.dp)
		)
	}
}

@Composable
fun WeekViewSidebar(
	startTime: LocalTime,
	endTime: LocalTime,
	hourHeight: Dp,
	modifier: Modifier = Modifier,
	hourList: List<TimeGridUnit>,
	/** MEGA Untis, neues Design: runde Stunden-Kacheln statt Text */
	modern: Boolean = false,
	/** Uhrzeit für die Markierung der laufenden Stunde (nur neues Design) */
	nowTime: kotlinx.datetime.LocalTime? = null,
	label: @Composable (hour: TimeGridUnit) -> Unit = { WeekViewSidebarLabel(hour = it) },
) {
	Box(
		modifier = modifier
			.height(
				hourHeight * (Duration
					.between(startTime, endTime)
					.toMinutes() / 60f)
			)
			.width(IntrinsicSize.Max)
	) {
		hourList.forEach { hour ->
			val topOffset = hourHeight *
				(Duration.between(startTime, hour.startTime.toJavaLocalTime()).toMinutes() / 60f)

			val height = hourHeight *
				(Duration.between(hour.startTime.toJavaLocalTime(), hour.endTime.toJavaLocalTime()).toMinutes() / 60f)

			Box(
				modifier = Modifier
					.offset(y = topOffset)
					.height(height)
					.fillMaxWidth()
			) {
				if (modern) WeekViewSidebarLabelModern(
					hour = hour,
					height = height,
					isNow = nowTime != null && nowTime >= hour.startTime && nowTime < hour.endTime
				)
				else label(hour)
			}
		}
	}
}

@Preview(showBackground = true)
@Composable
fun WeekViewSidebarPreview() {
	WeekViewStyle {
		WeekViewSidebar(
			startTime = LocalTime.of(9, 30),
			endTime = LocalTime.of(13, 45),
			hourHeight = 72.dp,
			hourList = (1..4).map {
				TimeGridUnit(
					it.toString(),
					kotlinx.datetime.LocalTime(it + 8, 45),
					kotlinx.datetime.LocalTime(it + 9, 30)
				)
			}
		)
	}
}

fun DrawScope.weekViewContentGrid(
	numDays: Int = 5,
	startTime: LocalTime,
	hourHeight: Dp,
	hourList: List<TimeGridUnit>,
	dividerColor: Color,
	dividerWidth: Float,
) {
	val hours = hourList.map { listOf(it.startTime, it.endTime) }.flatten().toSet()

	hours.forEach {
		val yPos =
			ChronoUnit.MINUTES.between(startTime, it.toJavaLocalTime()) / 60f * hourHeight.toPx()

		if (yPos == 0f || yPos == size.height) return@forEach

		drawLine(
			dividerColor,
			start = Offset(0f, yPos),
			end = Offset(size.width, yPos),
			strokeWidth = dividerWidth
		)
	}
	repeat(numDays - 1) {
		val xPos = (it + 1) * (size.width / numDays)
		drawLine(
			dividerColor,
			start = Offset(xPos, 0f),
			end = Offset(xPos, size.height),
			strokeWidth = dividerWidth
		)
	}
	drawLine(
		dividerColor,
		start = Offset(size.width + dividerWidth + 1, 0f),
		end = Offset(size.width + dividerWidth + 1, size.height),
		strokeWidth = dividerWidth
	)
}

/** MEGA Untis: Lichterkette bzw. Wimpelkette in jeder Pause zwischen zwei Stunden, je Tag */
private fun DrawScope.weekViewBreakDecor(
	season: MegaSeason,
	numDays: Int,
	startTime: LocalTime,
	hourHeight: Dp,
	hourList: List<TimeGridUnit>,
) {
	val units = hourList.sortedBy { it.startTime }
	val dayWidth = size.width / numDays
	val inset = 2.dp.toPx()
	var index = 0
	for (i in 0 until units.size - 1) {
		val from = units[i].endTime
		val to = units[i + 1].startTime
		if (to <= from) continue
		val top = ChronoUnit.MINUTES.between(startTime, from.toJavaLocalTime()) / 60f * hourHeight.toPx()
		val bottom = ChronoUnit.MINUTES.between(startTime, to.toJavaLocalTime()) / 60f * hourHeight.toPx()
		if (bottom <= 0f || top >= size.height) continue
		repeat(numDays) { day ->
			drawMegaBreakDecor(season, day * dayWidth + inset, top, (day + 1) * dayWidth - inset, bottom, index * 3 + day)
		}
		index++
	}
}

fun DrawScope.weekViewBackground(
	numDays: Int = 5,
	startDate: LocalDate,
	startTime: LocalTime,
	hourHeight: Dp,
	pastBackgroundColor: Color,
	futureBackgroundColor: Color,
	currentTime: kotlinx.datetime.LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
) {
	val dayWidth = size.width / numDays

	repeat(numDays) {
		val fraction = ChronoUnit.MINUTES.between(
			startTime,
			currentTime.toJavaLocalDateTime().toLocalTime()
		) / 60f * hourHeight.toPx()
			.coerceIn(0f, size.height) / size.height

		drawVerticalSplitRect(
			topColor = pastBackgroundColor,
			bottomColor = futureBackgroundColor,
			topLeft = Offset(it * dayWidth, 0f),
			size = Size(dayWidth, size.height),
			division = when {
				startDate.plusDays(it.toLong()).isAfter(currentTime.toJavaLocalDateTime().toLocalDate()) -> 0f
				startDate.plusDays(it.toLong()).isEqual(currentTime.toJavaLocalDateTime().toLocalDate()) -> fraction
				else -> 1f
			}
		)
	}
}

/**
 * MEGA Untis: Sondertage einfärben – Ferien-/Feiertage über den ganzen Tag,
 * Fehlzeiten genau in der Zeit, in der man gefehlt hat.
 * Idee nach UntisPlus (Commit 97be3a9d).
 */
fun DrawScope.weekViewSpecialDays(
	numDays: Int,
	startDate: LocalDate,
	startTime: LocalTime,
	hourHeight: Dp,
	holidayDates: Set<LocalDate>,
	holidayColor: Color,
	absences: List<Pair<java.time.LocalDateTime, java.time.LocalDateTime>>,
	absenceColor: Color,
) {
	val dayWidth = size.width / numDays
	if (holidayColor.alpha > 0f) holidayDates.forEach { date ->
		val index = ChronoUnit.DAYS.between(startDate, date).toInt()
		if (index in 0 until numDays)
			drawRect(holidayColor, topLeft = Offset(index * dayWidth, 0f), size = Size(dayWidth, size.height))
	}
	if (absenceColor.alpha > 0f) absences.forEach { (from, to) ->
		var date = from.toLocalDate()
		while (!date.isAfter(to.toLocalDate())) {
			val index = ChronoUnit.DAYS.between(startDate, date).toInt()
			if (index in 0 until numDays) {
				val dayFrom = if (date == from.toLocalDate()) from.toLocalTime() else LocalTime.MIN
				val dayTo = if (date == to.toLocalDate()) to.toLocalTime() else LocalTime.MAX
				val top = (ChronoUnit.MINUTES.between(startTime, dayFrom) / 60f * hourHeight.toPx()).coerceIn(0f, size.height)
				val bottom = (ChronoUnit.MINUTES.between(startTime, dayTo) / 60f * hourHeight.toPx()).coerceIn(0f, size.height)
				if (bottom > top)
					drawRect(absenceColor, topLeft = Offset(index * dayWidth, top), size = Size(dayWidth, bottom - top))
			}
			date = date.plusDays(1)
		}
	}
}

fun DrawScope.drawVerticalSplitRect(
	topColor: Color,
	bottomColor: Color,
	topLeft: Offset = Offset.Zero,
	size: Size,
	division: Float
) {
	when (division) {
		0f -> drawRect(bottomColor, topLeft, size)
		1f -> drawRect(topColor, topLeft, size)
		else -> {
			val topHeight = size.height * division
			drawRect(
				topColor,
				topLeft,
				size.copy(height = topHeight)
			)
			drawRect(
				bottomColor,
				topLeft.plus(Offset(0f, topHeight)),
				size.copy(height = size.height - topHeight)
			)
		}
	}
}

fun DrawScope.weekViewIndicator(
	numDays: Int = 5,
	startDate: LocalDate,
	startTime: LocalTime,
	hourHeight: Dp,
	indicatorColor: Color,
	indicatorWidth: Float = 2.dp.toPx(),
	currentTime: kotlinx.datetime.LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
) {
	val dayWidth = size.width / numDays

	val yPos = ChronoUnit.MINUTES.between( // TODO: Can this be negative?
		startTime,
		currentTime.toJavaLocalDateTime().toLocalTime()
	) / 60f * hourHeight.toPx()
	val startDayIndex = ChronoUnit.DAYS.between(startDate, currentTime.toJavaLocalDateTime().toLocalDate())

	if (startDayIndex in 0..<numDays && yPos in 0f..size.height)
		drawLine(
			color = indicatorColor,
			start = Offset(startDayIndex * dayWidth, yPos),
			end = Offset((startDayIndex + 1) * dayWidth, yPos),
			strokeWidth = indicatorWidth
		)
}

suspend fun PointerInputScope.detectZoomGesture(
	onGesture: (centroid: Offset, zoom: Float) -> Unit
) {
	awaitEachGesture {
		var zoom = 1f
		var pastTouchSlop = false
		val touchSlop = viewConfiguration.touchSlop

		awaitFirstDown(requireUnconsumed = false)
		do {
			val event = awaitPointerEvent()
			val canceled = event.changes.fastAny { it.isConsumed }
			if (!canceled) {
				val zoomChange = event.calculateZoom()

				if (!pastTouchSlop) {
					zoom *= zoomChange

					val centroidSize = event.calculateCentroidSize(useCurrent = false)
					val zoomMotion = abs(1 - zoom) * centroidSize

					if (zoomMotion > touchSlop) {
						pastTouchSlop = true
					}
				}

				if (pastTouchSlop) {
					val centroid = event.calculateCentroid(useCurrent = false)
					if (zoomChange != 1f) {
						onGesture(centroid, zoomChange)
					}
					event.changes.fastForEach {
						if (it.positionChanged()) {
							it.consume()
						}
					}
				}
			}
		} while (!canceled && event.changes.fastAny { it.pressed })
	}
}

@Composable
fun <T> WeekViewContent(
	events: List<WeekViewEvent<T>>,
	modifier: Modifier = Modifier,
	numDays: Int = 5,
	startDate: LocalDate,
	startTime: LocalTime,
	endTime: LocalTime,
	endTimeOffset: Dp,
	hourHeight: Dp,
	hourList: List<TimeGridUnit>,
	indicatorColor: Color,
	pastBackgroundColor: Color,
	futureBackgroundColor: Color,
	/** MEGA Untis: Ferien-/Feiertage und Fehlzeiten einfärben */
	holidayDates: Set<LocalDate> = emptySet(),
	holidayColor: Color = Color.Transparent,
	absences: List<Pair<java.time.LocalDateTime, java.time.LocalDateTime>> = emptyList(),
	absenceColor: Color = Color.Transparent,
	dividerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
	dividerWidth: Float = Stroke.HairlineWidth,
	currentTime: kotlinx.datetime.LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
	sharedTransitionScope: SharedTransitionScope,
	/**
	 * MEGA Untis: Stunden nach und nach (Tag für Tag, ein Tag pro Bild) aufbauen statt alle auf einmal.
	 * Für Nachbarwochen, die im Hintergrund vorbereitet werden – so ruckelt das Wischen nicht.
	 */
	progressive: Boolean = false,
	eventContent: @Composable (event: WeekViewEvent<T>) -> Unit = {
		WeekViewEvent(
			event = it
		)
	}
) {
	// OPTIMIZE: Find a way to arrange events before layout, but calculate minEventWidth to determine maxSimultaneous
	// TODO: Display indicator if there are more events than can be displayed
	//val minEventWidth = 24.dp
	val maxSimultaneous = 100//(dayWidth.toFloat() / minEventWidth.toPx()).toInt()

	// Nur neu anordnen, wenn sich die Stunden wirklich ändern (nicht bei jeder Uhrzeit-Aktualisierung)
	val sortedEvents = remember(events) {
		arrangeEvents(events, maxSimultaneous)
		events.sortedBy(WeekViewEvent<*>::start)
	}

	// MEGA Untis: Festtags-Deko in den Pausen
	val season = LocalMegaSeason.current

	// Anzahl der Tage, deren Stunden schon aufgebaut sind
	var readyDays by remember { mutableIntStateOf(if (progressive) 0 else Int.MAX_VALUE) }
	if (progressive) LaunchedEffect(Unit) {
		// erst ein paar Bilder warten (die sichtbare Woche hat Vorrang), dann ein Tag pro Bild
		repeat(PROGRESSIVE_START_FRAMES) { withFrameNanos { } }
		while (readyDays < numDays) {
			readyDays++
			withFrameNanos { }
		}
		readyDays = Int.MAX_VALUE
	}

	Layout(
		content = {
			sortedEvents.forEach { event ->
				if (readyDays != Int.MAX_VALUE &&
					ChronoUnit.DAYS.between(startDate, event.start.toJavaLocalDateTime().toLocalDate()) >= readyDays
				) return@forEach
				key(event.id) {
					Box(modifier = Modifier.eventData(event)) {
						eventContent(event)
					}
				}
			}
		},
		modifier = modifier
			// eigene Zeichen-Ebene: beim Wischen wird die Woche nur verschoben statt neu gezeichnet
			.graphicsLayer()
			.drawWithContent {
				weekViewBackground(
					numDays = numDays,
					startDate = startDate,
					startTime = startTime,
					hourHeight = hourHeight,
					pastBackgroundColor = pastBackgroundColor,
					futureBackgroundColor = futureBackgroundColor,
					currentTime = currentTime
				)

				weekViewSpecialDays(
					numDays = numDays,
					startDate = startDate,
					startTime = startTime,
					hourHeight = hourHeight,
					holidayDates = holidayDates,
					holidayColor = holidayColor,
					absences = absences,
					absenceColor = absenceColor,
				)

				weekViewContentGrid(
					numDays = numDays,
					startTime = startTime,
					hourHeight = hourHeight,
					hourList = hourList,
					dividerColor = dividerColor,
					dividerWidth = dividerWidth
				)

				if (season != null) weekViewBreakDecor(season, numDays, startTime, hourHeight, hourList)

				drawContent()

				weekViewIndicator(
					numDays = numDays,
					startDate = startDate,
					startTime = startTime,
					hourHeight = hourHeight,
					indicatorColor = indicatorColor,
					currentTime = currentTime
				)
			}
	) { measureables, constraints ->
		val height = constraints.minHeight.coerceAtLeast(
			(ChronoUnit.MINUTES.between(
				startTime,
				endTime
			) / 60f * hourHeight.toPx() + endTimeOffset.toPx()).roundToInt()
		)
		val width = constraints.maxWidth + dividerWidth.toInt()
		val dayWidth = width.toFloat() / numDays
		val placeablesWithEvents = measureables.map { measurable ->
			val event = measurable.parentData as WeekViewEvent<*>
			val eventDurationMinutes =
				ChronoUnit.MINUTES.between(event.start.toJavaLocalDateTime(), event.end.toJavaLocalDateTime())
			val timedHeight = ((eventDurationMinutes / 60f) * hourHeight.toPx()).roundToInt()
			// MEGA Untis: Ferien/Feiertage reichen bis ganz nach unten (auch unter „Zuletzt aktualisiert“)
			val eventHeight = if (event.data == null) {
				val eventTop = (ChronoUnit.MINUTES.between(startTime, event.start.toJavaLocalDateTime().toLocalTime()) /
						60f * hourHeight.toPx()).roundToInt()
				maxOf(timedHeight, height - eventTop)
			} else timedHeight
			val placeable = measurable.measure(
				constraints.copy(
					minWidth = (dayWidth / event.numSimultaneous).toInt(),
					maxWidth = (dayWidth / event.numSimultaneous).toInt(),
					minHeight = eventHeight,
					maxHeight = eventHeight
				)
			)
			Pair(placeable, event)
		}

		layout(width, height) {
			placeablesWithEvents.forEach { (placeable, event) ->
				val eventOffsetMinutes =
					ChronoUnit.MINUTES.between(startTime, event.start.toJavaLocalDateTime().toLocalTime())
				val eventY = ((eventOffsetMinutes / 60f) * hourHeight.toPx()).roundToInt()
				val eventOffsetDays =
					ChronoUnit.DAYS.between(startDate, event.start.toJavaLocalDateTime().toLocalDate())
				val eventOffset = event.offsetSteps * (dayWidth / event.numSimultaneous)
				val eventX = eventOffsetDays * dayWidth + eventOffset
				placeable.place(eventX.toInt(), eventY)
			}
		}
	}
}

/**
 * @param onItemClick Callback on event click. First value contains a list of all simultaneous events
 * (including the clicked one) and second value the index of the actually clicked event.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun <T> WeekView(
	events: Map<Int, List<WeekViewEvent<T>>>,
	holidays: List<WeekViewHoliday>,
	/** MEGA Untis: eigene Fehlzeiten (von–bis) für die Einfärbung im Plan */
	absences: List<Pair<kotlinx.datetime.LocalDateTime, kotlinx.datetime.LocalDateTime>> = emptyList(),
	loading: Boolean? = false,
	weekLogicService: WeekLogicService,
	onPageChange: suspend (pageIndex: Int) -> Unit,
	onReload: suspend (pageIndex: Int) -> Unit,
	onItemClick: (periods: List<T>, startIndex: Int) -> Unit,
	modifier: Modifier = Modifier,
	onZoom: suspend (zoomLevel: Float) -> Unit = {},
	currentTime: kotlinx.datetime.LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
	/** MEGA Untis: Markierung der laufenden / nächsten Stunde */
	highlightMode: LessonHighlightMode = LessonHighlightMode.ON,
	sharedTransitionScope: SharedTransitionScope,
	animatedVisibilityScope: AnimatedVisibilityScope,
	eventContent: @Composable SharedTransitionScope.(event: WeekViewEvent<T>) -> Unit = { event ->
		WeekViewEvent(
			event = event,
			onClick = {
				onItemClick(
					event.simultaneousEvents.toList().mapNotNull { it.data }, event.simultaneousEvents.indexOf(event)
				)
			},
		)
	},
	enableZoomGesture: Boolean = true,
	initialScale: Float = 1f,
	hourHeight: Dp = 72.dp,
	/** Stunden so hoch machen, dass der Plan die ganze Bildschirmhöhe füllt */
	fitToScreen: Boolean = true,
	/** Leere Randstunden (z. B. 9.–12. Stunde ohne Unterricht) ausblenden */
	autoTrimHours: Boolean = false,
	hourList: List<TimeGridUnit> = emptyList(),
	colorScheme: WeekViewColorScheme = WeekViewColorScheme.default(),
	dividerWidth: Float = Stroke.HairlineWidth,
	startTime: kotlinx.datetime.LocalTime = hourList.firstOrNull()?.startTime ?: kotlinx.datetime.LocalTime(6, 0),
	endTime: kotlinx.datetime.LocalTime = hourList.lastOrNull()?.endTime ?: kotlinx.datetime.LocalTime(18, 0),
	endTimeOffset: Dp = 0.dp,
	/** MEGA Untis, neues Design: moderne Stunden-Spalte und Kopfzeile */
	modernStyle: Boolean = false,
	/** MEGA Untis: Wird der Wert erhöht, springt der Plan zur aktuellen Woche */
	scrollToTodayRequest: Int = 0,
	overlayContent: @Composable ((startPadding: Dp) -> Unit)? = null
) {
	val scope = rememberCoroutineScope()
	val verticalScrollState = rememberScrollState()
	var sidebarWidth by rememberSaveable { mutableIntStateOf(0) }
	var headerHeight by remember { mutableIntStateOf(0) }
	var contentHeight by remember { mutableIntStateOf(0) }

	var scale by remember { mutableFloatStateOf(initialScale) }
	val currentTimeState = rememberUpdatedState(currentTime)
	// Gespeicherten Zoom übernehmen (z. B. wenn er in den Einstellungen zurückgesetzt wurde),
	// aber nicht den eigenen, gerade gespeicherten Wert zurückspielen.
	var lastSavedScale by remember { mutableFloatStateOf(initialScale) }
	LaunchedEffect(initialScale) {
		if (abs(initialScale - lastSavedScale) > 0.001f) {
			scale = initialScale
			lastSavedScale = initialScale
		}
	}

	// MEGA Untis: nur die Stunden zeigen, in denen überhaupt Unterricht ist
	// rememberStable: gleiche Stunden = gleiche Liste, damit nicht jede Woche neu aufgebaut wird
	val usedHours = rememberStable(remember(hourList, events, autoTrimHours) {
		if (autoTrimHours) trimToUsedHours(hourList, events.values.flatten()) else hourList
	})
	@Suppress("NAME_SHADOWING")
	val startTime = if (usedHours !== hourList) usedHours.first().startTime else startTime
	@Suppress("NAME_SHADOWING")
	val endTime = if (usedHours !== hourList) usedHours.last().endTime else endTime
	@Suppress("NAME_SHADOWING")
	val hourList = usedHours

	val startPage = Int.MAX_VALUE / 2
	val pagerState = rememberPagerState(initialPage = startPage) { Int.MAX_VALUE }
	val numDays = 5

	val currentOnPageChange by rememberUpdatedState(onPageChange)

	// „Heute“-Knopf: zur aktuellen Woche (weit entfernte Wochen werden übersprungen, nicht alle durchgeblättert)
	LaunchedEffect(scrollToTodayRequest) {
		if (scrollToTodayRequest > 0 && pagerState.currentPage != startPage) pagerState.animateScrollToPage(startPage)
	}

	var datePickerDialog by remember { mutableStateOf(false) }
	var datePickerDialogLastSelection by remember { mutableStateOf<LocalDate>(LocalDate.now()) }

	scale.useDebounce {
		if (abs(it - lastSavedScale) > 0.001f) {
			lastSavedScale = it
			scope.launch { onZoom(it) }
		}
	}

	val earliestEventTime by remember(events, startTime) {
		derivedStateOf {
			events.values
				.asSequence()
				.flatten()
				.filter { it.end.toJavaLocalDateTime().toLocalTime().isBefore(startTime.toJavaLocalTime()) }
				.minByOrNull { it.start.toJavaLocalDateTime().toLocalTime() }?.start?.toJavaLocalDateTime()
				?.toLocalTime()
		}
	}

	val latestEventTime by remember(events, endTime) {
		derivedStateOf {
			events.values
				.asSequence()
				.flatten()
				.filter { it.start.toJavaLocalDateTime().toLocalTime().isAfter(endTime.toJavaLocalTime()) }
				.maxByOrNull { it.end.toJavaLocalDateTime().toLocalTime() }?.end?.toJavaLocalDateTime()?.toLocalTime()
		}
	}

	val startTimeOffsetMinutes by animateIntAsState(
		Duration.between(earliestEventTime ?: startTime.toJavaLocalTime(), startTime.toJavaLocalTime()).toMinutes()
			.coerceAtLeast(0).toInt(),
		label = "startTimeOffsetMinutes"
	)

	val endTimeOffsetMinutes by animateIntAsState(
		Duration.between(endTime.toJavaLocalTime(), latestEventTime ?: endTime.toJavaLocalTime()).toMinutes()
			.coerceAtLeast(0).toInt(),
		label = "endTimeOffsetMinutes"
	)

	val startTimeWithOffset = remember(startTime, startTimeOffsetMinutes) {
		startTime.toJavaLocalTime().minusMinutes(startTimeOffsetMinutes.toLong())
	}

	val endTimeWithOffset = remember(endTime, endTimeOffsetMinutes) {
		endTime.toJavaLocalTime().plusMinutes(endTimeOffsetMinutes.toLong())
	}

	// Stundenplan auf die Bildschirmhöhe strecken, damit die gewählten Stunden genau hineinpassen.
	// Bei sehr vielen Stunden wird eine Mindesthöhe eingehalten (dann kann man scrollen).
	val density = LocalDensity.current
	val scaledHourHeight = remember(contentHeight, startTimeWithOffset, endTimeWithOffset, endTimeOffset, hourHeight, scale) {
		val minutes = Duration.between(startTimeWithOffset, endTimeWithOffset).toMinutes()
		val base = if (fitToScreen && contentHeight > 0 && minutes > 0) with(density) {
			maxOf((contentHeight.toDp() - endTimeOffset) / (minutes / 60f), MIN_FIT_HOUR_HEIGHT)
		} else hourHeight
		base * scale
	}

	with(sharedTransitionScope) {
		// MEGA Untis: mit „Glas-Optik überall“ durchsichtig, der Farbverlauf der Seite scheint durch
		// Liquid Glass in der ganzen App: Die Stunden-Spalte schwebt als Glas über dem Plan. Beim Wischen
		// gleiten die Wochen darunter durch und werden vom Glas gebrochen.
		val backdrop = rememberPageBackdrop().takeIf { modernStyle }
		val sideColumn: @Composable () -> Unit = {
			Column {
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.width(with(LocalDensity.current) { sidebarWidth.toDp() })
						.height(with(LocalDensity.current) { headerHeight.toDp() })
				) {
					if (backdrop != null) CompositionLocalProvider(LocalHeaderBackdrop provides backdrop) {
						MegaBarIconButton(onClick = { datePickerDialog = true }) {
							Icon(
								imageVector = Icons.Outlined.DateRange,
								contentDescription = stringResource(R.string.feature_timetable_weekview_open_datepicker),
								tint = MaterialTheme.colorScheme.primary
							)
						}
					} else IconButton(
						onClick = {
							datePickerDialog = true
						},
						colors = if (modernStyle) IconButtonDefaults.iconButtonColors(
							containerColor = megaSoftFill(0.14f),
							contentColor = MaterialTheme.colorScheme.primary
						) else IconButtonDefaults.iconButtonColors()
					) {
						Icon(
							imageVector = Icons.Outlined.DateRange,
							contentDescription = stringResource(R.string.feature_timetable_weekview_open_datepicker)
						)
					}
				}

				Box {
				// Glas-Kapsel hinter den Stunden; sie endet über der schwebenden Leiste
				if (backdrop != null) Box(
					Modifier
						.matchParentSize()
						.padding(start = 3.dp, end = 2.dp, top = 2.dp, bottom = endTimeOffset)
						.liquidPanel(backdrop, 18.dp, minTint = 0.5f)
				)
				WeekViewSidebar(
					startTime = startTimeWithOffset,
					endTime = endTimeWithOffset,
					hourHeight = scaledHourHeight,
					hourList = hourList,
					modern = modernStyle,
					nowTime = if (modernStyle) currentTime.time else null,
					modifier = Modifier
						.onGloballyPositioned {
							if (it.size.width > 0)
								sidebarWidth = it.size.width
						}
						.then(
							if (backdrop != null) Modifier.drawWithContent {
								clipRect(bottom = size.height - endTimeOffset.toPx()) { this@drawWithContent.drawContent() }
							} else Modifier
						)
						.verticalScroll(verticalScrollState)
						.padding(bottom = endTimeOffset)
				)
				}
			}
		}
		val weeks: @Composable () -> Unit = {
			LaunchedEffect(pagerState) {
				snapshotFlow { pagerState.currentPage - startPage }.collect { page ->
					currentOnPageChange(page)
				}
			}

			// MEGA Untis: aktuelle und nächste Stunde hervorheben
			val lessonHighlights = remember(events, currentTime, highlightMode) {
				val all = events.values.flatten()
				when (highlightMode) {
					LessonHighlightMode.OFF -> emptyMap()
					LessonHighlightMode.ON -> computeLessonHighlights(all, currentTime)
					LessonHighlightMode.DEMO -> demoHighlightTime(all, currentTime)
						?.let { computeLessonHighlights(all, it) }.orEmpty()
				}
			}
			CompositionLocalProvider(
				LocalLessonHighlights provides lessonHighlights,
				// Uhrzeit nur beim Zeichnen lesen: der Fortschritt der laufenden Stunde wird neu gezeichnet,
				// ohne alle Stunden alle 10 Sekunden neu aufzubauen
				LocalWeekViewTime provides currentTimeState,
				LocalHomeworkBadgeColor provides colorScheme.homeworkBadgeColor,
			) {
				// Nachbarwochen vorbereiten, damit das Wischen flüssig bleibt
				// Mit Glas-Spalte reicht der Plan bis zum linken Rand. Der Abstand zwischen den Wochen ist genau so
				// breit wie die Spalte: in Ruhe liegt nichts darunter, nur beim Wischen zieht der Plan durch.
				val side = if (backdrop != null) with(density) { sidebarWidth.toDp() } else 0.dp
				HorizontalPager(
					state = pagerState,
					beyondViewportPageCount = 1,
					contentPadding = PaddingValues(start = side),
					pageSpacing = if (backdrop != null) side + 4.dp else 0.dp,
					modifier = Modifier.pageBackdrop(backdrop)
				) { index ->
					val pageOffset = index - startPage
					val visibleStartDate =
						weekLogicService.currentWeekStartDate().plusWeeks(pageOffset.toLong()) // 1 = Monday, 7 = Sunday

					Column {
						WeekViewHeader(
							startDate = visibleStartDate,
							currentDate = currentTime.toJavaLocalDateTime().toLocalDate(),
							numDays = numDays,
							modern = modernStyle,
							modifier = Modifier
								.onGloballyPositioned { headerHeight = it.size.height }
								.then(
									// Wochentage auf einer eigenen Glas-Kapsel
									if (backdrop != null) Modifier.padding(start = 2.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
										.glassCard(RoundedCornerShape(18.dp), panel = true)
									else Modifier
								)
						)

						if (hourList.isNotEmpty()) {
							var isRefreshing by remember { mutableStateOf(false) }
							val pullRefreshState =
								rememberWeekViewPullToRefreshState()
							val onRefresh: () -> Unit = {
								isRefreshing = true
								scope.launch {
									onReload(pageOffset)
									pullRefreshState.snapTo(0f)
									isRefreshing = false
								}
							}

							val holidayEvents = remember(holidays, visibleStartDate, startTime, endTime) {
								val weekStart = visibleStartDate.toKotlinLocalDate()
								val weekEnd = visibleStartDate.plusDays(numDays.toLong() - 1).toKotlinLocalDate()
								holidays.filter { holiday ->
									!visibleStartDate.isAfter(holiday.end.toJavaLocalDate()) && visibleStartDate.plusDays(
										numDays.toLong()
									)
										.isAfter(holiday.start.toJavaLocalDate())
								}
									// Pro Tag nur ein Eintrag (längster Zeitraum gewinnt, z. B. Ferien vor einzelnem Feiertag)
									.sortedByDescending { it.end.toEpochDays() - it.start.toEpochDays() }
									// nur die Tage dieser Woche – sonst ragen Ferientage in die Nachbarwochen hinein
									.flatMap { holiday ->
										(maxOf(holiday.start, weekStart)..minOf(holiday.end, weekEnd)).map { date -> date to holiday }
									}
									.distinctBy { (date, _) -> date }
									.map { (date, it) ->
										WeekViewEvent<T>(
											id = HOLIDAY_ID_BASE + date.toEpochDays(), // eindeutig, damit sich Übergänge nicht vermischen
											title = it.title,
											eventStyle = it.colorScheme,
											start = date.atTime(startTime),
											end = date.atTime(endTime),
											holidayTheme = if (it.decorated) HolidayTheme.forName(it.title.toString()) else null
										)
									}
							}

							// MEGA Untis: Ferientage und Fehlzeiten dieser Woche für die Hintergrundfarben
							val holidayDates = remember(holidayEvents) {
								holidayEvents.map { it.start.date.toJavaLocalDate() }.toSet()
							}
							val weekAbsences = remember(absences, visibleStartDate, numDays) {
								val weekEnd = visibleStartDate.plusDays(numDays.toLong())
								absences
									.map { (from, to) -> from.toJavaLocalDateTime() to to.toJavaLocalDateTime() }
									.filter { (from, to) -> from.toLocalDate().isBefore(weekEnd) && !to.toLocalDate().isBefore(visibleStartDate) }
							}

							val weekEvents = events.getOrDefault(pageOffset, emptyList())
							val pageEvents = remember(weekEvents, holidayEvents) { weekEvents + holidayEvents }

							// Box statt Column: Beim Ziehen rutscht der Plan nur nach unten (verschoben, nicht verkleinert),
							// darüber erscheint der Aktualisieren-Balken. So wird nichts neu vermessen oder umgebaut.
							val pullOffset = remember { mutableStateOf(0.dp) }
							Box(
								modifier = Modifier
									.background(megaScreenColor(MaterialTheme.colorScheme.surfaceContainerLowest))
									.pullToRefresh(
										state = pullRefreshState,
										enabled = verticalScrollState.value == 0, // Prevent refreshing when flinging to top
										isRefreshing = isRefreshing,
										onRefresh = onRefresh
									)
							) {

								// Nicht sichtbare (vorbereitete) Wochen bauen sich nach und nach auf
								val progressive = remember { index != pagerState.currentPage }
								WeekViewContent(
									// Potential improvement: Map the event list by individual days to reduce the number of events passed to be rendered
									events = pageEvents,
									progressive = progressive,
									eventContent = { sharedTransitionScope.eventContent(it) },
									currentTime = currentTime,
									startDate = visibleStartDate,
									numDays = numDays,
									startTime = startTimeWithOffset,
									endTime = endTimeWithOffset,
									endTimeOffset = endTimeOffset,
									hourHeight = scaledHourHeight,
									hourList = hourList,
									dividerWidth = dividerWidth,
									indicatorColor = colorScheme.indicatorColor,
									pastBackgroundColor = colorScheme.pastBackgroundColor,
									futureBackgroundColor = colorScheme.futureBackgroundColor,
									holidayDates = holidayDates,
									holidayColor = colorScheme.holidayBackgroundColor,
									absences = weekAbsences,
									absenceColor = colorScheme.absenceBackgroundColor,
									sharedTransitionScope = sharedTransitionScope,
									modifier = Modifier
										.fillMaxHeight()
										.onGloballyPositioned { contentHeight = it.size.height }
										.graphicsLayer { translationY = pullOffset.value.toPx() }
										.conditional(enableZoomGesture) {
											pointerInput(Unit) {
												detectZoomGesture { centroid, zoom ->
													val oldScale = scale
													// Constrain min/max zoom
													scale = (scale * zoom).coerceIn(0.75f..2f)

													// Don't move scroll position if no effective zoom occurred
													val actualZoom = scale / oldScale
													val scrollY = verticalScrollState.value * actualZoom

													// Center zooming around gesture origin
													val scrollOffset = (zoom - 1) * (scrollY - centroid.y)

													scope.launch {
														verticalScrollState.scrollTo(scrollY.roundToInt() - scrollOffset.roundToInt())
													}
												}
											}
										}
										.verticalScroll(verticalScrollState)
								)

								WeekViewPullRefreshIndicator(
									refreshing = loading ?: isRefreshing,
									state = pullRefreshState,
									offsetState = pullOffset,
									modifier = Modifier
										.fillMaxWidth()
								)
							}
						}
					}
				}
			}
		}
		val background = modifier.background(megaScreenColor(MaterialTheme.colorScheme.surfaceContainer))
		if (backdrop != null) Box(background) {
			weeks()
			sideColumn()
		} else Row(background) {
			sideColumn()
			weeks()
		}
	}

	with(LocalDensity.current) {
		overlayContent?.invoke(sidebarWidth.toDp())
	}

	if (datePickerDialog)
		DatePickerDialog(
			initialSelection = datePickerDialogLastSelection,
			onDismiss = { datePickerDialog = false }
		) {
			datePickerDialog = false
			datePickerDialogLastSelection = it

			scope.launch {
				val targetPage = (startPage + pageIndexForDate(date = it.toKotlinLocalDate())).toInt()
				pagerState.animateScrollToPage(targetPage)
			}
		}
}

/** Mindesthöhe einer Stunde beim Anpassen an den Bildschirm */
private val MIN_FIT_HOUR_HEIGHT = 40.dp

/** So viele Bilder wartet eine Nachbarwoche, bevor sie ihre Stunden aufbaut */
private const val PROGRESSIVE_START_FRAMES = 3

/**
 * Schneidet leere Stunden am Anfang und Ende ab. Gibt dieselbe Liste zurück, wenn nichts zu kürzen ist.
 */
internal fun <T> trimToUsedHours(hours: List<TimeGridUnit>, events: List<WeekViewEvent<T>>): List<TimeGridUnit> {
	if (hours.isEmpty() || events.isEmpty()) return hours
	val times = events.map { it.start.time to it.end.time }
	fun used(h: TimeGridUnit) = times.any { (s, e) -> e > h.startTime && s < h.endTime }
	val first = hours.indexOfFirst(::used)
	val last = hours.indexOfLast(::used)
	if (first < 0 || (first == 0 && last == hours.lastIndex)) return hours
	return hours.subList(first, last + 1)
}

data class WeekViewColorScheme(
	val pastBackgroundColor: Color,
	val futureBackgroundColor: Color,
	val indicatorColor: Color,
	/** MEGA Untis: Farbe des Hausaufgaben-Hauses */
	val homeworkBadgeColor: Color = Color(0xFFFFC400),
	/** MEGA Untis: Hintergrund von Ferien- und Feiertagen (durchsichtig = wie bisher) */
	val holidayBackgroundColor: Color = Color.Transparent,
	/** MEGA Untis: Hintergrund der Zeiten, in denen man gefehlt hat (durchsichtig = aus) */
	val absenceBackgroundColor: Color = Color.Transparent,
) {
	companion object {
		fun default(): WeekViewColorScheme {
			return WeekViewColorScheme(
				pastBackgroundColor = Color(0x40808080),
				futureBackgroundColor = Color.Transparent,
				indicatorColor = Color.White
			)
		}
	}
}

/*@Preview(showBackground = true)
@Composable
fun WeekViewPreview() {
	WeekViewCompose(
		preferences = rememberWeekViewPreferences(),
		loadItems = { _, _, _ -> }
	)
}*/


/** IDs für Ferien-Einträge (weit weg von echten und Vorschau-IDs) */
private const val HOLIDAY_ID_BASE = Long.MIN_VALUE / 2

/** Liefert den vorherigen Wert, solange der neue inhaltlich gleich ist (verhindert unnötiges Neuaufbauen) */
@Composable
private fun <V> rememberStable(value: V): V {
	val holder = remember { arrayOfNulls<Any?>(1).also { it[0] = value } }
	@Suppress("UNCHECKED_CAST")
	if (holder[0] != value) holder[0] = value
	@Suppress("UNCHECKED_CAST")
	return holder[0] as V
}
