package com.sapuseven.untis.core.domain.grades

import com.sapuseven.untis.core.model.grades.GradeBook
import kotlinx.coroutines.flow.Flow

/**
 * Selbst eingetragene Noten und Prüfungen (MEGA Untis).
 * Alles bleibt auf dem Handy, nichts wird an die Schule geschickt.
 */
interface GradeBookRepository {
	fun observe(userId: Long): Flow<GradeBook>

	suspend fun update(userId: Long, transform: (GradeBook) -> GradeBook)
}
