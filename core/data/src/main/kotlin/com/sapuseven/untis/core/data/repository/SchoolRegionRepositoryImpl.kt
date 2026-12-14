package com.sapuseven.untis.core.data.repository

import android.util.Log
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.region.GermanStateDetector
import com.sapuseven.untis.core.domain.region.SchoolRegionRepository
import com.sapuseven.untis.core.domain.region.SchoolStateSetting
import com.sapuseven.untis.core.domain.repository.SchoolRepository
import com.sapuseven.untis.core.model.region.GermanState
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Bundesland der Schule (MEGA Untis). Erkannt wird es aus der Adresse, die die Untis-Schulsuche
 * liefert. Fehlt die Adresse (ältere Profile), wird die Schule einmal über dieselbe Schulsuche
 * nachgeschlagen, die auch bei der Anmeldung benutzt wird. Das Ergebnis wird gespeichert.
 */
@Singleton
class SchoolRegionRepositoryImpl @Inject constructor(
	@Named("cacheDir") private val cacheDir: File,
	private val userSettings: UserSettingsDataSource,
	private val schoolRepository: SchoolRepository,
) : SchoolRegionRepository {
	companion object {
		private const val TAG = "SchoolRegion"
		private const val UNKNOWN = "?"
		private const val RETRY_UNKNOWN_MS = 7L * 24 * 60 * 60 * 1000
	}

	private val mutex = Mutex()
	private val memory = mutableMapOf<Long, String>()

	override suspend fun state(user: User): GermanState? {
		val manual = runCatching { userSettings.getSettings(user.id).first().schoolState }.getOrDefault(SchoolStateSetting.AUTO)
		return when (manual) {
			SchoolStateSetting.AUTO -> detectedState(user)
			SchoolStateSetting.NONE -> null
			else -> GermanState.fromCode(manual) ?: detectedState(user)
		}
	}

	override suspend fun detectedState(user: User): GermanState? = mutex.withLock {
		val key = "${user.school.name}|${user.school.address.orEmpty()}"
		memory[user.id]?.let { cached -> if (cached.substringBefore('#') == key) return decode(cached.substringAfter('#')) }

		// 1. Adresse im Profil
		GermanStateDetector.detect(user.school.address, user.school.displayName)?.let {
			memory[user.id] = "$key#${it.code}"
			return it
		}

		// 2. gespeichertes Ergebnis
		val file = File(cacheDir, "school_region/${user.id}.txt").apply { parentFile?.mkdirs() }
		val saved = file.takeIf { it.exists() }?.readText()?.lines()
		if (saved != null && saved.size >= 2 && saved[0] == key) {
			val fresh = saved[1] != UNKNOWN || System.currentTimeMillis() - file.lastModified() < RETRY_UNKNOWN_MS
			if (fresh) {
				memory[user.id] = "$key#${saved[1]}"
				return decode(saved[1])
			}
		}

		// 3. Schule einmal über die Untis-Schulsuche nachschlagen (liefert die Adresse)
		val looked = if (user.school.api.rest.isBlank() || user.school.name.isBlank()) null else runCatching {
			schoolRepository.searchSchool(user.school.name).getOrThrow()
		}.onFailure { Log.w(TAG, "Schule konnte nicht nachgeschlagen werden", it) }.getOrNull()
		val state = looked?.let { GermanStateDetector.detect(it.address, it.displayName) }
		val code = state?.code ?: UNKNOWN
		if (looked != null) runCatching { file.writeText("$key\n$code") }
		memory[user.id] = "$key#$code"
		state
	}

	private fun decode(code: String): GermanState? = GermanState.fromCode(code)
}
