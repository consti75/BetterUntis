import com.android.build.api.dsl.ApplicationExtension
import com.sapuseven.untis.libs
import io.sentry.android.gradle.extensions.SentryPluginExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidApplicationSentryConventionPlugin : Plugin<Project> {
	override fun apply(target: Project) {
		with(target) {
			apply(plugin = "io.sentry.android.gradle")

			dependencies {
				"implementation"(libs.findLibrary("sentry.android").get())
				"implementation"(libs.findLibrary("sentry.compose.android").get())
			}

			extensions.configure<ApplicationExtension> {
				// Fork: Keine Absturzberichte an den Sentry-Server des Original-Projekts senden.
				// Optional kann über die Umgebungsvariable SENTRY_DSN ein eigener Sentry-Server eingetragen werden.
				defaultConfig.buildConfigField("String", "SENTRY_DSN", "\"${System.getenv("SENTRY_DSN") ?: ""}\"")
				// Optional: E-Mail-Adresse, an die "Fehler melden" Berichte direkt schicken kann (GitHub-Secret REPORT_EMAIL).
				defaultConfig.buildConfigField("String", "REPORT_EMAIL", "\"${(System.getenv("REPORT_EMAIL") ?: "").replace("\"", "")}\"")
			}

			extensions.configure<SentryPluginExtension> {
				autoUploadProguardMapping.set(System.getenv("SENTRY_PROJECT") != null)
			}
		}
	}
}
