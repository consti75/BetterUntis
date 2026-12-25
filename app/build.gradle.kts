import java.io.FileInputStream
import java.util.Date
import java.util.Properties

plugins {
	alias(libs.plugins.betteruntis.android.application)
	alias(libs.plugins.betteruntis.android.application.compose)
	alias(libs.plugins.betteruntis.android.application.sentry)
	alias(libs.plugins.betteruntis.android.flavors)
	alias(libs.plugins.betteruntis.hilt)

	alias(libs.plugins.mikepenz.aboutlibraries)
	alias(libs.plugins.mannodermaus.android.junit5)
	alias(libs.plugins.kotlin.parcelize)
}

// Auto-generates a new version code every minute
fun generateVersionCode(): Int {
	return (Date().time / 1000 / 60).toInt()
}

android {
	namespace = "com.sapuseven.untis"

	defaultConfig {
		// Eigene Paket-ID, damit die App neben dem originalen BetterUntis installiert werden kann.
		// ACHTUNG: Nicht mehr ändern, sonst lassen sich Updates nicht mehr über die alte Version installieren.
		applicationId = "de.consti75.stundenplan"
		versionCode = generateVersionCode()
		// Stabile Version für alle: „[stabil]“ in die Commit-Nachricht. Der Commit muss eine Datei
		// außerhalb von README/docs ändern – sonst startet GitHub keinen Build (auch kein leerer Commit).
		// Dafür reicht es, diese Zeile anzupassen – zuletzt stabil freigegeben: 3.0.2
		versionName = "3.0.2"
		// MEGA Untis: Build-Nummer aus GitHub Actions (für den Update-Vergleich, 0 = selbst gebaut)
		buildConfigField("int", "CI_BUILD", (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0).toString())

		testInstrumentationRunner = "com.sapuseven.untis.HiltTestRunner"
	}

	/*
	 * Signierung:
	 * Der Keystore wird in GitHub Actions aus dem Secret KEYSTORE_BASE64 nach app/release.keystore geschrieben.
	 * Das Passwort kommt aus dem Secret KEYSTORE_PASSWORD (gilt für Keystore und Schlüssel).
	 * Lokal kann alternativ eine Datei app/signing.properties mit keystorePassword=... angelegt werden.
	 * Ohne Keystore wird mit dem Android-Debug-Schlüssel signiert (nur für Tests, Updates sind dann nicht kompatibel).
	 */
	val keystoreFile = file("release.keystore")
	val signingProperties = Properties().apply {
		val propertiesFile = file("signing.properties")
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
			versionNameSuffix = "-DEBUG"
		}

		release {
			// R8 optimiert den Code (spürbar flüssiger, kleinere APK). Namen bleiben erhalten
			// (-dontobfuscate in proguard-rules.pro), damit Fehlerprotokolle lesbar bleiben.
			isMinifyEnabled = true
			isShrinkResources = false
			proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

			signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
		}
	}

	packaging {
		resources.excludes.add("META-INF/gradle/incremental.annotation.processors")
		// Lokale KI läuft nur auf 64-Bit-Geräten: die 32-Bit-Hilfsbibliothek wäre nur Ballast
		jniLibs.excludes.add("lib/armeabi-v7a/libLiteRt.so")
		// Native Bibliotheken komprimiert in die APK (sonst +35 MB Download); Android entpackt sie beim Installieren
		jniLibs.useLegacyPackaging = true
	}

	lint {
		disable += "MissingTranslation"
		// Altlasten aus dem laufenden Modul-Umbau des Original-Projekts; blockieren sonst den Release-Build
		disable += "ResourceName"
		disable += "ExtraTranslation"
		disable += "MissingDefaultResource"
	}
}

aboutLibraries {
	collect.includePlatform = false
	library.duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
}

dependencies {
	implementation(projects.feature.glance)
	implementation(projects.feature.automute)
	implementation(projects.feature.infocenter)
	implementation(projects.feature.login)
	implementation(projects.feature.notifications)
	implementation(projects.feature.roomfinder)
	implementation(projects.feature.settings)
	implementation(projects.feature.timetable)

	implementation(projects.core.ai)
	implementation(projects.core.api)
	implementation(projects.core.data)
	implementation(projects.core.database)
	implementation(projects.core.datastore)
	implementation(projects.core.domain)
	implementation(projects.core.ui)

	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.compose.material3)
	implementation(libs.androidx.core.splashscreen)
	implementation(libs.androidx.hilt.navigation.compose)
	implementation(libs.androidx.hilt.work)
	implementation(libs.androidx.lifecycle)
	implementation(libs.androidx.work)
	implementation(libs.material)
	implementation(libs.coil)
	implementation(libs.play.services.wearable)
	implementation(libs.kotlinx.serialization.json)

	ksp(libs.hilt.compiler)
	ksp(libs.androidx.hilt.compiler)

	kspTest(libs.hilt.compiler)

	// TODO: Move to feature module
	implementation(libs.mikepenz.aboutlibraries.core)
	implementation(libs.mikepenz.aboutlibraries.compose)

	// TODO: Move to relevant modules
	implementation(libs.ktor.client.cio)
	implementation(libs.ktor.client.content.negotiation)
	implementation(libs.ktor.serialization)

	// TODO: Move to relevant modules
	implementation(libs.andrew0000.cache)

	//implementation(libs.accompanist.swiperefresh)
	//implementation(libs.accompanist.systemuicontroller)
	//implementation(libs.accompanist.permissions)
	//implementation(libs.androidx.appcompat)
	//implementation(platform(libs.androidx.compose.bom))
	//implementation(libs.androidx.compose.animation)
	//implementation(libs.androidx.compose.runtime.livedata)
	//implementation(libs.androidx.compose.ui)
	//implementation(libs.androidx.compose.ui.tooling)
	//implementation(libs.androidx.constraintlayout)
	//implementation(libs.androidx.datastore)
	//implementation(libs.androidx.fragment)
	//implementation(libs.androidx.lifecycle.viewModelCompose)
	//implementation(libs.androidx.navigation.compose)
	//implementation(libs.androidx.preference)
	//implementation(libs.androidx.recyclerview)
	//implementation(libs.androidx.swiperefreshlayout)
	//implementation(libs.colormath)
	//implementation(libs.fuel)
	//implementation(libs.fuel.coroutines)
	//implementation(libs.fuel.serialization)
	//implementation(libs.hilt.android)
	//implementation(libs.hilt.compiler)
	//implementation(libs.kotlin.reflect)
	//implementation(libs.kotlinx.coroutines)
	//implementation(libs.kotlinx.serialization.cbor)
	//implementation(libs.material)
	//implementation(libs.material.theme.adapter)
	//implementation(libs.androidx.transition.ktx)
	//implementation(libs.fornewid.placeholder.material3)
	//implementation(libs.fornewid.material.motion.compose.core)

	//coreLibraryDesugaring(libs.android.desugarJdkLibs)

	//ksp(libs.androidx.hilt.compiler)
	//ksp(libs.dagger.compiler)

	//testImplementation(libs.junit.jupiter.api)
	//testImplementation(libs.junit.jupiter.params)
	//testRuntimeOnly(libs.junit.jupiter.engine)
	//testRuntimeOnly(libs.junit.vintage.engine)

	//testImplementation(libs.junit)
	//testImplementation(libs.mock)
	//testImplementation(libs.mockito)
	//testImplementation(libs.hamcrest)
	//testImplementation(libs.hamcrest.library)

	//androidTestImplementation(libs.androidx.test)
	//androidTestImplementation(libs.androidx.test.runner)
	//androidTestImplementation(libs.androidx.compose.ui.test)
	//androidTestImplementation(libs.hilt.android.testing)
	//debugImplementation(libs.androidx.compose.ui.test.manifest)
}
