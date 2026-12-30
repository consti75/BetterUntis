package com.sapuseven.untis.feature.timetable.mega

import androidx.compose.ui.graphics.Brush
import com.sapuseven.untis.core.ui.mega.liquidTouch
import com.sapuseven.untis.core.ui.mega.liquidAll
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.megaSeasonBow
import com.sapuseven.untis.core.ui.mega.megaSeasonCap
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sapuseven.untis.core.domain.timetable.subjects
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.pressScale
import com.sapuseven.untis.feature.timetable.R
import com.sapuseven.untis.feature.timetable.weekview.WeekViewEvent
import com.sapuseven.untis.feature.timetable.weekview.WeekViewHoliday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toJavaLocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/*
 * MEGA Untis: Kopfbereich des Stundenplans im neuen Design –
 * zwei Kästchen „Jetzt“ und „Nächste“ sowie der Countdown bis zu den nächsten Ferien.
 */

/** Eine Stunde aus dem Stundenplan und die Woche (Seite), in der sie steht */
@Immutable
class LessonGlanceItem(val event: WeekViewEvent<Period>, val page: Int)

/**
 * Laufende und nächste Stunde.
 *
 * @property moreToday kommt heute noch eine Stunde (sonst ist für heute Schluss)
 */
@Immutable
class LessonGlance(val now: LessonGlanceItem?, val next: LessonGlanceItem?, val moreToday: Boolean)

/**
 * Sucht in allen geladenen Wochen die laufende und die als Nächstes beginnende Stunde.
 * Entfallene Stunden zählen nicht. `null`, wenn keine Stunde mehr kommt (z. B. in den Ferien).
 */
fun computeLessonGlance(pages: Map<Int, List<WeekViewEvent<Period>>>, now: LocalDateTime): LessonGlance? {
	val lessons = pages.flatMap { (page, events) ->
		events.filter { it.data != null && !it.cancelled && it.end > now }.map { LessonGlanceItem(it, page) }
	}
	if (lessons.isEmpty()) return null
	val current = lessons.filter { it.event.start <= now }.minByOrNull { it.event.start }
	val next = lessons.filter { it.event.start > now }.minByOrNull { it.event.start }
	if (current == null && next == null) return null
	return LessonGlance(current, next, moreToday = next?.event?.start?.date == now.date)
}

/** Zwei Kästchen nebeneinander: laufende Stunde (mit Fortschritt) und nächste Stunde */
@Composable
fun MegaLessonGlance(
	glance: LessonGlance,
	now: LocalDateTime,
	onClick: (LessonGlanceItem) -> Unit,
	modifier: Modifier = Modifier,
) {
	Row(
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		modifier = modifier
			.fillMaxWidth()
			.height(IntrinsicSize.Min)
	) {
		GlanceSlot(
			item = glance.now,
			emptyKey = -1L,
			modifier = Modifier
				.weight(1f)
				.fillMaxHeight()
				.megaSeasonCap(16.dp)
				.megaSeasonBow()
		) { item ->
			if (item != null) LessonCard(item, isNow = true, now = now, onClick = { onClick(item) })
			else FreeCard(glance, now)
		}
		GlanceSlot(
			item = glance.next,
			emptyKey = -2L,
			modifier = Modifier
				.weight(1f)
				.fillMaxHeight()
				.megaSeasonCap(16.dp)
				.megaSeasonBow()
		) { item ->
			if (item != null) LessonCard(item, isNow = false, now = now, onClick = { onClick(item) })
			else EmptyNextCard()
		}
	}
}

/**
 * Weicher Wechsel, wenn eine Stunde vorbei ist.
 * Die ausblendende Seite zeigt dabei noch die alte Stunde, die einblendende schon die neue
 * (vorher zeigten beide die neue, sodass man den Wechsel nicht sah).
 */
@Composable
private fun GlanceSlot(
	item: LessonGlanceItem?,
	emptyKey: Long,
	modifier: Modifier,
	content: @Composable (LessonGlanceItem?) -> Unit,
) {
	AnimatedContent(
		targetState = item,
		// Nur beim Wechsel der Stunde überblenden, nicht bei jeder Minute
		contentKey = { it?.event?.id ?: emptyKey },
		transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
		modifier = modifier,
		label = "glance"
	) { shown -> content(shown) }
}

@Composable
private fun LessonCard(item: LessonGlanceItem, isNow: Boolean, now: LocalDateTime, onClick: () -> Unit) {
	val event = item.event
	val period = event.data
	val locale = (androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.getDefault())
	val time = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
	val label = if (isNow) {
		stringResource(R.string.feature_timetable_mega_now) + " · " +
				stringResource(R.string.feature_timetable_mega_glance_until, event.end.time.toJavaLocalTime().format(time))
	} else {
		val start = event.start.time.toJavaLocalTime().format(time)
		val day = when (now.date.daysUntil(event.start.date)) {
			0 -> start
			1 -> stringResource(R.string.feature_timetable_mega_glance_tomorrow, start)
			else -> event.start.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) + " " + start
		}
		stringResource(R.string.feature_timetable_mega_next) + " · " + day
	}
	val title = period?.subjects?.joinToString(", ") { s -> s.longName.ifBlank { s.shortName } }
		?.takeIf { it.isNotBlank() } ?: event.title.toString()
	val details = listOf(event.bottom.toString(), event.top.toString()).filter { it.isNotBlank() }.joinToString(" · ")
	val progress = if (isNow) {
		val zone = TimeZone.currentSystemDefault()
		val total = (event.end.toInstant(zone) - event.start.toInstant(zone)).inWholeSeconds.toFloat()
		val done = (now.toInstant(zone) - event.start.toInstant(zone)).inWholeSeconds.toFloat()
		if (total > 0f) (done / total).coerceIn(0f, 1f) else null
	} else null

	// MEGA Untis: klein und deutlich, wie lange die Stunde noch geht bzw. wann die nächste anfängt
	val badge = if (isNow) {
		val left = minutesBetween(now, event.end)
		if (left > 0) stringResource(R.string.feature_timetable_mega_glance_left, left) else null
	} else {
		val until = minutesBetween(now, event.start)
		if (event.start.date == now.date && until in 1..60) stringResource(R.string.feature_timetable_mega_glance_in, until) else null
	}

	GlanceCard(
		label = label,
		title = title,
		details = details,
		accent = event.eventStyle.color(),
		highlighted = isNow,
		progress = progress,
		onClick = onClick,
		badge = badge,
	)
}

/** Ganze Minuten von [from] bis [to] (aufgerundet, damit „noch 1 Min“ bis zum Schluss stehen bleibt) */
internal fun minutesBetween(from: LocalDateTime, to: LocalDateTime): Int {
	val zone = TimeZone.currentSystemDefault()
	val seconds = (to.toInstant(zone) - from.toInstant(zone)).inWholeSeconds
	return if (seconds <= 0) 0 else ((seconds + 59) / 60).toInt()
}

/** Gerade keine Stunde: Pause oder Schluss für heute */
@Composable
private fun FreeCard(glance: LessonGlance, now: LocalDateTime) {
	val locale = (androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.getDefault())
	val time = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
	val next = glance.next?.event
	GlanceCard(
		label = stringResource(R.string.feature_timetable_mega_now),
		title = stringResource(
			if (glance.moreToday) R.string.feature_timetable_mega_glance_break else R.string.feature_timetable_mega_glance_free
		),
		details = if (glance.moreToday && next != null) {
			val minutes = ((next.start.time.toSecondOfDay() - now.time.toSecondOfDay()) / 60).coerceAtLeast(1)
			pluralStringResource(R.plurals.feature_timetable_mega_glance_break_left, minutes, minutes)
		} else stringResource(R.string.feature_timetable_mega_glance_free_desc),
		accent = MaterialTheme.colorScheme.outline,
		highlighted = false,
		progress = null,
		onClick = null,
	)
}

@Composable
private fun EmptyNextCard() {
	GlanceCard(
		label = stringResource(R.string.feature_timetable_mega_next),
		title = stringResource(R.string.feature_timetable_mega_glance_none),
		details = "",
		accent = MaterialTheme.colorScheme.outline,
		highlighted = false,
		progress = null,
		onClick = null,
	)
}

@Composable
private fun GlanceCard(
	label: String,
	title: String,
	details: String,
	accent: Color,
	highlighted: Boolean,
	progress: Float?,
	onClick: (() -> Unit)?,
	badge: String? = null,
) {
	val liquid = LocalMegaDesign.current.liquidAll
	val shape = RoundedCornerShape(if (liquid) 20.dp else 16.dp)
	val interaction = remember { MutableInteractionSource() }
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.fillMaxHeight()
			.then(if (onClick != null && !liquid) Modifier.pressScale(interaction, 0.97f) else Modifier)
			.then(if (liquid && onClick != null) Modifier.liquidTouch(shape, 1.04f) else Modifier)
			.glassCard(shape, selected = highlighted, panel = true)
			// Liquid Glass: Die Fachfarbe leuchtet vom Streifen aus ins Glas hinein
			.then(if (liquid) Modifier.background(Brush.horizontalGradient(0f to accent.copy(alpha = 0.3f), 0.6f to accent.copy(alpha = 0f))) else Modifier)
			.then(if (onClick != null) Modifier.clickable(interaction, ripple(), onClick = onClick) else Modifier)
	) {
		Row(Modifier.padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = if (progress != null) 10.dp else 8.dp)) {
			// Farbstreifen in der Fachfarbe
			Box(
				Modifier
					.width(4.dp)
					.fillMaxHeight()
					.clip(RoundedCornerShape(2.dp))
					.background(accent)
			)
			Spacer(Modifier.width(8.dp))
			Column(Modifier.weight(1f)) {
				// Oben die Uhrzeit („Jetzt · bis 11:40“) – bekommt die ganze Breite, damit sie nie abgeschnitten wird
				Text(
					text = label,
					style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.3.sp),
					fontWeight = FontWeight.Black,
					color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
				Text(
					text = title,
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
				// Unten Raum · Lehrkraft und rechts daneben die Restzeit („noch 40 Min“)
				if (details.isNotBlank() || badge != null) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
					Text(
						text = details,
						style = MaterialTheme.typography.labelSmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier.weight(1f)
					)
					if (badge != null) {
						Spacer(Modifier.width(4.dp))
						Text(
							text = badge,
							style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
							fontWeight = FontWeight.Bold,
							color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
							maxLines = 1,
							modifier = Modifier
								.clip(RoundedCornerShape(50))
								.background(if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer)
								.padding(horizontal = 6.dp, vertical = 1.dp)
						)
					}
				}
			}
		}
		// Wie weit die Stunde schon ist
		if (progress != null) Box(
			Modifier
				.align(androidx.compose.ui.Alignment.BottomStart)
				.fillMaxWidth()
				.height(3.dp)
				.background(megaSoftFill(0.15f))
		) {
			Box(
				Modifier
					.fillMaxWidth(progress)
					.fillMaxHeight()
					.background(MaterialTheme.colorScheme.primary)
			)
		}
	}
}

/**
 * Nächste Ferien ab [today]: laufende Ferien zuerst, sonst die nächsten. Echte Ferien (mehrere Tage
 * oder „…ferien“ im Namen) haben Vorrang vor einzelnen Feiertagen.
 */
fun nextHolidays(holidays: List<WeekViewHoliday>, today: LocalDate): WeekViewHoliday? {
	val upcoming = holidays.filter { it.end >= today }.sortedBy { it.start }
	fun isVacation(h: WeekViewHoliday) =
		h.start.daysUntil(h.end) >= 2 || h.title.toString().contains("ferien", ignoreCase = true)
	return upcoming.firstOrNull { isVacation(it) } ?: upcoming.firstOrNull()
}

/** Montag bis Freitag und kein freier Tag (Ferien, Feiertag) */
private fun isSchoolDay(day: LocalDate, freeDays: List<ClosedRange<LocalDate>>) =
	day.dayOfWeek != DayOfWeek.SATURDAY && day.dayOfWeek != DayOfWeek.SUNDAY && freeDays.none { day in it }

/**
 * Ist der Unterricht heute schon vorbei? Ja, wenn es heute Stunden gab (ohne Ausfälle) und alle zu Ende sind.
 * Gibt es heute keine geladenen Stunden, bleibt es beim Tageswechsel um Mitternacht.
 */
fun schoolOverToday(pages: Map<Int, List<WeekViewEvent<Period>>>, now: LocalDateTime): Boolean {
	val today = pages.values.flatten().filter { it.data != null && !it.cancelled && it.start.date == now.date }
	return today.isNotEmpty() && today.all { it.end <= now }
}

/**
 * Schultage ab heute bis vor [start]. Heute zählt mit – außer [todayOver]: dann ist der Unterricht
 * für heute schon vorbei und es wird erst ab morgen gezählt.
 */
fun schoolDaysUntil(today: LocalDate, start: LocalDate, freeDays: List<ClosedRange<LocalDate>>, todayOver: Boolean = false): Int {
	var count = 0
	var day = if (todayOver) today.plus(1, DateTimeUnit.DAY) else today
	while (day < start) {
		if (isSchoolDay(day, freeDays)) count++
		day = day.plus(1, DateTimeUnit.DAY)
	}
	return count
}

/** Erster Schultag nach [end] (höchstens ein halbes Jahr weit gesucht) */
fun nextSchoolDay(end: LocalDate, freeDays: List<ClosedRange<LocalDate>>): LocalDate {
	var day = end.plus(1, DateTimeUnit.DAY)
	repeat(183) {
		if (isSchoolDay(day, freeDays)) return day
		day = day.plus(1, DateTimeUnit.DAY)
	}
	return day
}

/**
 * Vor den Ferien: „Weihnachtsferien in 12 Schultagen“ (heute mitgezählt, ohne Wochenenden und Feiertage).
 * In den Ferien: „Weihnachtsferien – in 5 Tagen ist wieder Schule“.
 */
@Composable
fun holidayCountdownText(
	holiday: WeekViewHoliday,
	today: LocalDate,
	allHolidays: List<WeekViewHoliday> = listOf(holiday),
	todayOver: Boolean = false,
): String {
	val name = holiday.title.toString().trim()
	val freeDays = allHolidays.map { it.start..it.end }
	if (holiday.start <= today) {
		val back = today.daysUntil(nextSchoolDay(holiday.end, freeDays))
		return if (back <= 1) stringResource(R.string.feature_timetable_mega_holiday_back_tomorrow, name)
		else pluralStringResource(R.plurals.feature_timetable_mega_holiday_back, back, name, back)
	}
	val schoolDays = schoolDaysUntil(today, holiday.start, freeDays, todayOver)
	return when {
		schoolDays == 0 -> stringResource(R.string.feature_timetable_mega_holiday_tomorrow, name)
		schoolDays == 1 && !todayOver && isSchoolDay(today, freeDays) -> stringResource(R.string.feature_timetable_mega_holiday_last_day, name)
		else -> pluralStringResource(R.plurals.feature_timetable_mega_holiday_school_days, schoolDays, name, schoolDays)
	}
}

/** MEGA Untis: Gruß an den Festtagen – „Frohe Weihnachten!“, „Guten Rutsch ins Jahr 2027!“, „Frohes neues Jahr 2027!“ */
@Composable
fun seasonGreeting(season: com.sapuseven.untis.core.ui.mega.MegaSeason?, now: kotlinx.datetime.LocalDateTime): String? = when (season) {
	null -> null
	com.sapuseven.untis.core.ui.mega.MegaSeason.CHRISTMAS -> "🎄 " + stringResource(R.string.feature_timetable_mega_greeting_christmas)
	com.sapuseven.untis.core.ui.mega.MegaSeason.NEW_YEAR ->
		if (now.monthNumber == 1) "🥂 " + stringResource(R.string.feature_timetable_mega_greeting_new_year, now.year)
		else "🎆 " + stringResource(R.string.feature_timetable_mega_greeting_new_year_eve, now.year + 1)
}
