package com.sapuseven.untis.core.domain.auth

import com.sapuseven.untis.core.model.user.User

interface TokenProvider {
	/** Liefert ein gültiges Bearer-Token (JWT) für die REST-API; erneuert es bei Bedarf. */
	suspend fun getValidToken(user: User): String

	/** Verwirft das gespeicherte Token, z. B. nach einer 401-Antwort. */
	fun invalidate(user: User) {}
}
