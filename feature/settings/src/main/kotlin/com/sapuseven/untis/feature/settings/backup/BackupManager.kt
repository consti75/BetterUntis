package com.sapuseven.untis.feature.settings.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import com.sapuseven.untis.core.datastore.model.Settings
import com.sapuseven.untis.core.datastore.model.UserSettings
import com.sapuseven.untis.core.domain.changes.ChangeWatchController
import com.sapuseven.untis.core.domain.grades.GradeBookRepository
import com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository
import com.sapuseven.untis.core.domain.homework.HomeworkReminderController
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.grades.GradeBook
import com.sapuseven.untis.core.model.user.User
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sicherung der eigenen Daten als ZIP-Datei (MEGA Untis).
 *
 * Enthalten sind pro Profil: Einstellungen (Design, Farben, Erinnerungen …), Noten, eigene Prüfungen,
 * abgehakte Hausaufgaben und die Fach-Bilder. **Nicht** enthalten sind Passwörter, Tokens und
 * Zugangsschlüssel – die liegen in der Profil-Datenbank und werden nie angefasst.
 *
 * Aufbau der Datei (Format [FORMAT_VERSION]):
 * ```
 * manifest.json                 Version, Datum, Profile (Schule, Benutzername, Anzeigename)
 * profiles/<id>/settings.pb     Einstellungen (Protobuf, Bildpfade relativ: images/<name>)
 * profiles/<id>/grades.json     Noten und eigene Prüfungen
 * profiles/<id>/homework_done.json  selbst abgehakte Hausaufgaben
 * profiles/<id>/teacher_lateness.json  erfasste Verspätungen der Lehrkräfte (falls vorhanden)
 * profiles/<id>/lesson_notes.json  eigene Notizen zu Stunden (falls vorhanden)
 * images/<name>                 Fach-Bilder
 * ```
 * Spätere App-Versionen lesen ältere Formate weiter; unbekannte Dateien werden übersprungen.
 */
@Singleton
class BackupManager @Inject constructor(
	@ApplicationContext private val context: Context,
	private val dataStore: DataStore<Settings>,
	private val userRepository: UserRepository,
	private val gradeBookRepository: GradeBookRepository,
	private val homeworkCompletion: HomeworkCompletionRepository,
	private val teacherLateness: com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository,
	private val teacherLatenessPrompts: com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController,
	private val lessonNotes: com.sapuseven.untis.core.domain.notes.LessonNoteRepository,
	private val lessonNoteReminders: com.sapuseven.untis.core.domain.notes.LessonNoteReminderController,
	private val changeWatchController: ChangeWatchController,
	private val homeworkReminderController: HomeworkReminderController,
) {
	companion object {
		const val FORMAT_VERSION = 1
		const val MIME_TYPE = "application/zip"
		const val AUTO_PREFIX = "MEGA-Untis-Auto-"
		const val AUTO_KEEP = 5
		private const val IMAGE_DIR = "subject_images"
		private const val MAX_ENTRY_BYTES = 30L * 1024 * 1024

		fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
	}

	private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
	private val doneSerializer = MapSerializer(Long.serializer(), Boolean.serializer())

	// ---------------------------------------------------------------- Export

	/** Schreibt die Sicherung in [out]; gibt die Zahl der Profile zurück */
	suspend fun export(out: OutputStream): Int = withContext(Dispatchers.IO) {
		val users = userRepository.getAllUsers()
		val allSettings = dataStore.data.first().userSettingsMap
		val images = mutableMapOf<String, File>() // Name in der Sicherung -> Datei

		ZipOutputStream(out.buffered()).use { zip ->
			val profiles = users.map { user ->
				val settings = allSettings[user.id] ?: UserSettings.getDefaultInstance()
				val portable = settings.toBuilder().apply {
					// Absolute Pfade gelten nur auf diesem Handy → relativ speichern
					val relative = subjectImagesMap.mapNotNull { (subject, path) ->
						val file = File(path)
						if (!file.isFile) return@mapNotNull null
						images[file.name] = file
						subject to "images/${file.name}"
					}.toMap()
					clearSubjectImages()
					putAllSubjectImages(relative)
					clearTimetableHighlightDemoUntil()
				}.build()
				zip.putFile("profiles/${user.id}/settings.pb", portable.toByteArray())

				val book = gradeBookRepository.observe(user.id).first()
				zip.putFile("profiles/${user.id}/grades.json", json.encodeToString(GradeBook.serializer(), book).toByteArray())

				val done = homeworkCompletion.observe(user.id).first()
				zip.putFile("profiles/${user.id}/homework_done.json", json.encodeToString(doneSerializer, done).toByteArray())

				teacherLateness.exportJson(user.id)?.let {
					zip.putFile("profiles/${user.id}/teacher_lateness.json", it.toByteArray())
				}
				lessonNotes.exportJson(user.id)?.let {
					zip.putFile("profiles/${user.id}/lesson_notes.json", it.toByteArray())
				}

				BackupProfile(
					id = user.id,
					school = user.school.name,
					schoolDisplayName = user.school.displayName,
					userName = user.credentials?.user ?: "",
					displayName = user.displayName.ifBlank { user.name },
					grades = book.grades.size,
					ownExams = book.ownExams.size,
					homeworkDone = done.count { it.value },
					subjectImages = portable.subjectImagesCount,
					subjectColors = settings.subjectColorsCount,
				)
			}

			images.forEach { (name, file) ->
				zip.putNextEntry(ZipEntry("images/$name"))
				file.inputStream().use { it.copyTo(zip) }
				zip.closeEntry()
			}

			val manifest = BackupManifest(
				format = FORMAT_VERSION,
				app = "MEGA Untis",
				appVersion = appVersion(),
				created = System.currentTimeMillis(),
				profiles = profiles,
			)
			zip.putFile("manifest.json", json.encodeToString(BackupManifest.serializer(), manifest).toByteArray())
		}
		users.size
	}

	// ---------------------------------------------------------------- Import

	/** Liest eine Sicherung ein und ordnet ihre Profile den Profilen auf diesem Handy zu */
	suspend fun preview(uri: Uri): BackupPreview = withContext(Dispatchers.IO) {
		val content = read(uri)
		val manifest = content.manifest ?: throw BackupException(BackupException.Reason.NOT_A_BACKUP)
		if (manifest.format > FORMAT_VERSION) throw BackupException(BackupException.Reason.TOO_NEW)
		val users = userRepository.getAllUsers()
		val active = runCatching { userRepository.getActiveUser() }.getOrNull()
		BackupPreview(manifest, manifest.profiles.map { profile ->
			BackupPreview.Entry(profile, match(profile, users, active, manifest.profiles.size))
		})
	}

	/**
	 * Übernimmt die Sicherung. [replace] = true: Daten der zugeordneten Profile werden ersetzt;
	 * false: zusammenführen (vorhandene Noten, Haken und Fachfarben bleiben, Neues kommt dazu).
	 * Gibt die Zahl der übernommenen Profile zurück.
	 */
	suspend fun import(uri: Uri, replace: Boolean): Int = withContext(Dispatchers.IO) {
		val content = read(uri)
		val manifest = content.manifest ?: throw BackupException(BackupException.Reason.NOT_A_BACKUP)
		if (manifest.format > FORMAT_VERSION) throw BackupException(BackupException.Reason.TOO_NEW)
		val users = userRepository.getAllUsers()
		val active = runCatching { userRepository.getActiveUser() }.getOrNull()

		var count = 0
		manifest.profiles.forEach { profile ->
			val target = match(profile, users, active, manifest.profiles.size) ?: return@forEach
			val prefix = "profiles/${profile.id}/"

			content.files[prefix + "settings.pb"]?.let { bytes ->
				val backup = runCatching { UserSettings.parseFrom(bytes) }.getOrNull() ?: return@let
				importSettings(target.id, backup, content, replace)
			}
			content.files[prefix + "grades.json"]?.let { bytes ->
				val backup = runCatching { json.decodeFromString(GradeBook.serializer(), bytes.decodeToString()) }.getOrNull() ?: return@let
				gradeBookRepository.update(target.id) { current -> if (replace) backup else mergeGrades(current, backup) }
			}
			content.files[prefix + "homework_done.json"]?.let { bytes ->
				val backup = runCatching { json.decodeFromString(doneSerializer, bytes.decodeToString()) }.getOrNull() ?: return@let
				val current = homeworkCompletion.observe(target.id).first()
				homeworkCompletion.replaceAll(target.id, if (replace) backup else backup + current)
			}
			content.files[prefix + "teacher_lateness.json"]?.let { bytes ->
				runCatching { teacherLateness.importJson(target.id, bytes.decodeToString(), replace) }
			}
			content.files[prefix + "lesson_notes.json"]?.let { bytes ->
				runCatching { lessonNotes.importJson(target.id, bytes.decodeToString(), replace) }
			}
			count++
		}

		runCatching { changeWatchController.refresh() }
		runCatching { homeworkReminderController.refresh() }
		runCatching { teacherLatenessPrompts.refresh() }
		runCatching { lessonNoteReminders.refresh() }
		count
	}

	private suspend fun importSettings(userId: Long, backup: UserSettings, content: Content, replace: Boolean) {
		// Fach-Bilder in den App-Speicher kopieren und Pfade wieder absolut machen
		val imageDir = File(context.filesDir, IMAGE_DIR).apply { mkdirs() }
		val images = backup.subjectImagesMap.mapNotNull { (subject, relative) ->
			val bytes = content.files[relative] ?: return@mapNotNull null
			val name = relative.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
			val file = File(imageDir, name)
			if (!file.exists() || file.length() != bytes.size.toLong()) file.writeBytes(bytes)
			subject to file.absolutePath
		}.toMap()

		dataStore.updateData { data ->
			val current = data.userSettingsMap[userId] ?: UserSettings.getDefaultInstance()
			val merged = backup.toBuilder().apply {
				clearSubjectImages()
				if (replace) {
					putAllSubjectImages(images)
				} else {
					// Zusammenführen: eigene Fachfarben und -bilder auf diesem Handy haben Vorrang
					putAllSubjectImages(images + current.subjectImagesMap)
					putAllSubjectColors(subjectColorsMap + current.subjectColorsMap)
				}
				// Hängt von Berechtigungen dieses Handys ab
				automuteEnable = current.automuteEnable
				timetableHighlightDemoUntil = 0
			}.build()
			data.toBuilder().putUserSettings(userId, merged).build()
		}
	}

	private fun mergeGrades(current: GradeBook, backup: GradeBook): GradeBook {
		var nextId = (current.grades.maxOfOrNull { it.id } ?: 0L)
			.coerceAtLeast(current.ownExams.maxOfOrNull { it.id } ?: 0L)
			.coerceAtLeast(current.ownHomework.maxOfOrNull { it.id } ?: 0L) + 1
		val gradeKeys = current.grades.map { listOf(it.subject, it.type, it.value, it.points, it.date, it.note) }.toSet()
		val examKeys = current.ownExams.map { listOf(it.subject, it.type, it.date, it.note) }.toSet()
		val newGrades = backup.grades
			.filter { listOf(it.subject, it.type, it.value, it.points, it.date, it.note) !in gradeKeys }
			.map { it.copy(id = nextId++) }
		val newExams = backup.ownExams
			.filter { listOf(it.subject, it.type, it.date, it.note) !in examKeys }
			.map { it.copy(id = nextId++) }
		val homeworkKeys = current.ownHomework.map { listOf(it.subject, it.due, it.text) }.toSet()
		val newHomework = backup.ownHomework
			.filter { listOf(it.subject, it.due, it.text) !in homeworkKeys }
			.map { it.copy(id = nextId++) }
		return current.copy(
			grades = current.grades + newGrades,
			ownExams = current.ownExams + newExams,
			ownHomework = current.ownHomework + newHomework,
			mainSubjects = backup.mainSubjects + current.mainSubjects,
			pointYears = backup.pointYears + current.pointYears,
			pointWeights = (backup.pointWeights.keys + current.pointWeights.keys).associateWith {
				backup.pointWeights[it].orEmpty() + current.pointWeights[it].orEmpty()
			},
		)
	}

	/**
	 * Passendes Profil auf diesem Handy: gleiche Schule und gleicher Benutzername, sonst gleiche Schule
	 * und gleicher Anzeigename. Enthält die Sicherung nur ein Profil, wird notfalls das aktive genommen.
	 */
	private fun match(profile: BackupProfile, users: List<User>, active: User?, profileCount: Int): User? {
		val sameSchool = users.filter { it.school.name.equals(profile.school, ignoreCase = true) }
		return sameSchool.firstOrNull { profile.userName.isNotEmpty() && it.credentials?.user.equals(profile.userName, ignoreCase = true) }
			?: sameSchool.firstOrNull { profile.userName.isEmpty() && it.credentials == null }
			?: sameSchool.firstOrNull { it.displayName.isNotBlank() && it.displayName == profile.displayName }
			?: sameSchool.singleOrNull()
			?: active?.takeIf { profileCount == 1 }
	}

	// ---------------------------------------------------------------- Automatische Sicherung

	/**
	 * Legt eine neue Sicherung im Ordner [treeUri] an und löscht ältere automatische Sicherungen,
	 * sodass höchstens [AUTO_KEEP] übrig bleiben.
	 */
	suspend fun autoBackup(treeUri: Uri): Unit = withContext(Dispatchers.IO) {
		val resolver = context.contentResolver
		val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
		val name = "$AUTO_PREFIX${today()}.zip"

		// Gleicher Tag: alte Datei ersetzen
		listChildren(treeUri).filter { it.second == name }.forEach { DocumentsContract.deleteDocument(resolver, it.first) }
		val file = DocumentsContract.createDocument(resolver, parent, MIME_TYPE, name)
			?: throw IllegalStateException("Datei konnte nicht angelegt werden")
		resolver.openOutputStream(file)?.use { export(it) } ?: throw IllegalStateException("Datei konnte nicht geöffnet werden")

		listChildren(treeUri)
			.filter { it.second.startsWith(AUTO_PREFIX) && it.second.endsWith(".zip") }
			.sortedByDescending { it.second }
			.drop(AUTO_KEEP)
			.forEach { runCatching { DocumentsContract.deleteDocument(resolver, it.first) } }
	}

	private fun listChildren(treeUri: Uri): List<Pair<Uri, String>> {
		val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
		val result = mutableListOf<Pair<Uri, String>>()
		context.contentResolver.query(
			children,
			arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
			null, null, null
		)?.use { cursor ->
			while (cursor.moveToNext()) {
				val id = cursor.getString(0) ?: continue
				val name = cursor.getString(1) ?: continue
				result += DocumentsContract.buildDocumentUriUsingTree(treeUri, id) to name
			}
		}
		return result
	}

	// ---------------------------------------------------------------- Hilfsfunktionen

	private class Content(val manifest: BackupManifest?, val files: Map<String, ByteArray>)

	private fun read(uri: Uri): Content {
		val stream = context.contentResolver.openInputStream(uri) ?: throw BackupException(BackupException.Reason.UNREADABLE)
		return stream.use { readZip(it) }
	}

	private fun readZip(input: InputStream): Content {
		val files = mutableMapOf<String, ByteArray>()
		try {
			ZipInputStream(input.buffered()).use { zip ->
				while (true) {
					val entry = zip.nextEntry ?: break
					val name = entry.name
					// Nur erwartete Pfade, keine Ausbrüche aus dem Ordner
					if (entry.isDirectory || name.contains("..") || name.startsWith("/")) continue
					val bytes = zip.readLimited(MAX_ENTRY_BYTES) ?: throw BackupException(BackupException.Reason.UNREADABLE)
					files[name] = bytes
				}
			}
		} catch (e: BackupException) {
			throw e
		} catch (e: Exception) {
			throw BackupException(BackupException.Reason.NOT_A_BACKUP)
		}
		val manifest = files["manifest.json"]?.let {
			runCatching { json.decodeFromString(BackupManifest.serializer(), it.decodeToString()) }.getOrNull()
		}?.takeIf { it.app == "MEGA Untis" }
		return Content(manifest, files)
	}

	private fun InputStream.readLimited(limit: Long): ByteArray? {
		val out = java.io.ByteArrayOutputStream()
		val buffer = ByteArray(16 * 1024)
		var total = 0L
		while (true) {
			val n = read(buffer)
			if (n < 0) break
			total += n
			if (total > limit) return null
			out.write(buffer, 0, n)
		}
		return out.toByteArray()
	}

	private fun ZipOutputStream.putFile(name: String, bytes: ByteArray) {
		putNextEntry(ZipEntry(name))
		write(bytes)
		closeEntry()
	}

	private fun appVersion(): String = runCatching {
		val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
			context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
		else @Suppress("DEPRECATION") context.packageManager.getPackageInfo(context.packageName, 0)
		info.versionName ?: ""
	}.getOrDefault("")
}

@Serializable
data class BackupManifest(
	val format: Int,
	val app: String,
	val appVersion: String = "",
	val created: Long = 0,
	val profiles: List<BackupProfile> = emptyList(),
)

@Serializable
data class BackupProfile(
	val id: Long,
	val school: String,
	val schoolDisplayName: String = "",
	val userName: String = "",
	val displayName: String = "",
	val grades: Int = 0,
	val ownExams: Int = 0,
	val homeworkDone: Int = 0,
	val subjectImages: Int = 0,
	val subjectColors: Int = 0,
)

/** Was in einer Sicherung steckt und zu welchem Profil auf diesem Handy es gehört */
data class BackupPreview(val manifest: BackupManifest, val entries: List<Entry>) {
	data class Entry(val profile: BackupProfile, val target: User?)

	val matchedCount get() = entries.count { it.target != null }
}

class BackupException(val reason: Reason) : Exception(reason.name) {
	enum class Reason { NOT_A_BACKUP, TOO_NEW, UNREADABLE }
}
