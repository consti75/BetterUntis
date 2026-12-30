package com.sapuseven.untis.core.ui.onboarding

import com.sapuseven.untis.core.ui.mega.MegaTextButton
import com.sapuseven.untis.core.ui.mega.MegaTonalButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import android.content.Context
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import com.sapuseven.untis.core.ui.R
import com.sapuseven.untis.core.ui.common.HorizontalPagerIndicator
import com.sapuseven.untis.core.ui.mega.MegaGlassPage
import com.sapuseven.untis.core.ui.mega.glassCard
import com.sapuseven.untis.core.ui.mega.megaGlassEverywhere
import com.sapuseven.untis.core.ui.mega.megaScreenColor
import kotlinx.coroutines.launch

/**
 * MEGA Untis: kurze Einführung beim ersten Start. Erklärt Stundenplan, Jetzt/Nächste, Notizen,
 * „Mehr“, Info-Center, Benachrichtigungen und Einstellungen. Jederzeit wieder unter Einstellungen → Info.
 */
object Onboarding {
	private const val PREFS = "mega_onboarding"
	private const val KEY_DONE = "done"

	/** Einführung zeigen? Nur bei einer frischen Installation, die sie noch nicht gesehen hat. */
	fun pending(context: Context): Boolean {
		val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
		if (prefs.getBoolean(KEY_DONE, false)) return false
		val fresh = runCatching {
			val info = context.packageManager.getPackageInfo(context.packageName, 0)
			info.firstInstallTime == info.lastUpdateTime
		}.getOrDefault(false)
		if (!fresh) markDone(context) // wer die App schon hatte, bekommt sie nicht ungefragt
		return fresh
	}

	fun markDone(context: Context) {
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_DONE, true) }
	}
}

private data class OnboardingPage(
	val emoji: String,
	@StringRes val title: Int,
	@StringRes val text: Int,
	@ArrayRes val points: Int? = null,
	val newsButton: Boolean = false,
)

private val pages = listOf(
	OnboardingPage("👋", R.string.core_ui_onboarding_welcome_title, R.string.core_ui_onboarding_welcome_text),
	OnboardingPage("📅", R.string.core_ui_onboarding_timetable_title, R.string.core_ui_onboarding_timetable_text, R.array.core_ui_onboarding_timetable_points),
	OnboardingPage("⏱️", R.string.core_ui_onboarding_now_title, R.string.core_ui_onboarding_now_text),
	OnboardingPage("📌", R.string.core_ui_onboarding_notes_title, R.string.core_ui_onboarding_notes_text),
	OnboardingPage("✨", R.string.core_ui_onboarding_more_title, R.string.core_ui_onboarding_more_text, R.array.core_ui_onboarding_more_points),
	OnboardingPage("🔔", R.string.core_ui_onboarding_notify_title, R.string.core_ui_onboarding_notify_text, R.array.core_ui_onboarding_notify_points, newsButton = true),
	OnboardingPage("🎨", R.string.core_ui_onboarding_settings_title, R.string.core_ui_onboarding_settings_text, R.array.core_ui_onboarding_settings_points),
)

/**
 * Die Einführung als Vollbild-Fenster mit Seiten zum Wischen.
 * [onEnableNews]: schaltet die Meldungen für neue Nachrichten/Hausaufgaben/Prüfungen ein (null = Knopf ausblenden).
 */
@Composable
fun OnboardingDialog(
	onDismiss: () -> Unit,
	onEnableNews: (() -> Unit)? = null,
	newsEnabled: Boolean = false,
) {
	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
	) {
		MegaGlassPage {
			Surface(color = megaScreenColor(), contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxSize()) {
				OnboardingContent(onDismiss, onEnableNews, newsEnabled)
			}
		}
	}
}

@Composable
fun OnboardingContent(
	onDismiss: () -> Unit,
	onEnableNews: (() -> Unit)? = null,
	newsEnabled: Boolean = false,
) {
	val pagerState = rememberPagerState { pages.size }
	val scope = rememberCoroutineScope()
	val last = pagerState.currentPage == pages.lastIndex

	Column(
		Modifier
			.fillMaxSize()
			.safeDrawingPadding()
	) {
		Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
			if (!last) MegaTextButton(onClick = onDismiss) { Text(stringResource(R.string.core_ui_onboarding_skip)) }
			else Spacer(Modifier.height(48.dp))
		}

		HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
			PageContent(pages[index], onEnableNews, newsEnabled)
		}

		HorizontalPagerIndicator(
			pagerState = pagerState,
			activeColor = MaterialTheme.colorScheme.primary,
			inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
			modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp)
		)

		Row(
			Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically
		) {
			if (pagerState.currentPage > 0) {
				MegaTextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
					Text(stringResource(R.string.core_ui_onboarding_back))
				}
			} else Spacer(Modifier.size(1.dp))
			MegaButton(onClick = {
				if (last) onDismiss()
				else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
			}) {
				Text(stringResource(if (last) R.string.core_ui_onboarding_start else R.string.core_ui_onboarding_next))
			}
		}
	}
}

@Composable
private fun PageContent(page: OnboardingPage, onEnableNews: (() -> Unit)?, newsEnabled: Boolean) {
	Column(
		Modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 24.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center
	) {
		Box(
			Modifier
				.size(112.dp)
				.background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
			contentAlignment = Alignment.Center
		) {
			Text(page.emoji, fontSize = 52.sp)
		}
		Spacer(Modifier.height(24.dp))
		Text(
			stringResource(page.title),
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.Bold,
			textAlign = TextAlign.Center
		)
		Spacer(Modifier.height(12.dp))
		Text(
			stringResource(page.text),
			style = MaterialTheme.typography.bodyLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.widthIn(max = 480.dp)
		)
		page.points?.let { res ->
			Spacer(Modifier.height(20.dp))
			val shape = RoundedCornerShape(20.dp)
			Column(
				Modifier
					.widthIn(max = 480.dp)
					.fillMaxWidth()
					.then(
						if (megaGlassEverywhere()) Modifier.glassCard(shape, panel = true)
						else Modifier.background(MaterialTheme.colorScheme.surfaceContainer, shape)
					)
					.padding(16.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp)
			) {
				stringArrayResource(res).forEach { point ->
					Row {
						Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 10.dp))
						Text(point, style = MaterialTheme.typography.bodyMedium)
					}
				}
			}
		}
		if (page.newsButton && onEnableNews != null) {
			Spacer(Modifier.height(20.dp))
			MegaTonalButton(onClick = onEnableNews, enabled = !newsEnabled) {
				Text(
					stringResource(
						if (newsEnabled) R.string.core_ui_onboarding_news_enabled else R.string.core_ui_onboarding_news_enable
					)
				)
			}
		}
		Spacer(Modifier.height(16.dp))
	}
}
