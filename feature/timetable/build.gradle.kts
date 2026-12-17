plugins {
	alias(libs.plugins.betteruntis.android.feature)
	alias(libs.plugins.betteruntis.android.library.compose)
}

android {
	namespace = "com.sapuseven.untis.feature.timetable"
}

dependencies {
	implementation(projects.core.domain)
	implementation(projects.core.ai)
	implementation(libs.androidx.compose.animation)
	implementation(libs.androidx.animation)
	implementation(libs.coil)
	implementation(libs.zxing) // MEGA Untis: QR-Code für Profile
	lintChecks(projects.core.lint)
}
