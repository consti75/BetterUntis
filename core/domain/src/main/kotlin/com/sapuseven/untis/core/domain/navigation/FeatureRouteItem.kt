package com.sapuseven.untis.core.domain.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

data class FeatureRouteItem(
	@field:DrawableRes val icon: Int,
	@field:StringRes val label: Int,
	val route: Any,
	/** Wo der Eintrag in der Seitenleiste steht (MEGA Untis) */
	val group: FeatureRouteGroup = FeatureRouteGroup.MAIN,
)

/** Abschnitte der Seitenleiste */
enum class FeatureRouteGroup {
	/** Direkt unter den Favoriten: Prüfungen, Hausaufgaben, Fehlzeiten, Nachrichten */
	MAIN,
	/** Im aufklappbaren Punkt „Klassen, Lehrer & Räume“ (z. B. Freie Räume) */
	SCHOOL,
	/** Ganz unten (Einstellungen) */
	BOTTOM,
}
