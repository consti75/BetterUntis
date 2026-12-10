package com.sapuseven.untis.feature.timetable.details

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.sapuseven.untis.core.model.timetable.ElementType
import com.sapuseven.untis.feature.timetable.navigation.PeriodTransitions

/** Welche Stunden die Details zeigen sollen (wie bisher die Navigations-Route) */
@Immutable
internal data class PeriodDetailsRequest(
	val id: Long,
	val type: ElementType,
	val page: Int,
	val periodIds: List<Long>,
	val initialPeriod: Int,
)

/**
 * MEGA Untis: Stunden-Details als Ebene über dem Stundenplan.
 *
 * Vorher waren die Details eine eigene Seite. Dabei wurde der Stundenplan im Hintergrund abgebaut
 * und beim Schließen in einem einzigen Bild komplett neu aufgebaut – das dauerte so lange, dass
 * die Ausblend-Animation übersprungen wurde. Jetzt bleibt der Stundenplan darunter einfach stehen.
 */
@Composable
internal fun PeriodDetailsOverlay(
	request: PeriodDetailsRequest?,
	sharedTransitionScope: SharedTransitionScope,
	onClose: () -> Unit,
	onElementClick: (id: Long?, type: ElementType?) -> Unit,
	modifier: Modifier = Modifier,
) {
	BackHandler(enabled = request != null, onBack = onClose)

	// Beim Ausblenden die zuletzt gezeigten Stunden weiter anzeigen
	var shown by remember { mutableStateOf(request) }
	if (request != null) shown = request

	AnimatedVisibility(
		visible = request != null,
		enter = PeriodTransitions.detailsEnter(),
		exit = PeriodTransitions.detailsPopExit(),
		modifier = modifier.fillMaxSize()
	) {
		val current = shown ?: return@AnimatedVisibility
		// Eigener Speicher für die ViewModels der Details: wird beim Schließen aufgeräumt
		val owner = rememberOverlayViewModelStoreOwner()
		CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
			val viewModel = hiltViewModel<PeriodDetailsViewModel, PeriodDetailsViewModel.Factory>(
				viewModelStoreOwner = owner,
				key = "period-${current.type}-${current.id}-${current.page}-${current.periodIds.hashCode()}"
			) { factory ->
				factory.create(
					id = current.id,
					type = current.type,
					page = current.page,
					periodIds = current.periodIds,
					initialPeriod = current.initialPeriod
				)
			}

			PeriodDetailsScreen(
				viewModel = viewModel,
				sharedTransitionScope = sharedTransitionScope,
				animatedVisibilityScope = this@AnimatedVisibility,
				useSharedBounds = false,
				initialPeriodId = current.periodIds[current.initialPeriod],
				onBackClick = onClose,
				onElementClick = { id, type ->
					onClose()
					onElementClick(id, type)
				}
			)
		}
	}
}

/**
 * Ein ViewModel-Speicher nur für die geöffnete Ebene. Erzeugt wird über die Fabrik der Seite
 * darunter (Hilt), geleert wird, sobald die Ebene verschwindet.
 */
@Composable
private fun rememberOverlayViewModelStoreOwner(): ViewModelStoreOwner {
	val parent = checkNotNull(LocalViewModelStoreOwner.current)
	val owner = remember(parent) { OverlayViewModelStoreOwner(parent) }
	DisposableEffect(owner) {
		onDispose { owner.viewModelStore.clear() }
	}
	return owner
}

private class OverlayViewModelStoreOwner(
	private val parent: ViewModelStoreOwner,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
	override val viewModelStore = ViewModelStore()

	override val defaultViewModelProviderFactory: ViewModelProvider.Factory
		get() = (parent as HasDefaultViewModelProviderFactory).defaultViewModelProviderFactory

	override val defaultViewModelCreationExtras: CreationExtras
		get() = (parent as HasDefaultViewModelProviderFactory).defaultViewModelCreationExtras
}
