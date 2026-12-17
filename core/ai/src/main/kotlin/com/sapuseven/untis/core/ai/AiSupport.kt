package com.sapuseven.untis.core.ai

import android.os.Build
import android.os.Process

/**
 * Kann dieses Gerät die lokale KI ausführen?
 *
 * LiteRT-LM gibt es nur für 64-Bit-Prozessoren (arm64-v8a, x86_64) und ab Android 7.
 * Auf allen anderen Geräten bleibt die KI aus und die Einstellungen erklären, warum.
 */
object AiSupport {
	enum class Reason { OK, ANDROID_TOO_OLD, NOT_64_BIT }

	val reason: Reason by lazy {
		when {
			Build.VERSION.SDK_INT < Build.VERSION_CODES.N -> Reason.ANDROID_TOO_OLD
			!Process.is64Bit() -> Reason.NOT_64_BIT
			Build.SUPPORTED_64_BIT_ABIS.none { it == "arm64-v8a" || it == "x86_64" } -> Reason.NOT_64_BIT
			else -> Reason.OK
		}
	}

	val isSupported: Boolean get() = reason == Reason.OK
}
