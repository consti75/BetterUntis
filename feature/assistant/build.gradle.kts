plugins {
	alias(libs.plugins.betteruntis.android.feature)
	alias(libs.plugins.betteruntis.android.library.compose)
}

android {
	namespace = "com.sapuseven.untis.feature.assistant"
}

dependencies {
	implementation(projects.core.domain)
	implementation(projects.core.ai)
	implementation(projects.core.datastore)
	implementation(projects.feature.infocenter)
	lintChecks(projects.core.lint)
}
