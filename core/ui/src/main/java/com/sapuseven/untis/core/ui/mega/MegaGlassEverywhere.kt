package com.sapuseven.untis.core.ui.mega

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * MEGA Untis (experimentell): „Glas-Optik überall“.
 *
 * Die Optik der schwebenden Leiste – getönte, durchscheinende Flächen mit feinem hellem Rand –
 * gilt dann für Karten, Kopfzeilen und Seiten in der ganzen App. Hinter den Seiten liegt ein
 * sanfter Farbverlauf aus den Farben des Designs, der durch die Glasflächen schimmert.
 *
 * Alles hier wirkt nur, wenn die Einstellung an ist; sonst bleibt die App unverändert.
 * Hintergrund und Grundfläche des Farbschemas bleiben immer deckend (darauf beruhen
 * Kontrast-Berechnungen, Ebenen über dem Stundenplan und Dialoge).
 */

/** Ist „Glas-Optik überall“ eingeschaltet? */
@Composable
@ReadOnlyComposable
fun megaGlassEverywhere(): Boolean = LocalMegaDesign.current.glassEverywhere

/**
 * Seitenhintergrund mit sanftem Farbverlauf (deckend). Ohne „Glas-Optik überall“ passiert nichts.
 * Dazu gehört [megaScreenColor] für den Scaffold, damit der Verlauf sichtbar wird.
 */
@Composable
fun Modifier.megaBackdrop(): Modifier {
	if (!megaGlassEverywhere()) return this
	val scheme = MaterialTheme.colorScheme
	val dark = scheme.background.luminance() < 0.5f
	val base = scheme.background.copy(alpha = 1f)
	val first = scheme.primary.copy(alpha = if (dark) 0.36f else 0.32f)
	val second = scheme.tertiary.copy(alpha = if (dark) 0.30f else 0.26f)
	val third = scheme.secondary.copy(alpha = if (dark) 0.24f else 0.22f)
	return this.drawWithCache {
		val radius = size.maxDimension
		val glows = listOf(
			Brush.radialGradient(listOf(first, Color.Transparent), Offset(size.width * 0.08f, size.height * 0.04f), radius * 0.7f),
			Brush.radialGradient(listOf(second, Color.Transparent), Offset(size.width * 1.02f, size.height * 0.48f), radius * 0.55f),
			Brush.radialGradient(listOf(third, Color.Transparent), Offset(size.width * 0.12f, size.height * 1.02f), radius * 0.6f),
		)
		onDrawBehind {
			drawRect(base)
			glows.forEach { drawRect(it) }
		}
	}
}

/** Farbe für Scaffold/Seiten: durchsichtig bei „Glas-Optik überall“ (der Verlauf aus [megaBackdrop] scheint durch) */
@Composable
@ReadOnlyComposable
fun megaScreenColor(default: Color = MaterialTheme.colorScheme.background): Color =
	if (megaGlassEverywhere()) Color.Transparent else default

/** Kopfzeilen: durchsichtig, beim Scrollen eine getönte Glasfläche */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun megaTopBarColors(default: TopAppBarColors): TopAppBarColors =
	if (!megaGlassEverywhere()) default
	else default.copy(containerColor = Color.Transparent, scrolledContainerColor = MegaGlassDefaults.containerColor())

/** Karten: getönte Glasfläche statt der deckenden Farbe [default] */
@Composable
fun megaCardColors(default: CardColors = CardDefaults.cardColors(), selected: Boolean = false): CardColors =
	if (!megaGlassEverywhere()) default
	else default.copy(containerColor = MegaGlassDefaults.containerColor(selected))

/** Feiner Glasrand für Karten (null = kein Rand, wie bisher) */
@Composable
fun megaCardBorder(selected: Boolean = false): BorderStroke? =
	if (!megaGlassEverywhere()) null
	else BorderStroke(MegaGlassDefaults.EdgeWidth, MegaGlassDefaults.borderColor(selected))

/**
 * Für Listen-Seiten (Einstellungen): Listeneinträge und Kopfzeile werden durchsichtig,
 * damit sie auf dem Farbverlauf liegen statt als deckende Streifen.
 * Nur die Grundfläche ändert sich; Dialoge nutzen eigene Farben und bleiben deckend.
 */
@Composable
fun MegaGlassSurfaces(content: @Composable () -> Unit) {
	if (!megaGlassEverywhere()) return content()
	val scheme = MaterialTheme.colorScheme
	// Farbe bleibt erhalten (nur durchsichtig), damit Hell/Dunkel-Erkennung weiter stimmt
	val glassScheme = remember(scheme) { scheme.copy(surface = scheme.surface.copy(alpha = 0f)) }
	MaterialTheme(colorScheme = glassScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/** Ganze Seite mit Farbverlauf und durchsichtigen Listeneinträgen (siehe [MegaGlassSurfaces]) */
@Composable
fun MegaGlassPage(content: @Composable () -> Unit) {
	if (!megaGlassEverywhere()) return content()
	Box(Modifier.fillMaxSize().megaBackdrop()) {
		MegaGlassSurfaces(content)
	}
}
