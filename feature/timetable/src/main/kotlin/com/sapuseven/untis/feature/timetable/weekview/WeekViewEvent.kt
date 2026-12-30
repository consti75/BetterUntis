package com.sapuseven.untis.feature.timetable.weekview

import com.sapuseven.untis.core.ui.mega.liquidRim
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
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
import com.sapuseven.untis.core.ui.mega.LocalMegaBarState
import com.sapuseven.untis.core.ui.mega.megaSeasonCap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
		textStyleForScheme = { scheme ->
			textStyle ?: TextStyle(color = readableOn(color, scheme))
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
				color = readableOn(c, scheme),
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
		/**
		 * Schwarz oder Weiß, je nachdem, was auf [color] besser lesbar ist.
		 * Durchsichtige Farben werden vorher über den Hintergrund gemischt –
		 * ColorUtils.calculateContrast stürzt sonst bei nicht deckendem Hintergrund ab.
		 */
		fun readableOn(color: Color, scheme: ColorScheme): Color {
			val opaque = if (color.alpha < 1f) color.compositeOver(scheme.surface.copy(alpha = 1f)) else color
			return if (
				ColorUtils.calculateContrast(Color.Black.toArgb(), opaque.toArgb()) >
				ColorUtils.calculateContrast(Color.White.toArgb(), opaque.toArgb())
			) Color.Black else Color.White
		}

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
	/** MEGA Untis: eigene Notiz zu dieser Stunde (kleines Notiz-Symbol) */
	val hasNote: Boolean = false,
	/** MEGA Untis: entfällt – wird nicht als „jetzt“/„nächste“ markiert */
	val cancelled: Boolean = false,
	/** MEGA Untis: eigenes Fach-Bild als Hintergrund (Dateipfad) statt der Farbe */
	val backgroundImage: String? = null,
	/** MEGA Untis: Bild aufhellen (Vorschau-Stunden) */
	val dimmed: Boolean = false,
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
	/** Feste Uhrzeit (Vorschau); sonst kommt sie aus [LocalWeekViewTime] und wird nur beim Zeichnen gelesen */
	currentTime: LocalDateTime? = null,
	innerPadding: Dp = 2.dp,
	onClick: (() -> Unit)? = null,
) {
	val textMeasurer = rememberTextMeasurer()
	val timeState = LocalWeekViewTime.current
	val eventStyle = LocalWeekViewEventStyle.current
	val outerPadding = eventStyle.padding.dp
	// Liquid Glass in der ganzen App: Stunden sind Kacheln aus farbigem Glas mit runden Ecken
	val liquid = LocalMegaDesign.current.liquidAll
	val corner = if (liquid) maxOf(eventStyle.cornerRadius, LIQUID_CORNER).dp else eventStyle.cornerRadius.dp
	val tile = RoundedCornerShape(corner)

	val color = event.eventStyle.color()
	val pastColor = event.eventStyle.pastColor()
	val textStyle = event.eventStyle.textStyle()

	val isFullDayEvent = event.data == null

	val holidayTextStyle = MaterialTheme.typography.bodyLarge + eventStyle.lessonNameStyle
	val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

	// MEGA Untis: eigenes Fach-Bild
	val image = rememberSubjectImage(if (isFullDayEvent) null else event.backgroundImage)
	val dimColor = MaterialTheme.colorScheme.surface

	// MEGA Untis: aktuelle / nächste Stunde
	val highlight = if (isFullDayEvent) null else LocalLessonHighlights.current[event.id]
	val accent = textStyle.color.takeIf { it.isSpecified } ?: Color.White
	// Liegt eine Seite über dem Plan, pausiert das Pulsieren (spart Akku, der Plan ist ja verdeckt)
	val pulse = if (highlight == LessonHighlight.NOW && LocalMegaBarState.current.let { !it.pageOverlay && !it.overlayOpen }) {
		rememberInfiniteTransition(label = "nowPulse").animateFloat(
			initialValue = 0.45f,
			targetValue = 1f,
			animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
			label = "nowPulseAlpha"
		)
	} else null

	Box(
		modifier = Modifier
			.fillMaxSize()
			.padding(outerPadding)
			.then(modifier)
			// MEGA Untis: Schneehaube (Weihnachten) bzw. Konfetti (Silvester) auf jeder Stunde
			.then(if (isFullDayEvent) Modifier else Modifier.megaSeasonCap(corner))
	) {
	Box(
		modifier = Modifier
			.matchParentSize()
			// eigene Zeichen-Ebene je Stunde: Bild und Ferien-Bilder werden nur einmal gezeichnet
			.graphicsLayer()
			.clip(tile)
			.drawBehind {
				if (!isFullDayEvent) {
					val currentTime = currentTime ?: timeState?.value
						?: Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
					drawVerticalSplitRect(
						pastColor,
						color,
						topLeft = Offset(-outerPadding.toPx(), -outerPadding.toPx()),
						size = Size(size.width + outerPadding.toPx() * 2, size.height + outerPadding.toPx() * 2),
						division = ((currentTime.seconds() - event.start.seconds()).toFloat() /
								(event.end.seconds() - event.start.seconds()).toFloat()).coerceIn(0f, 1f)
					)
					image?.let { bitmap ->
						drawCropped(bitmap)
						if (event.dimmed) drawRect(dimColor.copy(alpha = 0.45f))
						// leichter Schleier oben und unten, damit die Schrift lesbar bleibt
						drawRect(IMAGE_SCRIM)
						// Vergangener Teil der Stunde etwas dunkler (wie bei Farben)
						val past = ((currentTime.seconds() - event.start.seconds()).toFloat() /
								(event.end.seconds() - event.start.seconds()).toFloat()).coerceIn(0f, 1f)
						if (past > 0f) drawRect(Color.Black.copy(alpha = 0.3f), size = Size(size.width, size.height * past))
					}
				}
			}
			.then(if (liquid) Modifier.liquidRim(tile, onColor = true) else Modifier)
			.drawWithCache {
				if (!isFullDayEvent) return@drawWithCache onDrawWithContent { drawContent() }
				// Ferien: Name nur einmal vermessen (nicht bei jedem Bild), danach nur noch zeichnen
				val title = event.title.asAnnotatedString()
				val holidayLayout = textMeasurer.measure(
					title,
					style = holidayTextStyle + textStyle,
					overflow = TextOverflow.Visible,
					softWrap = false
				)
				val textTop = (size.width - holidayLayout.size.height) / 2
				onDrawWithContent {
					event.holidayTheme?.let { theme ->
						drawHolidayArt(theme, event.start.date.toEpochDays().toLong(), textTop, textTop + holidayLayout.size.width, isDark)
					}
					drawContent()
					rotate(90f, Offset(0f, 0f)) {
						translate((size.width - holidayLayout.size.height) / 2, -(size.width + holidayLayout.size.height) / 2) {
							drawText(holidayLayout)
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
						.padding(end = (if (event.hasHomework) 18.dp else 0.dp) + (if (event.hasNote) 18.dp else 0.dp))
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
					highlight?.takeIf { LocalHighlightBadges.current }?.let { HighlightPill(it, accent = accent, background = color) }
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
			if (event.hasNote) NoteBadge(Modifier.align(Alignment.TopEnd).padding(end = if (event.hasHomework) 20.dp else 0.dp))
		}
	}

	// Umrandung als eigene Ebene: das Pulsieren ändert nur die Deckkraft dieser Ebene,
	// statt die ganze Woche jedes Bild neu zeichnen zu lassen
	highlight?.let { h ->
		Box(
			Modifier
				.matchParentSize()
				.graphicsLayer {
					alpha = if (h == LessonHighlight.NOW) pulse?.value ?: 1f else 0.85f
				}
				.drawBehind {
					val strokeWidth = (if (h == LessonHighlight.NOW) 3.dp else 2.dp).toPx()
					val radius = (corner.toPx() - strokeWidth / 2).coerceAtLeast(0f)
					drawRoundRect(
						color = accent,
						topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
						size = Size(size.width - strokeWidth, size.height - strokeWidth),
						cornerRadius = CornerRadius(radius, radius),
						style = Stroke(
							width = strokeWidth,
							pathEffect = if (h == LessonHighlight.NEXT)
								PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
							else null
						)
					)
				}
		)
	}
	}
}

/** Mindest-Rundung der Stunden mit Liquid Glass in der ganzen App */
private const val LIQUID_CORNER = 11

/** leichter Schleier oben und unten (relativ zur Größe, daher nur einmal angelegt) */
private val IMAGE_SCRIM = Brush.verticalGradient(
	0f to Color.Black.copy(alpha = 0.45f),
	0.35f to Color.Black.copy(alpha = 0.15f),
	0.65f to Color.Black.copy(alpha = 0.15f),
	1f to Color.Black.copy(alpha = 0.5f),
)

/** Bild wie ContentScale.Crop zeichnen: füllt die Fläche, mittig, überstehende Ränder abgeschnitten */
private fun DrawScope.drawCropped(image: ImageBitmap) {
	if (image.width <= 0 || image.height <= 0 || size.width <= 0f || size.height <= 0f) return
	val scale = maxOf(size.width / image.width, size.height / image.height)
	val srcW = (size.width / scale).roundToInt().coerceIn(1, image.width)
	val srcH = (size.height / scale).roundToInt().coerceIn(1, image.height)
	drawImage(
		image = image,
		srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
		srcSize = IntSize(srcW, srcH),
		dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
		filterQuality = FilterQuality.Low,
	)
}

/** MEGA Untis: Markierung der Stunde, die gerade läuft bzw. als Nächstes kommt */
enum class LessonHighlight { NOW, NEXT }

/** Markierung aus, an oder im Testmodus (simulierte Uhrzeit) */
enum class LessonHighlightMode { OFF, ON, DEMO }

/**
 * Testmodus: tut so, als liefe gerade die zweite Stunde des nächsten Schultags (ab heute) –
 * so sieht man „JETZT“ und „NÄCHSTE“ auch nach der Schule oder am Wochenende.
 */
fun <T> demoHighlightTime(events: Collection<WeekViewEvent<T>>, now: LocalDateTime): LocalDateTime? {
	val lessons = events.filter { it.data != null && !it.cancelled }
	if (lessons.isEmpty()) return null
	val days = lessons.map { it.start.date }.distinct().sorted()
	val day = days.firstOrNull { it >= now.date } ?: days.last()
	val starts = lessons.filter { it.start.date == day }.map { it.start }.distinct().sorted()
	val pick = starts.getOrElse(1) { starts.first() }
	val seconds = (pick.time.toSecondOfDay() + 5 * 60).coerceAtMost(24 * 3600 - 1)
	return LocalDateTime(pick.date, kotlinx.datetime.LocalTime.fromSecondOfDay(seconds))
}

/** Aktuelle Uhrzeit als State – wird von den Stunden nur beim Zeichnen gelesen */
val LocalWeekViewTime = staticCompositionLocalOf<State<LocalDateTime>?> { null }

/** Schild „JETZT“/„NÄCHSTE“ in der Stunde zeigen (sonst nur der Rahmen) */
val LocalHighlightBadges = staticCompositionLocalOf { true }

/** Farbe des Hausaufgaben-Hauses (einstellbar) */
val LocalHomeworkBadgeColor = staticCompositionLocalOf { Color(0xFFFFC400) }

/** Markierungen nach Event-ID, bereitgestellt von der Wochenansicht */
val LocalLessonHighlights = compositionLocalOf<Map<Long, LessonHighlight>> { emptyMap() }

/**
 * Bestimmt die laufende(n) Stunde(n) und die als Nächstes beginnende(n) Stunde(n) von heute.
 * Entfallene Stunden und Ferien zählen nicht.
 */
fun <T> computeLessonHighlights(events: Collection<WeekViewEvent<T>>, now: LocalDateTime): Map<Long, LessonHighlight> {
	val today = events.filter { it.data != null && !it.cancelled && it.start.date == now.date }
	if (today.isEmpty()) return emptyMap()
	val result = mutableMapOf<Long, LessonHighlight>()
	today.filter { it.start <= now && now < it.end }.forEach { result[it.id] = LessonHighlight.NOW }
	val upcoming = today.filter { it.start > now && it.id !in result }
	upcoming.minOfOrNull { it.start }?.let { nextStart ->
		upcoming.filter { it.start == nextStart }.forEach { result[it.id] = LessonHighlight.NEXT }
	}
	return result
}

@Composable
private fun HighlightPill(highlight: LessonHighlight, accent: Color, background: Color) {
	val now = highlight == LessonHighlight.NOW
	val shape = RoundedCornerShape(50)
	Text(
		text = stringResource(if (now) R.string.feature_timetable_mega_now else R.string.feature_timetable_mega_next),
		style = TextStyle(
			fontSize = 8.sp,
			lineHeight = 10.sp,
			fontWeight = FontWeight.Black,
			letterSpacing = 0.4.sp,
			color = if (now) background.copy(alpha = 1f) else accent,
		),
		maxLines = 1,
		softWrap = false,
		modifier = Modifier
			.padding(end = 3.dp)
			.then(
				if (now) Modifier.background(accent, shape)
				else Modifier.border(1.dp, accent, shape)
			)
			.padding(horizontal = 4.dp, vertical = 1.dp)
	)
}

/**
 * Auffälliges Haus-Symbol für fällige Hausaufgaben (MEGA Untis):
 * kräftiger gelber Kreis mit weißem Rand – sticht auf jeder Fachfarbe heraus.
 */
@Composable
private fun HomeworkBadge(modifier: Modifier = Modifier) {
	val badgeColor = LocalHomeworkBadgeColor.current
	// Symbol dunkel auf hellen Farben, weiß auf dunklen
	val iconColor = if (badgeColor.luminance() > 0.45f) Color(0xFF3E2A00) else Color.White
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.padding(top = 2.dp)
			.size(18.dp)
			.shadow(3.dp, CircleShape)
			.background(badgeColor, CircleShape)
			.border(1.5.dp, Color.White, CircleShape)
	) {
		Icon(
			painter = painterResource(R.drawable.infocenter_homework),
			contentDescription = stringResource(R.string.feature_timetable_mega_homework_icon),
			tint = iconColor,
			modifier = Modifier.size(12.dp)
		)
	}
}

/** MEGA Untis: kleines Notiz-Symbol an Stunden mit eigener Notiz */
@Composable
private fun NoteBadge(modifier: Modifier = Modifier) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.padding(top = 2.dp)
			.size(18.dp)
			.shadow(3.dp, CircleShape)
			.background(Color(0xFFFFD54F), CircleShape)
			.border(1.5.dp, Color.White, CircleShape)
	) {
		Icon(
			painter = painterResource(R.drawable.feature_timetable_mega_note),
			contentDescription = stringResource(R.string.feature_timetable_mega_note_icon),
			tint = Color(0xFF3E2A00),
			modifier = Modifier.size(11.dp)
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
