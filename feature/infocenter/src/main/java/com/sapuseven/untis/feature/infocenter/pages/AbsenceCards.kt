package com.sapuseven.untis.feature.infocenter.pages

import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.domain.infocenter.AbsenceEntry
import com.sapuseven.untis.core.domain.infocenter.absenceTotalsByReason
import com.sapuseven.untis.core.domain.infocenter.missedMinutes
import com.sapuseven.untis.core.model.absences.Absence
import com.sapuseven.untis.feature.infocenter.R
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Status einer Fehlzeit, wie in der Untis-App */
enum class AbsenceStatus { EXCUSED, UNEXCUSED, OPEN }

/**
 * - Entschuldigt: Die Schule hat die Fehlzeit als entschuldigt eingetragen.
 * - Nicht entschuldigt: Es wurde ein Status eingetragen, der nicht als entschuldigt zählt.
 * - Offen: Es wurde noch gar nichts eingetragen (Entschuldigung fehlt noch / wird noch geprüft).
 */
fun Absence.status(): AbsenceStatus = when {
	excused -> AbsenceStatus.EXCUSED
	excuse != null -> AbsenceStatus.UNEXCUSED
	else -> AbsenceStatus.OPEN
}

/** Minuten laut Stundenplan, sonst laut Eintrag */
private fun AbsenceEntry.missedMinutes(): Long = missedMinutes(TimeZone.currentSystemDefault())

/** Verspätung: weniger als eine halbe Stunde verpasst */
private fun AbsenceEntry.isLate() = lessons == 0 && (minutes ?: 0) > 0

private val excusedColor = Color(0xFF2E7D32)
private val openColor = Color(0xFFEF6C00)

@Composable
private fun AbsenceStatus.color(): Color = when (this) {
	AbsenceStatus.EXCUSED -> excusedColor
	AbsenceStatus.UNEXCUSED -> MaterialTheme.colorScheme.error
	AbsenceStatus.OPEN -> openColor
}

@Composable
private fun AbsenceStatus.label(): String = stringResource(
	when (this) {
		AbsenceStatus.EXCUSED -> R.string.feature_infocenter_mega_absence_excused
		AbsenceStatus.UNEXCUSED -> R.string.feature_infocenter_mega_absence_unexcused
		AbsenceStatus.OPEN -> R.string.feature_infocenter_mega_absence_open
	}
)

/** Fehlzeiten des Schuljahres: Übersicht oben, darunter nach Monaten gruppiert (MEGA Untis) */
@Composable
fun AbsenceList(state: Result<List<AbsenceEntry>>?) {
	when {
		state == null -> Box(Modifier.fillMaxSize()) { InfoCenterLoading() }
		state.isFailure -> Box(Modifier.fillMaxSize()) { InfoCenterError(friendlyAbsenceError(state.exceptionOrNull()!!)) }
		else -> {
			val absences = state.getOrDefault(emptyList())
			if (absences.isEmpty()) {
				Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
					Text(
						stringResource(R.string.feature_infocenter_mega_absences_empty),
						textAlign = TextAlign.Center,
						style = MaterialTheme.typography.bodyLarge
					)
				}
				return
			}
			val month = com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("LLLLyyyy")
			LazyColumn(
				contentPadding = PaddingValues(
					start = 16.dp, end = 16.dp, top = 8.dp,
					bottom = 8.dp + com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.bottomBarSpace
				),
				verticalArrangement = Arrangement.spacedBy(10.dp),
				modifier = Modifier.fillMaxSize()
			) {
				item(key = "summary") { AbsenceSummary(absences) }
				item(key = "totals") { AbsenceReasonTotals(absences) }
				absences.groupBy { it.absence.startDateTime.date.let { d -> d.year * 100 + d.monthNumber } }.forEach { (key, list) ->
					item(key = "month-$key") {
						Text(
							list.first().absence.startDateTime.date.toJavaLocalDate().format(month),
							style = MaterialTheme.typography.titleSmall,
							color = MaterialTheme.colorScheme.primary,
							fontWeight = FontWeight.Bold,
							modifier = Modifier.padding(top = 12.dp, bottom = 2.dp, start = 4.dp)
						)
					}
					items(list, key = { "absence-${it.absence.id}" }) { AbsenceCard(it) }
				}
			}
		}
	}
}

@Composable
private fun AbsenceSummary(absences: List<AbsenceEntry>) {
	val byStatus = absences.groupBy { it.absence.status() }
	val known = absences.all { it.lessons != null }
	val lessons = absences.sumOf { it.lessons ?: 0 }
	val late = absences.count { it.isLate() }
	val hours = absences.sumOf { it.missedMinutes() } / 60.0
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(16.dp)) {
			Text(
				pluralStringResource(R.plurals.feature_infocenter_mega_absences_count, absences.size, absences.size),
				style = MaterialTheme.typography.titleLarge,
				fontWeight = FontWeight.Bold
			)
			Text(
				if (known) {
					pluralStringResource(R.plurals.feature_infocenter_mega_absences_lessons, lessons, lessons) +
						(if (late > 0) " · " + pluralStringResource(R.plurals.feature_infocenter_mega_absences_late, late, late) else "")
				} else stringResource(R.string.feature_infocenter_mega_absences_hours, "%.1f".format(hours)),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			if (known && late > 0) LateSummary(absences.filter { it.isLate() }.sumOf { it.minutes ?: 0 }.toInt())
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
				AbsenceStatus.entries.forEach { status ->
					val count = byStatus[status]?.size ?: 0
					Surface(
						shape = RoundedCornerShape(12.dp),
						color = status.color().copy(alpha = 0.18f),
						modifier = Modifier.weight(1f)
					) {
						Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
							Text(
								count.toString(),
								style = MaterialTheme.typography.titleLarge,
								fontWeight = FontWeight.Bold,
								color = status.color()
							)
							Text(status.label(), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
						}
					}
				}
			}
		}
	}
}

/** Summen nach Grund: wie viele Stunden und Minuten mit welchem Grund gefehlt (MEGA Untis, Idee nach UntisPlus) */
@Composable
private fun AbsenceReasonTotals(absences: List<AbsenceEntry>) {
	val totals = androidx.compose.runtime.remember(absences) { absenceTotalsByReason(absences) }
	if (totals.isEmpty()) return
	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(16.dp)) {
			Text(
				stringResource(R.string.feature_infocenter_mega_absences_totals_title),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.Bold,
				modifier = Modifier.padding(bottom = 6.dp)
			)
			// Farbe je Grund: überwiegend entschuldigt = grün, nicht entschuldigt = rot, offen = orange
			val statusByReason = androidx.compose.runtime.remember(absences) {
				absences.groupBy { it.absence.absenceReason.trim().replaceFirstChar(Char::uppercaseChar) }
					.mapValues { (_, list) -> list.groupingBy { it.absence.status() }.eachCount().maxByOrNull { it.value }?.key }
			}
			val maxMinutes = totals.maxOf { it.minutes }.coerceAtLeast(1)
			Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
				totals.forEach { total ->
					ReasonTile(total, statusByReason[total.reason]?.color() ?: MaterialTheme.colorScheme.primary, total.minutes.toFloat() / maxMinutes)
				}
			}
		}
	}
}

/** Ein Grund als eigene Kachel: Name, große Summe, kleine Angaben und ein Balken im Vergleich zum größten Grund */
@Composable
private fun ReasonTile(total: com.sapuseven.untis.core.domain.infocenter.AbsenceReasonTotal, accent: Color, share: Float) {
	Surface(
		shape = RoundedCornerShape(16.dp),
		color = accent.copy(alpha = 0.12f),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Box(
					Modifier
						.size(10.dp)
						.background(accent, androidx.compose.foundation.shape.CircleShape)
				)
				Spacer(Modifier.width(10.dp))
				Text(
					total.name.ifBlank { stringResource(R.string.feature_infocenter_absence_reason_unknown) },
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.SemiBold,
					maxLines = 2,
					overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
					modifier = Modifier.weight(1f)
				)
			}
			Row(
				verticalAlignment = Alignment.Bottom,
				modifier = Modifier.padding(top = 8.dp)
			) {
				Column(Modifier.weight(1f)) {
					Text(
						pluralStringResource(R.plurals.feature_infocenter_mega_absences_count, total.count, total.count),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					total.lessons?.let {
						Text(
							pluralStringResource(R.plurals.feature_infocenter_mega_absences_lessons, it, it),
							style = MaterialTheme.typography.bodySmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
				Text(
					durationText(total.minutes),
					style = MaterialTheme.typography.titleLarge,
					fontWeight = FontWeight.Bold,
					color = accent.copy(alpha = 1f).let { androidx.compose.ui.graphics.lerp(it, MaterialTheme.colorScheme.onSurface, 0.35f) },
					maxLines = 1
				)
			}
			// Anteil im Vergleich zum größten Grund
			Box(
				Modifier
					.padding(top = 10.dp)
					.fillMaxWidth()
					.height(6.dp)
					.background(accent.copy(alpha = 0.18f), RoundedCornerShape(3.dp))
			) {
				Box(
					Modifier
						.fillMaxWidth(share.coerceIn(0.03f, 1f))
						.height(6.dp)
						.background(accent, RoundedCornerShape(3.dp))
				)
			}
		}
	}
}

@Composable
private fun durationText(minutes: Long): String {
	val h = (minutes / 60).toInt()
	val m = (minutes % 60).toInt()
	return when {
		h > 0 && m > 0 -> stringResource(R.string.feature_infocenter_mega_duration_hours_minutes, h, m)
		h > 0 -> stringResource(R.string.feature_infocenter_mega_duration_hours, h)
		else -> stringResource(R.string.feature_infocenter_mega_duration_minutes, m)
	}
}

/**
 * Verspätungen zusammengezählt: An vielen Schulen werden die Minuten addiert, bis eine ganze
 * Schulstunde (45 Minuten) zusammenkommt, die dann als versäumte Stunde zählt.
 */
@Composable
private fun LateSummary(minutes: Int) {
	val lessons = minutes / LESSON_MINUTES
	val rest = LESSON_MINUTES - minutes % LESSON_MINUTES
	Surface(
		shape = RoundedCornerShape(12.dp),
		color = MaterialTheme.colorScheme.tertiaryContainer,
		modifier = Modifier
			.fillMaxWidth()
			.padding(top = 12.dp)
	) {
		Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
			Text(
				pluralStringResource(R.plurals.feature_infocenter_mega_late_minutes, minutes, minutes),
				style = MaterialTheme.typography.titleSmall,
				fontWeight = FontWeight.Bold,
				color = MaterialTheme.colorScheme.onTertiaryContainer
			)
			Text(
				pluralStringResource(R.plurals.feature_infocenter_mega_late_lessons, lessons, lessons) + " · " +
						pluralStringResource(R.plurals.feature_infocenter_mega_late_rest, rest, rest),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onTertiaryContainer
			)
		}
	}
}

/** Länge einer Schulstunde in Minuten */
private const val LESSON_MINUTES = 45

@Composable
private fun AbsenceCard(entry: AbsenceEntry) {
	val item = entry.absence
	val status = item.status()
	val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
	fun range(from: kotlinx.datetime.LocalDateTime, to: kotlinx.datetime.LocalDateTime): String {
		val a = from.toJavaLocalDateTime()
		val b = to.toJavaLocalDateTime()
		return if (from.date == to.date) a.format(time) + " – " + b.format(time)
		else a.format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("dMMM")) + " " + a.format(time) + " – " + b.format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("dMMM")) + " " + b.format(time)
	}
	val start = item.startDateTime.toJavaLocalDateTime()
	val day = start.format(com.sapuseven.untis.core.ui.utils.LocalizedDate.formatter("EEEEdMMMM"))
	// Zeiten laut Stundenplan (echter Unterricht), sonst wie eingetragen
	val realRange = if (entry.lessonStart != null && entry.lessonEnd != null) range(entry.lessonStart!!, entry.lessonEnd!!) else null
	val enteredRange = range(item.startDateTime, item.endDateTime)
	val amount = when {
		entry.lessons == null -> null
		entry.isLate() -> pluralStringResource(R.plurals.feature_infocenter_mega_absence_minutes, entry.minutes!!.toInt(), entry.minutes!!.toInt())
		entry.lessons == 0 -> stringResource(R.string.feature_infocenter_mega_absence_no_lessons)
		else -> pluralStringResource(R.plurals.feature_infocenter_mega_absences_lessons, entry.lessons!!, entry.lessons!!)
	}
	val whenText = buildString {
		append(day)
		append("\n")
		append(realRange ?: enteredRange)
		amount?.let { append(" · ").append(it) }
	}

	Card(
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = Modifier.fillMaxWidth()
	) {
		Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
			// Datum-Kästchen in der Status-Farbe (wie das Fach-Kästchen bei Hausaufgaben)
			Box(
				contentAlignment = Alignment.Center,
				modifier = Modifier
					.size(46.dp)
					.background(status.color(), RoundedCornerShape(12.dp))
			) {
				Column(horizontalAlignment = Alignment.CenterHorizontally) {
					Text(
						start.dayOfMonth.toString(),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.Bold,
						color = Color.White
					)
					Text(
						start.format(DateTimeFormatter.ofPattern("EE")),
						style = MaterialTheme.typography.labelSmall,
						color = Color.White
					)
				}
			}
			Spacer(Modifier.width(14.dp))
			Column(Modifier.weight(1f)) {
				Text(
					item.absenceReasonLong?.takeIf { it.isNotBlank() }
						?: item.absenceReason.takeIf { it.isNotBlank() }
						?: stringResource(R.string.feature_infocenter_mega_absence),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold
				)
				Text(
					whenText,
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp)
				)
				if (realRange != null && realRange != enteredRange) {
					Text(
						stringResource(R.string.feature_infocenter_mega_absence_entered, enteredRange),
						style = MaterialTheme.typography.labelSmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
						modifier = Modifier.padding(top = 2.dp)
					)
				}
				item.text.takeIf { it.isNotBlank() }?.let {
					Text(it.trim(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
				}
				item.excuse?.text?.takeIf { it.isNotBlank() }?.let {
					Text(
						it.trim(),
						style = MaterialTheme.typography.bodyMedium,
						fontStyle = FontStyle.Italic,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(top = 4.dp)
					)
				}
			}
			Spacer(Modifier.width(8.dp))
			Surface(shape = RoundedCornerShape(50), color = status.color().copy(alpha = 0.18f)) {
				Text(
					status.label(),
					style = MaterialTheme.typography.labelMedium,
					color = status.color(),
					fontWeight = FontWeight.Bold,
					modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
				)
			}
		}
	}
}

private fun friendlyAbsenceError(error: Throwable): Throwable {
	val text = error.message.orEmpty().lowercase()
	return if ("right" in text || "permission" in text || "recht" in text || "403" in text)
		Exception("Deine Schule gibt die Fehlzeiten für Apps nicht frei.")
	else error
}
