package com.sapuseven.untis.feature.timetable.lateness

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaTonalButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.MegaSwitch
import com.sapuseven.untis.core.ui.mega.MegaAlertDialog

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessCalculator
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessStats
import com.sapuseven.untis.core.domain.timetable.isCancelled
import com.sapuseven.untis.core.model.timetable.Period
import com.sapuseven.untis.feature.timetable.R
import com.sapuseven.untis.feature.timetable.details.SectionCard
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Karte „Verspätung der Lehrkraft“ in den Stunden-Details (MEGA Untis).
 *
 * - Während der Stunde: großer Knopf „Lehrkraft ist jetzt da“ – die Minuten zählt die App selbst.
 * - Nach der Stunde: Minuten nachtragen.
 * - Schon erfasst: Minuten ändern oder löschen.
 * - Darüber der Durchschnitt der Lehrkraft.
 */
@Composable
internal fun TeacherLatenessCard(
	period: Period,
	data: TeacherLatenessData?,
	askAll: Boolean,
	onSave: (minutes: Int) -> Unit,
	onRemove: () -> Unit,
	onAsk: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	if (data == null || period.isCancelled()) return
	val teachers = TeacherLatenessCalculator.activeTeachers(period)
	if (teachers.isEmpty()) return

	val zone = remember { TimeZone.currentSystemDefault() }
	var now by remember { mutableStateOf(Clock.System.now().toLocalDateTime(zone)) }
	LaunchedEffect(Unit) {
		while (true) {
			delay(15_000)
			now = Clock.System.now().toLocalDateTime(zone)
		}
	}
	val recorded = data.forLesson(period.id).firstOrNull()
	val minutesNow = TeacherLatenessCalculator.minutesLate(period.startDateTime, period.endDateTime, now, zone)
	val over = TeacherLatenessCalculator.isOver(period.endDateTime, now)
	var showAll by remember { mutableStateOf(false) }

	Column(modifier) {
		SectionCard(
			icon = painterResource(R.drawable.feature_timetable_mega_lateness),
			title = stringResource(R.string.feature_timetable_mega_lateness_title),
		) {
			Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
				teachers.forEach { teacher ->
					StatsBlock(
						name = TeacherLatenessCalculator.teacherName(teacher),
						stats = TeacherLatenessCalculator.statsFor(data.entries, teacher.id)
					)
				}

				when {
					recorded != null -> RecordedRow(recorded.minutesLate, onSave, onRemove)

					minutesNow != null -> Column {
						MegaButton(onClick = { onSave(minutesNow) }, modifier = Modifier.fillMaxWidth()) {
							Text(stringResource(R.string.feature_timetable_mega_lateness_arrived_now))
						}
						Text(
							if (minutesNow == 0) stringResource(R.string.feature_timetable_mega_lateness_now_on_time)
							else pluralStringResource(R.plurals.feature_timetable_mega_lateness_now_minutes, minutesNow, minutesNow),
							style = MaterialTheme.typography.bodySmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant,
							modifier = Modifier.padding(top = 4.dp)
						)
					}

					over -> ManualEntry(
						initial = TeacherLatenessCalculator.statsFor(data.entries, teachers.first().id)?.averageRounded ?: 5,
						onSave = onSave
					)

					else -> Text(
						stringResource(R.string.feature_timetable_mega_lateness_later),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}

				AskSwitch(checked = askAll || teachers.any { it.id in data.askTeachers }, askAll = askAll, onAsk = onAsk)

				MegaTextButton(onClick = { showAll = true }, modifier = Modifier.align(Alignment.End)) {
					Text(stringResource(R.string.feature_timetable_mega_lateness_show_all))
				}
			}
		}
	}

	if (showAll) TeacherLatenessOverviewDialog(onDismiss = { showAll = false })
}

@Composable
private fun StatsBlock(name: String, stats: TeacherLatenessStats?) {
	Column {
		Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
		if (stats == null) {
			Text(
				stringResource(R.string.feature_timetable_mega_lateness_none_yet),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		} else {
			Text(
				averageText(stats),
				style = MaterialTheme.typography.headlineSmall,
				fontWeight = FontWeight.Bold,
				color = MaterialTheme.colorScheme.primary
			)
			Text(
				detailsText(stats),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun averageText(stats: TeacherLatenessStats): String =
	if (stats.averageRounded == 0) stringResource(R.string.feature_timetable_mega_lateness_average_on_time)
	else stringResource(R.string.feature_timetable_mega_lateness_average, stats.averageRounded)

@Composable
private fun detailsText(stats: TeacherLatenessStats): String = buildList {
	add(pluralStringResource(R.plurals.feature_timetable_mega_lateness_count, stats.count, stats.count))
	stats.usually?.takeIf { it > 0 }?.let { add(stringResource(R.string.feature_timetable_mega_lateness_usually, it)) }
	if (stats.count > 1) add(stringResource(R.string.feature_timetable_mega_lateness_range, stats.min, stats.max))
}.joinToString(" · ")

@Composable
private fun RecordedRow(minutes: Int, onSave: (Int) -> Unit, onRemove: () -> Unit) {
	Row(verticalAlignment = Alignment.CenterVertically) {
		Text(
			if (minutes == 0) stringResource(R.string.feature_timetable_mega_lateness_this_on_time)
			else stringResource(R.string.feature_timetable_mega_lateness_this_lesson, minutes),
			style = MaterialTheme.typography.bodyLarge,
			modifier = Modifier.weight(1f)
		)
		FilledTonalIconButton(onClick = { onSave((minutes - 1).coerceAtLeast(0)) }, enabled = minutes > 0) { Text("−") }
		FilledTonalIconButton(onClick = { onSave((minutes + 1).coerceAtMost(TeacherLatenessCalculator.MAX_MINUTES)) }) { Text("+") }
		IconButton(onClick = onRemove) {
			Icon(Icons.Outlined.Delete, stringResource(R.string.feature_timetable_mega_lateness_delete))
		}
	}
}

@Composable
private fun ManualEntry(initial: Int, onSave: (Int) -> Unit) {
	var minutes by remember { mutableIntStateOf(initial.coerceIn(0, TeacherLatenessCalculator.MAX_MINUTES)) }
	Column {
		Text(
			stringResource(R.string.feature_timetable_mega_lateness_add_later),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
		Spacer(Modifier.height(8.dp))
		Row(verticalAlignment = Alignment.CenterVertically) {
			FilledTonalIconButton(onClick = { minutes = (minutes - 1).coerceAtLeast(0) }, enabled = minutes > 0) { Text("−") }
			Text(
				stringResource(R.string.feature_timetable_mega_lateness_minutes, minutes),
				style = MaterialTheme.typography.titleMedium,
				textAlign = TextAlign.Center,
				modifier = Modifier.widthIn(min = 72.dp)
			)
			FilledTonalIconButton(onClick = { minutes = (minutes + 1).coerceAtMost(TeacherLatenessCalculator.MAX_MINUTES) }) { Text("+") }
			Spacer(Modifier.weight(1f))
			MegaButton(onClick = { onSave(minutes) }) { Text(stringResource(R.string.feature_timetable_mega_lateness_save)) }
		}
		MegaOutlinedButton(onClick = { onSave(0) }, modifier = Modifier.padding(top = 4.dp)) {
			Text(stringResource(R.string.feature_timetable_mega_lateness_was_on_time))
		}
	}
}

/** Schalter „Zu Stundenbeginn nachfragen“ – fragt vorher (Android 13+) nach der Erlaubnis für Benachrichtigungen */
@Composable
private fun AskSwitch(checked: Boolean, askAll: Boolean, onAsk: (Boolean) -> Unit) {
	val context = LocalContext.current
	val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
		if (granted) onAsk(true)
	}
	fun enable() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
			ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
		) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
		else onAsk(true)
	}
	Row(verticalAlignment = Alignment.CenterVertically) {
		Column(Modifier.weight(1f)) {
			Text(stringResource(R.string.feature_timetable_mega_lateness_ask), style = MaterialTheme.typography.bodyLarge)
			Text(
				// „Bei jeder Stunde nachfragen“ ist in den Einstellungen an – dann gilt der Schalter hier nicht
				stringResource(if (askAll) R.string.feature_timetable_mega_lateness_ask_all_on else R.string.feature_timetable_mega_lateness_ask_desc),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
		Spacer(Modifier.width(8.dp))
		MegaSwitch(checked = checked, enabled = !askAll, onCheckedChange = { if (it) enable() else onAsk(false) })
	}
}

/** Übersicht: Durchschnitt aller erfassten Lehrkräfte */
@Composable
internal fun TeacherLatenessOverviewDialog(
	onDismiss: () -> Unit,
	viewModel: TeacherLatenessViewModel = hiltViewModel(),
) {
	val data by viewModel.data.collectAsStateWithLifecycle()
	val stats = remember(data) { data?.let { TeacherLatenessCalculator.stats(it.entries) }.orEmpty() }
	var deleting by remember { mutableStateOf<TeacherLatenessStats?>(null) }

	MegaAlertDialog(
		onDismissRequest = onDismiss,
		icon = { Icon(painterResource(R.drawable.feature_timetable_mega_lateness), null) },
		title = { Text(stringResource(R.string.feature_timetable_mega_lateness_overview)) },
		text = {
			Column(Modifier.verticalScroll(rememberScrollState())) {
				if (stats.isEmpty()) {
					Text(stringResource(R.string.feature_timetable_mega_lateness_overview_empty))
				}
				stats.forEachIndexed { index, s ->
					if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
					Row(verticalAlignment = Alignment.CenterVertically) {
						Column(Modifier.weight(1f)) {
							Text(s.teacherName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
							Text(averageText(s), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
							Text(
								detailsText(s),
								style = MaterialTheme.typography.bodySmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
						IconButton(onClick = { deleting = s }) {
							Icon(Icons.Outlined.Delete, stringResource(R.string.feature_timetable_mega_lateness_delete))
						}
					}
				}
				if (stats.isNotEmpty()) {
					Text(
						stringResource(R.string.feature_timetable_mega_lateness_overview_hint),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(top = 16.dp)
					)
				}
			}
		},
		confirmButton = {
			MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.feature_timetable_mega_lateness_close)) }
		}
	)

	deleting?.let { s ->
		MegaAlertDialog(
			onDismissRequest = { deleting = null },
			title = { Text(stringResource(R.string.feature_timetable_mega_lateness_delete_title, s.teacherName)) },
			text = { Text(stringResource(R.string.feature_timetable_mega_lateness_delete_desc)) },
			confirmButton = {
				MegaTonalButton(onClick = {
					viewModel.removeTeacher(s.teacherId)
					deleting = null
				}) { Text(stringResource(R.string.feature_timetable_mega_lateness_delete)) }
			},
			dismissButton = {
				MegaTextButton(onClick = { deleting = null }) { Text(stringResource(R.string.feature_timetable_cancel)) }
			}
		)
	}
}
