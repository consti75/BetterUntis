package com.sapuseven.untis.core.ui.files

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

/**
 * Dateien der App mit anderen Apps teilen oder öffnen (MEGA Untis).
 * Die Dateien müssen in einem der Ordner aus `core_ui_file_paths.xml` liegen.
 */
object FileSharing {
	fun authority(context: Context) = "${context.packageName}.files"

	fun uriFor(context: Context, file: File): Uri = FileProvider.getUriForFile(context, authority(context), file)

	fun mimeType(name: String): String =
		MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
			?: "application/octet-stream"

	/** Datei mit einer passenden App öffnen. @return false, wenn keine App sie öffnen kann */
	fun open(context: Context, file: File, name: String = file.name): Boolean {
		val intent = Intent(Intent.ACTION_VIEW)
			.setDataAndType(uriFor(context, file), mimeType(name))
			.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
		return try {
			context.startActivity(intent)
			true
		} catch (_: ActivityNotFoundException) {
			false
		}
	}

	/** Datei über das Teilen-Menü weitergeben */
	fun share(context: Context, file: File, name: String = file.name, title: String? = null) {
		val intent = Intent(Intent.ACTION_SEND)
			.setType(mimeType(name))
			.putExtra(Intent.EXTRA_STREAM, uriFor(context, file))
			.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
		context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
	}

	/**
	 * Kopiert eine Datei nach „Downloads/[folder]“.
	 * Ab Android 10 ohne Berechtigung über den MediaStore; davor in den App-eigenen Download-Ordner.
	 * @return true, wenn gespeichert wurde
	 */
	fun saveToDownloads(context: Context, file: File, name: String, folder: String = "MEGA Untis"): Boolean = runCatching {
		val safeName = name.replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { file.name }
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			val resolver = context.contentResolver
			val values = ContentValues().apply {
				put(MediaStore.Downloads.DISPLAY_NAME, safeName)
				put(MediaStore.Downloads.MIME_TYPE, mimeType(safeName))
				put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$folder")
				put(MediaStore.Downloads.IS_PENDING, 1)
			}
			val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
			try {
				resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("Kein Ausgabestrom")
				values.clear()
				values.put(MediaStore.Downloads.IS_PENDING, 0)
				resolver.update(uri, values, null, null)
			} catch (e: Exception) {
				resolver.delete(uri, null, null)
				throw e
			}
		} else {
			val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
			val dir = File(base, folder).apply { mkdirs() }
			file.copyTo(File(dir, safeName), overwrite = true)
		}
		true
	}.getOrDefault(false)
}
