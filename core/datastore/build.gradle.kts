import org.gradle.internal.extensions.stdlib.capitalized

plugins {
	alias(libs.plugins.betteruntis.android.library)
	alias(libs.plugins.betteruntis.hilt)
	alias(libs.plugins.protobuf)
	id("kotlinx-serialization")
}

android {
	namespace = "com.sapuseven.untis.core.datastore"

	defaultConfig {
		consumerProguardFiles("consumer-proguard-rules.pro")
	}
}

protobuf {
	protoc {
		artifact = libs.protobuf.protoc.get().toString()
	}

	generateProtoTasks {
		all().configureEach {
			builtins {
				register("kotlin") {
					option("lite")
				}
				register("java") {
					option("lite")
				}
			}
		}
	}

	androidComponents {
		onVariants(selector().all()) { variant ->
			afterEvaluate {
				val capName = variant.name.capitalized()
				// KSP2: Proto-Klassen zuerst erzeugen, damit KSP sie sieht
				tasks.named("ksp${capName}Kotlin") {
					dependsOn("generate${capName}Proto")
					(this as? com.google.devtools.ksp.gradle.KspAATask)?.kspConfig?.sourceRoots?.from(
						tasks.getByName("generate${capName}Proto").outputs
					)
				}
			}
		}
	}
}

dependencies {
	implementation(libs.kotlinx.serialization.json)

	api(libs.androidx.datastore)
	api(libs.protobuf.kotlin.lite)
	api(libs.sapuseven.protostore)
	api(projects.core.model)
	/*
	api(projects.core.datastoreProto)

	implementation(projects.core.common)*/
}
