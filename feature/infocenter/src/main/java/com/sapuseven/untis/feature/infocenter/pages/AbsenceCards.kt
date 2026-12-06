package com.sapuseven.untis.feature.infocenter.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

fun Absence.status(): AbsenceStatus = when {
	excused -> AbsenceStatus.EXCUSED
	excuse != null -> AbsenceStatus.UNEXCUSED // Entschuldigung bearbeitet, aber nicht anerkannt
	else -> AbsenceStatus.OPEN // noch keine Entschuldigung eingetragen
}

private fun Absence.minutes(): Long {
	val zone = TimeZone.currentSystemDefault()
	return ((endDateTime.toInstant(zone) - startDateTime.toInstant(zone)).inWholeMinutes).coerceAtLeast(0)
}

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
fun AbsenceList(state: Result<List<Absence>>?) {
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
			val month = DateTimeFormatter.ofPattern("LLLL yyyy")
			LazyColumn(
				contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp),
				modifier = Modifier.fillMaxSize()
			) {
				item(key = "summary") { AbsenceSummary(absences) }
				absences.groupBy { it.startDateTime.date.let { d -> d.year * 100 + d.monthNumber } }.forEach { (key, list) ->
					item(key = "month-$key") {
						Text(
							list.first().startDateTime.date.toJavaLocalDate().format(month),
							style = MaterialTheme.typography.titleSmall,
							color = MaterialTheme.colorScheme.primary,
							fontWeight = FontWeight.Bold,
							modifier = Modifier.padding(top = 12.dp, bottom = 2.dp, start = 4.dp)
						)
					}
					items(list, key = { "absence-${it.id}" }) { AbsenceCard(it) }
				}
			}
		}
	}
}

@Composable
private fun AbsenceSummary(absences: List<Absence>) {
	val byStatus = absences.groupBy { it.status() }
	val hours = absences.sumOf { it.minutes() } / 60.0
	Card(
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(Modifier.padding(16.dp)) {
			Text(
				pluralStringResource(R.plurals.feature_infocenter_mega_absences_count, absences.size, absences.size),
				style = MaterialTheme.typography.titleLarge,
				fontWeight = FontWeight.Bold
			)
			Text(
				stringResource(R.string.feature_infocenter_mega_absences_hours, "%.1f".format(hours)),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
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

@Composable
private fun AbsenceCard(item: Absence) {
	val status = item.status()
	val start = item.startDateTime.toJavaLocalDateTime()
	val end = item.endDateTime.toJavaLocalDateTime()
	val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
	val sameDay = item.startDateTime.date == item.endDateTime.date
	val whenText = if (sameDay)
		start.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM")) + "\n" + start.format(time) + " – " + end.format(time)
	else
		start.format(DateTimeFormatter.ofPattern("d. MMM")) + " " + start.format(time) + " – " +
			end.format(DateTimeFormatter.ofPattern("d. MMM")) + " " + end.format(time)

	Card(
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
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
					item.absenceReason.takeIf { it.isNotBlank() } ?: stringResource(R.string.feature_infocenter_mega_absence),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold
				)
				Text(
					whenText,
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp)
				)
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
