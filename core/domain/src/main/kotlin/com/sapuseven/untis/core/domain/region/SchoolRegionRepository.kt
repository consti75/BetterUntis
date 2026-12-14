package com.sapuseven.untis.core.domain.region

import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.user.User

/** Bundesland der Schule eines Profils (MEGA Untis). */
interface SchoolRegionRepository {
	/** Das gültige Bundesland: selbst gewählt, sonst erkannt; `null` = keins (z. B. Schule nicht in Deutschland) */
	suspend fun state(user: User): GermanState?

	/** Nur das automatisch erkannte Bundesland (aus der Adresse der Schule) */
	suspend fun detectedState(user: User): GermanState?
}

/** Wert von `schoolState` in den Einstellungen: "" = automatisch, "-" = keins, sonst Kürzel */
object SchoolStateSetting {
	const val AUTO = ""
	const val NONE = "-"
}
