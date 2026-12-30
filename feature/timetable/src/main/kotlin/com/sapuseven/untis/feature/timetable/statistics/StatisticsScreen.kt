package com.sapuseven.untis.feature.timetable.statistics

import com.sapuseven.untis.core.ui.mega.LocalUnderHeader
import com.sapuseven.untis.core.ui.mega.underHeader
import com.sapuseven.untis.core.ui.mega.MegaScaffold
import com.sapuseven.untis.core.ui.mega.megaSoftFill
import com.sapuseven.untis.core.ui.mega.MegaBarIconButton
import com.sapuseven.untis.core.ui.mega.MegaSegmentedRow
import com.sapuseven.untis.core.ui.mega.MegaSegment
import com.sapuseven.untis.core.ui.mega.MegaDecorStyle
import com.sapuseven.untis.core.ui.mega.megaSeasonTopDecor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.statistics.StatisticsRange
import com.sapuseven.untis.core.domain.statistics.SubjectStatistic
import com.sapuseven.untis.core.domain.statistics.TeacherStatistic
import com.sapuseven.untis.core.domain.statistics.TimetableStatisticsResult
import com.sapuseven.untis.core.domain.statistics.TeacherOrder
import com.sapuseven.untis.core.ui.mega.LocalMegaDesign
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import com.sapuseven.untis.core.ui.mega.megaTopBarColors
import com.sapuseven.untis.feature.timetable.R
import com.sapuseven.untis.core.ui.functional.None
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Farben der Balken: ausgefallen, vertreten, Lehrkraft fehlt */
private val CancelledColor = Color(0xFFE53935)
private val SubstitutedColor = Color(0xFFFB8C00)
private val AbsentColor = Color(0xFF43A047)

/**
 * Statistik-Seite unter „Mehr“ (MEGA Untis): Welche Lehrkraft war wie oft nicht da,
 * welches Fach ist wie oft ausgefallen – im letzten Monat, Halbjahr oder Schuljahr.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsScreen(
	onDismiss: () -> Unit,
	viewModel: StatisticsViewModel = hiltViewModel(),
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val range by viewModel.range.collectAsStateWithLifecycle()

	BackHandler(onBack = onDismiss)

	Box(
		Modifier
			.fillMaxSize()
			.background(MaterialTheme.colorScheme.background)
	) {
		MegaGlassPage {
			MegaScaffold(
				containerColor = megaScreenColor(),
				contentColor = MaterialTheme.colorScheme.onBackground,
				topBar = {
					TopAppBar(
						modifier = Modifier.megaSeasonTopDecor(MegaDecorStyle.BRANCHES),
						colors = megaTopBarColors(TopAppBarDefaults.topAppBarColors()),
						title = { Text(stringResource(R.string.feature_timetable_mega_stats_title)) },
						navigationIcon = {
							MegaBarIconButton(onClick = onDismiss) {
								Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.feature_timetable_mega_stats_back))
							}
						}
					)
				},
				contentWindowInsets = WindowInsets.None
			) { innerPadding ->
				StatisticsContent(state, range, viewModel::setRange, Modifier.padding(innerPadding))
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsContent(
	state: StatisticsState,
	range: StatisticsRange,
	onRange: (StatisticsRange) -> Unit,
	modifier: Modifier = Modifier,
) {
	// MEGA Untis: Reihenfolge der Lehrkräfte – standardmäßig fair im Verhältnis zu den Stunden
	var order by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(TeacherOrder.FAIR) }
	val onOrder: (TeacherOrder) -> Unit = { order = it }
	val bottom = LocalMegaDesign.current.bottomBarSpace + 16.dp
	LazyColumn(
		contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp + LocalUnderHeader.current, bottom = bottom),
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = modifier.fillMaxSize().underHeader()
	) {
		item(key = "range") {
			MegaSegmentedRow(Modifier.fillMaxWidth()) {
				val ranges = StatisticsRange.entries
				ranges.forEachIndexed { index, r ->
					MegaSegment(
						selected = range == r,
						onClick = { onRange(r) },
						shape = SegmentedButtonDefaults.itemShape(index, ranges.size),
						icon = {},
						label = { Text(stringResource(r.label()), maxLines = 1, overflow = TextOverflow.Ellipsis) }
					)
				}
			}
		}

		when (state) {
			is StatisticsState.Loading -> item(key = "loading") { LoadingCard(state) }
			StatisticsState.NoTimetable -> item(key = "none") {
				InfoText(stringResource(R.string.feature_timetable_mega_stats_no_timetable))
			}

			is StatisticsState.Ready -> {
				val result = state.result
				item(key = "summary") { SummaryCard(result, state.missingWeeks) }
				if (result.lessons == 0) {
					item(key = "empty") { InfoText(stringResource(R.string.feature_timetable_mega_stats_empty)) }
				} else {
					item(key = "teachers-title") { SectionTitle(stringResource(R.string.feature_timetable_mega_stats_teachers)) }
					item(key = "teachers-order") { OrderPicker(order, onOrder, sameOrder = result.ordersAgree) }
					val teachers = result.teachersSorted(order)
					items(teachers, key = { "t-${it.id}" }) { t ->
						TeacherCard(t, result, rank = teachers.indexOf(t), modifier = Modifier.animateItem())
					}
					val coverers = result.teachers.filter { it.covered > 0 }.sortedByDescending { it.covered }.take(5)
					if (coverers.isNotEmpty()) {
						item(key = "cover-title") { SectionTitle(stringResource(R.string.feature_timetable_mega_stats_covered_title)) }
						item(key = "cover") { CoverCard(coverers) }
					}
					item(key = "subjects-title") { SectionTitle(stringResource(R.string.feature_timetable_mega_stats_subjects)) }
					items(result.subjects, key = { "s-${it.shortName}" }) { s -> SubjectCard(s) }
				}
				item(key = "hint") { InfoText(stringResource(R.string.feature_timetable_mega_stats_hint)) }
			}
		}
		item(key = "nav") { Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)) }
	}
}

private fun StatisticsRange.label(): Int = when (this) {
	StatisticsRange.MONTH -> R.string.feature_timetable_mega_stats_range_month
	StatisticsRange.HALF_YEAR -> R.string.feature_timetable_mega_stats_range_half
	StatisticsRange.SCHOOL_YEAR -> R.string.feature_timetable_mega_stats_range_year
}

@Composable
private fun StatCard(modifier: Modifier = Modifier, highlighted: Boolean = false, content: @Composable () -> Unit) {
	Box(
		modifier
			.fillMaxWidth()
			.glassCard(RoundedCornerShape(20.dp), selected = highlighted, panel = true)
			.padding(16.dp)
	) { content() }
}

@Composable
private fun LoadingCard(state: StatisticsState.Loading) {
	StatCard {
		Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
			Text(
				if (state.total > 0) stringResource(R.string.feature_timetable_mega_stats_loading, state.loaded, state.total)
				else stringResource(R.string.feature_timetable_mega_stats_loading_start),
				style = MaterialTheme.typography.bodyMedium
			)
			if (state.total > 0) LinearProgressIndicator(
				progress = { state.loaded.toFloat() / state.total },
				modifier = Modifier.fillMaxWidth()
			) else LinearProgressIndicator(Modifier.fillMaxWidth())
		}
	}
}

@Composable
private fun SummaryCard(result: TimetableStatisticsResult, missingWeeks: Int) {
	val locale = (androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.getDefault())
	val format = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
	StatCard(highlighted = true) {
		Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
			Text(
				stringResource(
					R.string.feature_timetable_mega_stats_period,
					result.from.toJavaLocalDate().format(format),
					result.to.toJavaLocalDate().format(format)
				),
				style = MaterialTheme.typography.labelMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			Row(verticalAlignment = Alignment.Bottom) {
				Text(
					if (result.lessons == 0) "–" else "${(result.held - result.substituted - result.absent).coerceAtLeast(0) * 100 / result.lessons} %",
					style = MaterialTheme.typography.displaySmall,
					fontWeight = FontWeight.Bold
				)
				Text(
					stringResource(R.string.feature_timetable_mega_stats_regular),
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
				)
			}
			StackedBar(result.lessons, result.cancelled, result.substituted, result.absent, height = 10)
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				NumberTile(result.lessons, stringResource(R.string.feature_timetable_mega_stats_lessons), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
				NumberTile(result.cancelled, stringResource(R.string.feature_timetable_mega_stats_cancelled), CancelledColor, Modifier.weight(1f))
				NumberTile(result.substituted, stringResource(R.string.feature_timetable_mega_stats_substituted), SubstitutedColor, Modifier.weight(1f))
				NumberTile(result.absent, stringResource(R.string.feature_timetable_mega_stats_absent), AbsentColor, Modifier.weight(1f))
			}
			Text(
				stringResource(R.string.feature_timetable_mega_stats_units),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			if (result.roomChanges > 0) Text(
				pluralStringResource(R.plurals.feature_timetable_mega_stats_room_changes, result.roomChanges, result.roomChanges),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			if (missingWeeks > 0) Text(
				pluralStringResource(R.plurals.feature_timetable_mega_stats_missing, missingWeeks, missingWeeks),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.error
			)
		}
	}
}

@Composable
private fun NumberTile(value: Int, label: String, color: Color, modifier: Modifier = Modifier) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = modifier
			.clip(RoundedCornerShape(12.dp))
			.background(color.copy(alpha = 0.14f))
			.padding(vertical = 8.dp, horizontal = 4.dp)
	) {
		Text(value.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
		Text(
			label,
			style = MaterialTheme.typography.labelSmall,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			textAlign = TextAlign.Center
		)
	}
}

/** Balken: gehalten (Grundfarbe) mit Anteilen ausgefallen / vertreten / fehlt */
@Composable
private fun StackedBar(total: Int, cancelled: Int, substituted: Int, absent: Int, height: Int = 8) {
	Row(
		Modifier
			.fillMaxWidth()
			.height(height.dp)
			.clip(CircleShape)
			.background(megaSoftFill(0.18f))
	) {
		if (total <= 0) return@Row
		listOf(cancelled to CancelledColor, substituted to SubstitutedColor, absent to AbsentColor).forEach { (value, color) ->
			if (value > 0) Box(
				Modifier
					.weight(value.toFloat() / total)
					.fillMaxHeight()
					.background(color)
			)
		}
		val rest = total - cancelled - substituted - absent
		if (rest > 0) Spacer(Modifier.weight(rest.toFloat() / total))
	}
}

/** Auswahl der Reihenfolge: fair verglichen, nach Anteil oder nach Anzahl */
@Composable
private fun OrderPicker(order: TeacherOrder, onOrder: (TeacherOrder) -> Unit, sameOrder: Boolean = false) {
	Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
		MegaSegmentedRow(Modifier.fillMaxWidth()) {
			val orders = TeacherOrder.entries
			orders.forEachIndexed { index, o ->
				MegaSegment(
					selected = order == o,
					onClick = { onOrder(o) },
					shape = SegmentedButtonDefaults.itemShape(index, orders.size),
					icon = {},
					label = {
						Text(
							stringResource(
								when (o) {
									TeacherOrder.FAIR -> R.string.feature_timetable_mega_stats_order_fair
									TeacherOrder.SHARE -> R.string.feature_timetable_mega_stats_order_share
									TeacherOrder.COUNT -> R.string.feature_timetable_mega_stats_order_count
								}
							),
							maxLines = 1,
							overflow = TextOverflow.Ellipsis
						)
					}
				)
			}
		}
		Text(
			stringResource(
				when (order) {
					TeacherOrder.FAIR -> R.string.feature_timetable_mega_stats_order_fair_hint
					TeacherOrder.SHARE -> R.string.feature_timetable_mega_stats_order_share_hint
					TeacherOrder.COUNT -> R.string.feature_timetable_mega_stats_order_count_hint
				}
			),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(horizontal = 4.dp)
		)
		// Alle drei Sortierungen gleich: kurz erklären, damit es nicht wie ein Fehler wirkt
		if (sameOrder) Text(
			stringResource(R.string.feature_timetable_mega_stats_order_same),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.tertiary,
			modifier = Modifier.padding(horizontal = 4.dp)
		)
	}
}

@Composable
private fun TeacherCard(t: TeacherStatistic, result: TimetableStatisticsResult, rank: Int, modifier: Modifier = Modifier) {
	StatCard(modifier.animateContentSize()) {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Text(
					when {
						t.missed == 0 -> "✅"
						rank == 0 -> "🥇"
						rank == 1 -> "🥈"
						rank == 2 -> "🥉"
						else -> "•"
					},
					modifier = Modifier.width(28.dp)
				)
				Column(Modifier.weight(1f)) {
					Text(
						t.displayName,
						style = MaterialTheme.typography.titleSmall,
						fontWeight = FontWeight.Bold,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis
					)
					Text(
						if (t.missed == 0) pluralStringResource(R.plurals.feature_timetable_mega_stats_teacher_always, t.lessons, t.lessons)
						else stringResource(R.string.feature_timetable_mega_stats_teacher_missed, t.missed, t.lessons),
						style = MaterialTheme.typography.bodyMedium,
						color = if (t.missed > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				if (t.missed > 0) Text(
					"${t.missedPercent} %",
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.Bold
				)
			}
			StackedBar(t.lessons, t.cancelled, t.substituted, t.absent)
			if (t.missed > 0) Text(
				listOfNotNull(
					t.cancelled.takeIf { it > 0 }?.let { stringResource(R.string.feature_timetable_mega_stats_part_cancelled, it) },
					t.substituted.takeIf { it > 0 }?.let { stringResource(R.string.feature_timetable_mega_stats_part_substituted, it) },
					t.absent.takeIf { it > 0 }?.let { stringResource(R.string.feature_timetable_mega_stats_part_absent, it) },
				).joinToString(" · "),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			// Einordnung: wie oft wir die Lehrkraft haben und an wie vielen Tagen sie gefehlt hat
			val locale = androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.getDefault()
			val perWeek = result.lessonsPerWeek(t)
			Text(
				listOfNotNull(
					perWeek.takeIf { it > 0 }?.let {
						stringResource(R.string.feature_timetable_mega_stats_per_week, java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(locale)).format(it))
					},
					t.missedDays.takeIf { it > 0 }?.let {
						pluralStringResource(R.plurals.feature_timetable_mega_stats_missed_days, it, it)
					},
				).joinToString(" · "),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			if (t.missed > 0 && t.lessons < TimetableStatisticsResult.FEW_LESSONS) Text(
				stringResource(R.string.feature_timetable_mega_stats_few_lessons),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.tertiary
			)
		}
	}
}

@Composable
private fun CoverCard(coverers: List<TeacherStatistic>) {
	StatCard {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			coverers.forEach { t ->
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(t.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
					Text(
						pluralStringResource(R.plurals.feature_timetable_mega_stats_covered, t.covered, t.covered),
						style = MaterialTheme.typography.bodyMedium,
						fontWeight = FontWeight.Bold
					)
				}
			}
		}
	}
}

@Composable
private fun SubjectCard(s: SubjectStatistic) {
	StatCard {
		Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Text(
					s.displayName,
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.Bold,
					modifier = Modifier.weight(1f),
					maxLines = 1,
					overflow = TextOverflow.Ellipsis
				)
				Text(
					stringResource(R.string.feature_timetable_mega_stats_subject_line, s.missed, s.lessons),
					style = MaterialTheme.typography.bodyMedium
				)
			}
			StackedBar(s.lessons, s.cancelled, s.substituted, 0)
		}
	}
}

@Composable
private fun SectionTitle(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.titleMedium,
		fontWeight = FontWeight.Bold,
		modifier = Modifier.padding(top = 8.dp, start = 4.dp)
	)
}

@Composable
private fun InfoText(text: String) {
	Text(
		text,
		style = MaterialTheme.typography.bodySmall,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		textAlign = TextAlign.Center,
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp, vertical = 4.dp)
	)
}
