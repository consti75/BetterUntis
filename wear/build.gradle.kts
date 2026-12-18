import java.io.FileInputStream
import java.util.Date
import java.util.Properties

/*
 * MEGA Untis für Wear OS (z. B. Xiaomi Watch 2).
 *
 * Gleiche Paket-ID und gleicher Signier-Schlüssel wie die Handy-App – nur dann dürfen
 * Handy und Uhr über die Wear-OS-Datenschicht miteinander sprechen.
 */
plugins {
	alias(libs.plugins.betteruntis.android.application)
	alias(libs.plugins.betteruntis.android.application.compose)
}

android {
	namespace = "com.sapuseven.untis.wear"

	defaultConfig {
		applicationId = "de.consti75.stundenplan"
		minSdk = 30
		versionCode = (Date().time / 1000 / 60).toInt()
		versionName = "2.9.11"
	}

	val keystoreFile = rootProject.file("app/release.keystore")
	val signingProperties = Properties().apply {
		val propertiesFile = rootProject.file("app/signing.properties")
		if (propertiesFile.exists()) FileInputStream(propertiesFile).use { load(it) }
	}
	val keystorePassword = signingProperties["keystorePassword"] as String? ?: System.getenv("KEYSTORE_PASSWORD")
	val hasReleaseKeystore = keystoreFile.exists() && !keystorePassword.isNullOrEmpty()

	signingConfigs {
		if (hasReleaseKeystore) {
			create("release") {
				storeFile = keystoreFile
				storePassword = keystorePassword
				keyAlias = signingProperties["keyAlias"] as String? ?: System.getenv("KEY_ALIAS")?.takeIf { it.isNotEmpty() } ?: "megauntis"
				keyPassword = signingProperties["keyPassword"] as String? ?: System.getenv("KEY_PASSWORD")?.takeIf { it.isNotEmpty() } ?: keystorePassword
			}
		}
	}

	buildTypes {
		debug {
			applicationIdSuffix = ".debug"
		}
		release {
			isMinifyEnabled = false
			signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
		}
	}

	lint {
		disable += "MissingTranslation"
		disable += "ResourceName"
	}
}

dependencies {
	implementation(projects.core.model)

	implementation(libs.androidx.activity.compose)
	implementation(libs.wear.compose.material3)
	implementation(libs.wear.compose.foundation)
	implementation(libs.wear.compose.navigation)
	implementation(libs.wear.tiles)
	implementation(libs.wear.protolayout)
	implementation(libs.wear.protolayout.material)
	implementation(libs.wear.protolayout.expression)
	implementation(libs.wear.complications.data.source)
	implementation(libs.androidx.concurrent.futures)
	implementation(libs.play.services.wearable)
	implementation(libs.kotlinx.coroutines)
	implementation(libs.kotlinx.serialization.json)
}
