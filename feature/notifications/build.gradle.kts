plugins {
	alias(libs.plugins.betteruntis.android.feature)
	alias(libs.plugins.betteruntis.android.library.compose)
}

android {
	namespace = "com.sapuseven.untis.feature.notifications"
}

dependencies {
	implementation(projects.core.data)
	implementation(projects.core.domain)
	implementation(libs.androidx.work)
	lintChecks(projects.core.lint)
}
