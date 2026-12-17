plugins {
	alias(libs.plugins.betteruntis.android.library)
	alias(libs.plugins.betteruntis.hilt)
}

android {
	namespace = "com.sapuseven.untis.core.ai"
}

dependencies {
	implementation(projects.core.datastore)
	implementation(libs.kotlinx.coroutines)

	// Lokale KI (LiteRT-LM). Nur die CPU wird genutzt – der GPU-Teil bleibt draußen und spart Platz.
	// kotlin-reflect braucht nur `tool(ToolSet)` (Werkzeuge per Reflexion) – das nutzen wir nicht
	// (Werkzeuge kommen als JSON), also spart das Weglassen rund 3 MB.
	implementation(libs.litertlm) {
		exclude(group = "com.google.ai.edge.litert", module = "litert-gpu")
		exclude(group = "org.jetbrains.kotlin", module = "kotlin-reflect")
	}
}
