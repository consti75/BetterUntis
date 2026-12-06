package com.sapuseven.untis.core.data.service

import com.sapuseven.untis.core.api.mobile.client.jsonrpc.UserDataJsonrpcApi
import com.sapuseven.untis.core.api.rest.Jwt
import com.sapuseven.untis.core.domain.auth.TokenProvider
import com.sapuseven.untis.core.model.user.User
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holt das Bearer-Token für die REST-API über die Mobile-API-Methode `getAuthToken`.
 * Authentifiziert wird mit Benutzername + Einmal-Code aus dem App-Schlüssel (QR-Code bzw. aus dem Passwort-Login).
 *
 * Tokens werden pro Benutzerprofil gespeichert und kurz vor Ablauf erneuert.
 */
@Singleton
class TokenProviderImpl @Inject constructor(
	private val api: UserDataJsonrpcApi,
	private val clock: Clock,
) : TokenProvider {

	private val mutex = Mutex()
	private val tokens = ConcurrentHashMap<Long, String>()

	override suspend fun getValidToken(user: User): String =
		mutex.withLock {
			val cached = tokens[user.id]
			if (cached != null && !isExpiringSoon(cached)) return@withLock cached

			val fresh = api.getAuthToken(user.school.api.jsonRpc, user.credentials?.user, user.credentials?.key).trim()
			tokens[user.id] = fresh
			fresh
		}

	override fun invalidate(user: User) {
		tokens.remove(user.id)
	}

	private fun isExpiringSoon(token: String): Boolean {
		// Unbekanntes Ablaufdatum: sicherheitshalber neu holen
		val exp = Jwt.expiresAtEpochSeconds(token) ?: return true
		return clock.now().epochSeconds >= exp - EXPIRY_MARGIN_SECONDS
	}

	private companion object {
		const val EXPIRY_MARGIN_SECONDS = 60
	}
}
