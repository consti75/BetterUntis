package com.sapuseven.untis.feature.timetable.weekview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.isSpecified
import com.sapuseven.untis.feature.timetable.R
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontStyle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.sapuseven.untis.core.ui.common.ifNotNull
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

sealed class EventStyle(
	private val colorForScheme: (ColorScheme) -> Color,
	private val textStyleForScheme: (ColorScheme) -> TextStyle,
	private var textStyleOverride: TextStyle? = null
) {
	object Transparent : EventStyle({ Color.Transparent }, { TextStyle(color = it.onSurface) })
	object ThemePrimary : EventStyle({ it.primary }, { TextStyle(color = it.onPrimary) })
	object ThemeSecondary : EventStyle({ it.secondary }, { TextStyle(color = it.onSecondary) })
	object ThemeTertiary : EventStyle({ it.tertiary }, { TextStyle(color = it.onTertiary) })
	object ThemeError : EventStyle({ it.error }, { TextStyle(color = it.onError) })

	data class Custom(val color: Color, val textStyle: TextStyle? = null) : EventStyle(
		colorForScheme = { color },
		textStyleForScheme = {
			textStyle ?: TextStyle(
				color = if (
					ColorUtils.calculateContrast(Color.Black.toArgb(), color.toArgb()) >
					ColorUtils.calculateContrast(Color.White.toArgb(), color.toArgb())
				) Color.Black else Color.White
			)
		}
	)

	/**
	 * Blasse Variante einer Farbe (für Vorschau-Stunden): mit der Hintergrundfarbe gemischt,
	 * damit die Farbe deckend bleibt und der Kontrast berechnet werden kann.
	 */
	class Dimmed(private val base: (ColorScheme) -> Color) : EventStyle(
		colorForScheme = { scheme -> lerp(base(scheme), scheme.surface, DIM_FRACTION) },
		textStyleForScheme = { scheme ->
			val c = lerp(base(scheme), scheme.surface, DIM_FRACTION)
			TextStyle(
				color = if (
					ColorUtils.calculateContrast(Color.Black.toArgb(), c.toArgb()) >
					ColorUtils.calculateContrast(Color.White.toArgb(), c.toArgb())
				) Color.Black else Color.White,
				fontStyle = FontStyle.Italic
			)
		}
	)

	fun withTextStyle(textStyle: TextStyle): EventStyle {
		textStyleOverride = textStyle
		return this
	}

	@Composable
	fun color() = colorForScheme(MaterialTheme.colorScheme)

	companion object {
		private const val DIM_FRACTION = com.sapuseven.untis.core.ui.timetable.TimetableColorDefaults.PROJECTED_DIM_FRACTION
	}

	@Composable
	fun pastColor() = color().copy(alpha = color().alpha * .7f)

	@Composable
	fun textStyle() = textStyleForScheme(MaterialTheme.colorScheme) + (textStyleOverride ?: TextStyle())
}

data class WeekViewEvent<T>(
	var id: Long,
	var title: CharSequence,
	var top: CharSequence = "",
	var bottom: CharSequence = "",
	var eventStyle: EventStyle,
	var start: LocalDateTime,
	var end: LocalDateTime,
	val data: T? = null,
	/** Bild-Thema für Ferientage (`null` = nur Text) */
	val holidayTheme: HolidayTheme? = null,
	/** MEGA Untis: in dieser Stunde ist eine Hausaufgabe fällig (kleines Haus) */
	val hasHomework: Boolean = false,
) {
	var numSimultaneous: Int = 1 // relative width is determined by 1/x
	var offsetSteps: Int = 0 // x-offset in multiples of width
	var simultaneousEvents = mutableSetOf<WeekViewEvent<T>>()
}

data class WeekViewHoliday(
	var title: CharSequence,
	var colorScheme: EventStyle,
	var start: LocalDate,
	var end: LocalDate,
	/** Mit Bildern (Geschenke, Sonne …) statt nur dem Namen */
	var decorated: Boolean = false,
)

@Composable
fun <T> WeekViewEvent(
	event: WeekViewEvent<T>,
	modifier: Modifier = Modifier,
	currentTime: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
	innerPadding: Dp = 2.dp,
	onClick: (() -> Unit)? = null,
) {
	val textMeasurer = rememberTextMeasurer()
	val eventStyle = LocalWeekViewEventStyle.current
	val outerPadding = eventStyle.padding.dp

	val color = event.eventStyle.color()
	val pastColor = event.eventStyle.pastColor()
	val textStyle = event.eventStyle.textStyle()

	val isFullDayEvent = event.data == null

	val holidayTextStyle = MaterialTheme.typography.bodyLarge + eventStyle.lessonNameStyle
	val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

	Box(
		modifier = Modifier
			.fillMaxSize()
			.padding(outerPadding)
			.then(modifier)
			.clip(RoundedCornerShape(eventStyle.cornerRadius.dp))
			.drawBehind {
				if (!isFullDayEvent) {
					drawVerticalSplitRect(
						pastColor,
						color,
						topLeft = Offset(-outerPadding.toPx(), -outerPadding.toPx()),
						size = Size(size.width + outerPadding.toPx() * 2, size.height + outerPadding.toPx() * 2),
						division = ((currentTime.seconds() - event.start.seconds()).toFloat() /
								(event.end.seconds() - event.start.seconds()).toFloat()).coerceIn(0f, 1f)
					)
				}
			}
			.drawWithContent {
				if (isFullDayEvent) event.holidayTheme?.let { theme ->
					val textSize = textMeasurer.measure(event.title.asAnnotatedString(), holidayTextStyle)
					val textTop = (size.width - textSize.size.height) / 2
					drawHolidayArt(theme, event.start.date.toEpochDays().toLong(), textTop, textTop + textSize.size.width, isDark)
				}
				drawContent()
				if (isFullDayEvent) {
					val textSize = textMeasurer.measure(event.title.asAnnotatedString(), holidayTextStyle)

					rotate(90f, Offset(0f, 0f)) {
						translate((size.width - textSize.size.height) / 2, -(size.width + textSize.size.height) / 2) {
							drawText(
								textMeasurer,
								text = event.title.asAnnotatedString(),
								style = holidayTextStyle + textStyle,
								overflow = TextOverflow.Visible,
								softWrap = false
							)
						}
					}
				}
			}
			.ifNotNull(onClick) {
				if (event.data != null) {
					clickable(onClick = it)
				} else this
			}
			.padding(horizontal = innerPadding)
	) {
		if (!isFullDayEvent) {
			// Oben Lehrkraft, unten Raum, dazwischen der Fachname mit dem restlichen Platz (MEGA Untis)
			Column(Modifier.fillMaxSize()) {
				Text(
					text = event.top.asAnnotatedString(),
					style = MaterialTheme.typography.bodySmall + eventStyle.lessonInfoStyle + textStyle,
					textAlign = if (eventStyle.lessonInfoCentered) TextAlign.Center else TextAlign.Start,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier
						.fillMaxWidth()
						.padding(end = if (event.hasHomework) 18.dp else 0.dp)
				)

				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.fillMaxWidth()
						.weight(1f)
				) {
					val title = event.title.asAnnotatedString()
					val titleStyle = MaterialTheme.typography.bodyLarge + eventStyle.lessonNameStyle + textStyle
					val titleSize = titleStyle.fontSize.takeIf { it.isSpecified } ?: 16.sp
					// Mehrere Wörter ("Politik und Wirtschaft") oder sehr lange Wörter dürfen auf zwei Zeilen
					val words = title.text.split(' ', '\n').filter { it.isNotBlank() }
					val longWord = words.any { it.length >= LONG_WORD }
					val twoLines = words.size > 1 || longWord
					Text(
						text = title,
						style = titleStyle.copy(
							hyphens = if (longWord) Hyphens.Auto else Hyphens.None,
							lineBreak = LineBreak.Heading,
							lineHeight = titleSize * 1.1f,
						),
						textAlign = TextAlign.Center,
						maxLines = if (twoLines) 2 else 1,
						// Lange Namen werden kleiner statt abgeschnitten – aber nur so viel wie nötig
						autoSize = TextAutoSize.StepBased(
							minFontSize = minOf(MIN_TITLE_SP, titleSize.value).sp,
							maxFontSize = titleSize,
							stepSize = 0.5.sp
						),
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.fillMaxWidth()
					)
				}

				val bottomStyle = MaterialTheme.typography.bodySmall + eventStyle.lessonInfoStyle + textStyle
				Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
					Text(
						text = event.bottom.asAnnotatedString(),
						style = bottomStyle,
						textAlign = if (eventStyle.lessonInfoCentered) TextAlign.Center else TextAlign.End,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
				}
			}
			if (event.hasHomework) HomeworkBadge(Modifier.align(Alignment.TopEnd))
		}
	}
}

/**
 * Auffälliges Haus-Symbol für fällige Hausaufgaben (MEGA Untis):
 * kräftiger gelber Kreis mit weißem Rand – sticht auf jeder Fachfarbe heraus.
 */
@Composable
private fun HomeworkBadge(modifier: Modifier = Modifier) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.padding(top = 2.dp)
			.size(18.dp)
			.shadow(3.dp, CircleShape)
			.background(Color(0xFFFFC400), CircleShape)
			.border(1.5.dp, Color.White, CircleShape)
	) {
		Icon(
			painter = painterResource(R.drawable.infocenter_homework),
			contentDescription = stringResource(R.string.feature_timetable_mega_homework_icon),
			tint = Color(0xFF3E2A00),
			modifier = Modifier.size(12.dp)
		)
	}
}

/** Ab dieser Länge darf ein einzelnes Wort mit Bindestrich getrennt werden */
private const val LONG_WORD = 13

/** Kleinste Schriftgröße für den Fachnamen */
private const val MIN_TITLE_SP = 10f

private fun CharSequence.asAnnotatedString(): AnnotatedString = let {
	it as? AnnotatedString ?: AnnotatedString(it.toString())
}

private fun LocalDateTime.seconds(zone: TimeZone = TimeZone.currentSystemDefault()) =
	toInstant(zone).epochSeconds

@Preview(showBackground = true)
@Composable
fun EventPreview() {
	WeekViewStyle {
		WeekViewEvent(
			event = WeekViewEvent(
				id = 1,
				title = "Test",
				eventStyle = EventStyle.ThemePrimary,
				start = LocalDateTime.parse("2021-05-18T09:00:00"),
				end = LocalDateTime.parse("2021-05-18T11:00:00"),
				top = "This is a",
				bottom = "event",
				data = "test",
			),
			currentTime = LocalDateTime.parse("2021-05-18T09:30:00"),
			modifier = Modifier.sizeIn(maxHeight = 64.dp, maxWidth = 72.dp)
		)
	}
}

@Preview(showBackground = true)
@Composable
fun EventStyledPreview() {
	WeekViewStyle(
		weekViewEventStyle = WeekViewEventStyle(
			padding = 4,
			cornerRadius = 8,
			lessonNameStyle = MaterialTheme.typography.bodyLarge,
			lessonInfoStyle = MaterialTheme.typography.bodySmall,
			lessonInfoCentered = true,
		)
	) {
		WeekViewEvent(
			event = WeekViewEvent(
				id = 1,
				title = "Styled",
				eventStyle = EventStyle.ThemeTertiary,
				start = LocalDateTime.parse("2021-05-18T09:00:00"),
				end = LocalDateTime.parse("2021-05-18T11:00:00"),
				top = "This is a",
				bottom = "event",
				data = "test",
			),
			currentTime = LocalDateTime.parse("2021-05-18T10:30:00"),
			modifier = Modifier.sizeIn(maxHeight = 64.dp, maxWidth = 72.dp)
		)
	}
}

@Preview(showBackground = true)
@Composable
fun HolidayEventPreview() {
	WeekViewStyle {
		WeekViewEvent(
			event = WeekViewEvent<Nothing>(
				id = 1,
				title = "Test Holiday",
				eventStyle = EventStyle.Transparent,
				start = LocalDateTime.parse("2021-05-18T00:00:00"),
				end = LocalDateTime.parse("2021-05-18T23:59:59"),
			),
			modifier = Modifier.sizeIn(maxHeight = 192.dp, maxWidth = 72.dp)
		)
	}
}
