package com.sapuseven.untis.feature.settings.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import java.io.File
import kotlin.math.max

/**
 * Speichert Fach-Bilder (MEGA Untis) verkleinert als JPEG unter `filesDir/subject_images`.
 * Kleine Dateien halten den Stundenplan flüssig, auch wenn viele Stunden dasselbe Bild zeigen.
 */
object SubjectImageStore {
	private const val MAX_SIDE = 1024
	private const val DIR = "subject_images"

	fun save(context: Context, subject: String, uri: Uri): File? = runCatching {
		val bitmap = decode(context, uri) ?: return null
		val dir = File(context.filesDir, DIR).apply { mkdirs() }
		val safeName = subject.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
		val file = File(dir, "${safeName}_${System.currentTimeMillis()}.jpg")
		file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
		bitmap.recycle()
		file
	}.getOrNull()

	fun delete(path: String) {
		runCatching { File(path).takeIf { it.parentFile?.name == DIR }?.delete() }
	}

	private fun decode(context: Context, uri: Uri): Bitmap? {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
			// ImageDecoder dreht Handyfotos automatisch richtig herum
			val source = ImageDecoder.createSource(context.contentResolver, uri)
			return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
				val w = info.size.width
				val h = info.size.height
				val scale = MAX_SIDE.toFloat() / max(w, h)
				if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
				decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
			}
		}

		val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
		context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
		var sample = 1
		while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
		val decoded = context.contentResolver.openInputStream(uri)?.use {
			BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
		} ?: return null
		val scale = MAX_SIDE.toFloat() / max(decoded.width, decoded.height)
		if (scale >= 1f) return decoded
		val matrix = Matrix().apply { postScale(scale, scale) }
		return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
			if (it != decoded) decoded.recycle()
		}
	}
}
