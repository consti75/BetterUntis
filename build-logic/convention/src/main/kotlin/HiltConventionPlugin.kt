import com.android.build.gradle.api.AndroidBasePlugin
import com.sapuseven.untis.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.dependencies

class HiltConventionPlugin : Plugin<Project> {
	override fun apply(target: Project) {
		with(target) {
			apply(plugin = "com.google.devtools.ksp")

			dependencies {
				"ksp"(libs.findLibrary("hilt.compiler").get())
				// Hilt muss Klassen lesen können, die mit Kotlin 2.4 gebaut sind
				"ksp"(libs.findLibrary("kotlin.metadata.jvm").get())
			}

			// Add support for Jvm Module, base on org.jetbrains.kotlin.jvm
			pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
				dependencies {
					"implementation"(libs.findLibrary("hilt.core").get())
				}
			}

			/** Add support for Android modules, based on [AndroidBasePlugin] */
			pluginManager.withPlugin("com.android.base") {
				apply(plugin = "dagger.hilt.android.plugin")
				dependencies {
					"implementation"(libs.findLibrary("hilt.android").get())
				}
			}
		}
	}
}
