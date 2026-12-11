package com.sapuseven.untis.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AnimatedPage
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CheckboxButton
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.HorizontalPagerScaffold
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.sapuseven.untis.core.model.wear.WearDay
import com.sapuseven.untis.core.model.wear.WearHomework
import com.sapuseven.untis.core.model.wear.WearLesson
import com.sapuseven.untis.core.model.wear.WearLessonState
import com.sapuseven.untis.core.model.wear.WearPayload
import com.sapuseven.untis.wear.Schedule.endTime
import com.sapuseven.untis.wear.Schedule.localDate
import com.sapuseven.untis.wear.Schedule.startTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		WatchStore.load(this)
		if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
			checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
		) {
			// Für die Nachfrage „Ist die Lehrkraft schon da?“ auf der Uhr
			requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
		}
		setContent {
			MaterialTheme {
				MegaWatchApp()
			}
		}
	}

	override fun onResume() {
		super.onResume()
		// Bei jedem Öffnen frische Daten vom Handy holen
		WatchStore.refresh(this)
	}
}

@Composable
private fun MegaWatchApp() {
	val payload by WatchStore.payload.collectAsState()
	val syncing by WatchStore.syncing.collectAsState()

	val navController = rememberSwipeDismissableNavController()

	AppScaffold(timeText = { TimeText() }) {
		// Wischen nach rechts auf der Detailseite = zurück
		SwipeDismissableNavHost(navController = navController, startDestination = "days") {
			composable("days") {
				val data = payload
				if (data == null || data.days.isEmpty()) {
					EmptyScreen(syncing)
				} else {
					DayPager(data) { day, lesson -> navController.navigate("lesson/${day.date}/${lesson.id}") }
				}
			}
			composable("lesson/{date}/{id}") { entry ->
				val date = entry.arguments?.getString("date").orEmpty()
				val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
				val data = payload
				val day = data?.days?.firstOrNull { it.date == date }
				val lesson = day?.lessons?.firstOrNull { it.id == id }
				if (data != null && day != null && lesson != null) LessonDetailScreen(data, day, lesson)
				else EmptyScreen(false)
			}
		}
	}
}

@Composable
internal fun EmptyScreen(syncing: Boolean) {
	val listState = rememberScalingLazyListState()
	ScreenScaffold(scrollState = listState) { padding ->
		ScalingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
			item {
				Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
					if (syncing) {
						CircularProgressIndicator(modifier = Modifier.size(32.dp))
						Spacer(Modifier.size(8.dp))
					}
					Text(
						text = stringResource(if (syncing) R.string.wear_syncing else R.string.wear_no_data),
						textAlign = TextAlign.Center,
						style = MaterialTheme.typography.bodyMedium,
					)
				}
			}
		}
	}
}

/** Immer ein Tag pro Seite – nach links/rechts wischen = Tag zurück/vor */
@Composable
private fun DayPager(payload: WearPayload, onLessonClick: (WearDay, WearLesson) -> Unit) {
	val days = payload.days
	// Neu aufbauen, wenn sich die Tage ändern (z. B. neue Woche), damit wieder "heute" gezeigt wird
	key(days.firstOrNull()?.date, days.size) {
		val pagerState = rememberPagerState(initialPage = Schedule.initialPage(days)) { days.size }
		HorizontalPagerScaffold(pagerState = pagerState) {
			HorizontalPager(state = pagerState) { page ->
				AnimatedPage(pageIndex = page, pagerState = pagerState) {
					DayScreen(payload, days[page], onLessonClick)
				}
			}
		}
	}
}

@Composable
private fun DayScreen(payload: WearPayload, day: WearDay, onLessonClick: (WearDay, WearLesson) -> Unit) {
	val context = LocalContext.current
	val date = day.localDate()
	val today = LocalDate.now()
	val homeworks = payload.homeworks.filter { it.due == day.date }
	val listState = rememberScalingLazyListState()

	ScreenScaffold(scrollState = listState) { padding ->
		ScalingLazyColumn(
			state = listState,
			contentPadding = padding,
			verticalArrangement = Arrangement.spacedBy(6.dp),
			modifier = Modifier.fillMaxSize()
		) {
			item {
				ListHeader {
					Column(horizontalAlignment = Alignment.CenterHorizontally) {
						Text(
							text = date?.let { Schedule.dayLabel(context, it, today) } ?: day.date,
							style = MaterialTheme.typography.titleMedium,
							color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
						)
						if (date != null && Schedule.dayLabel(context, date, today) != Schedule.shortDate(date)) {
							Text(
								text = Schedule.shortDate(date),
								style = MaterialTheme.typography.labelSmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant,
							)
						}
					}
				}
			}

			day.holiday?.let { name ->
				item { InfoBox("🎉 $name") }
			}

			if (day.lessons.isEmpty() && day.holiday == null) {
				item { InfoBox(stringResource(R.string.wear_no_lessons)) }
			}

			day.lessons.forEach { lesson ->
				item {
					LessonCard(lesson, payload, isNow = date == today && lesson.isRunningNow()) { onLessonClick(day, lesson) }
				}
			}

			if (homeworks.isNotEmpty()) {
				item {
					ListHeader {
						Text(stringResource(R.string.wear_homework_due_list), style = MaterialTheme.typography.labelMedium)
					}
				}
				homeworks.forEach { hw ->
					item {
						HomeworkRow(hw) { done -> WatchStore.setHomeworkDone(context, hw.id, done) }
					}
				}
			}

			item {
				Text(
					text = stringResource(
						R.string.wear_updated,
						Instant.ofEpochMilli(payload.generatedAt).atZone(ZoneId.systemDefault())
							.format(DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT))
					),
					style = MaterialTheme.typography.labelSmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					textAlign = TextAlign.Center,
					modifier = Modifier
						.fillMaxWidth()
						.padding(top = 4.dp)
				)
			}
		}
	}
}

private fun WearLesson.isRunningNow(): Boolean {
	val now = LocalTime.now()
	val s = startTime() ?: return false
	val e = endTime() ?: return false
	return now >= s && now < e
}

@Composable
private fun LessonCard(lesson: WearLesson, payload: WearPayload, isNow: Boolean, onClick: () -> Unit) {
	val background = lesson.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primaryContainer
	val content = lesson.color?.let { Color(Schedule.onColor(it)) } ?: MaterialTheme.colorScheme.onPrimaryContainer
	val cancelled = lesson.state == WearLessonState.CANCELLED
	val shape = RoundedCornerShape(payload.style.cornerRadius.coerceIn(4f, 24f).dp + 6.dp)

	Box(
		modifier = Modifier
			.fillMaxWidth()
			.then(if (isNow) Modifier.border(2.dp, Color.White, shape) else Modifier)
			.background(if (lesson.state == WearLessonState.PREVIEW) background.copy(alpha = 0.6f) else background, shape)
			.clip(shape)
			.clickable(onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 8.dp)
	) {
		Column(Modifier.fillMaxWidth()) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Text(
					text = "${lesson.start}–${lesson.end}",
					style = MaterialTheme.typography.labelSmall,
					color = content.copy(alpha = 0.85f),
					modifier = Modifier.weight(1f)
				)
				if (isNow) Badge(stringResource(R.string.wear_now), content)
				if (lesson.hasHomework) {
					Spacer(Modifier.width(4.dp))
					HomeworkBadge()
				}
			}
			Text(
				text = lesson.title,
				style = MaterialTheme.typography.titleSmall,
				fontWeight = if (payload.style.boldTitle) FontWeight.Bold else FontWeight.Normal,
				textDecoration = if (cancelled && lesson.strike) TextDecoration.LineThrough else null,
				color = content,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
			val details = listOf(lesson.rooms, lesson.teachers).filter { it.isNotBlank() }.joinToString(" · ")
			if (details.isNotBlank()) {
				Text(
					text = details,
					style = MaterialTheme.typography.bodySmall,
					color = content.copy(alpha = 0.9f),
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
			Schedule.stateLabel(LocalContext.current, lesson.state)?.let { label ->
				Text(
					text = label + (lesson.info?.let { " – $it" } ?: ""),
					style = MaterialTheme.typography.labelSmall,
					fontWeight = FontWeight.Bold,
					color = content,
					maxLines = 2,
					overflow = TextOverflow.Ellipsis,
				)
			} ?: lesson.info?.let {
				Text(it, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 2, overflow = TextOverflow.Ellipsis)
			}
		}
	}
}

@Composable
internal fun Badge(text: String, color: Color) {
	Box(
		modifier = Modifier
			.background(color.copy(alpha = 0.2f), RoundedCornerShape(50))
			.padding(horizontal = 6.dp, vertical = 1.dp)
	) {
		Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
	}
}

/** Gelbes Haus wie im Handy-Stundenplan */
@Composable
internal fun HomeworkBadge() {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.size(18.dp)
			.background(Color(0xFFFFC400), CircleShape)
			.border(1.5.dp, Color.White, CircleShape)
	) {
		Icon(
			painter = painterResource(R.drawable.ic_homework),
			contentDescription = stringResource(R.string.wear_homework_due),
			tint = Color(0xFF3E2A00),
			modifier = Modifier.size(12.dp)
		)
	}
}

@Composable
private fun HomeworkRow(hw: WearHomework, onChange: (Boolean) -> Unit) {
	CheckboxButton(
		checked = hw.completed,
		onCheckedChange = onChange,
		label = {
			Text(
				hw.subject,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
		},
		secondaryLabel = {
			Text(
				hw.text,
				maxLines = 3,
				overflow = TextOverflow.Ellipsis,
				textDecoration = if (hw.completed) TextDecoration.LineThrough else null,
			)
		},
		modifier = Modifier.fillMaxWidth()
	)
}

@Composable
internal fun InfoBox(text: String) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.fillMaxWidth()
			.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
			.padding(12.dp)
	) {
		Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
	}
}
