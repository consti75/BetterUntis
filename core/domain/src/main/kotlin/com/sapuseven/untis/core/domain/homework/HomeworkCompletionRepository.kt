package com.sapuseven.untis.core.domain.homework

import kotlinx.coroutines.flow.Flow

/**
 * Selbst abgehakte Hausaufgaben (MEGA Untis).
 *
 * WebUntis bietet Schülern keine offizielle Schnittstelle zum Abhaken an. Deshalb wird der Haken
 * auf dem Handy gespeichert. Er überschreibt den Wert vom Server: true = erledigt, false = offen.
 */
interface HomeworkCompletionRepository {
	/** Hausaufgaben-ID → selbst gesetzter Status */
	fun observe(userId: Long): Flow<Map<Long, Boolean>>

	suspend fun setCompleted(userId: Long, homeworkId: Long, completed: Boolean)

	/** Alle Haken eines Nutzers auf einmal ersetzen (Sicherung einlesen) */
	suspend fun replaceAll(userId: Long, values: Map<Long, Boolean>)
}

/** Wendet die eigenen Haken auf den Server-Wert an */
fun Map<Long, Boolean>.isCompleted(homeworkId: Long, serverValue: Boolean): Boolean = this[homeworkId] ?: serverValue
