package com.sapuseven.untis.feature.timetable.weekview

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * MEGA Untis: Fach-Bilder nur einmal laden und verkleinert im Speicher halten.
 *
 * Vorher hat jede einzelne Stunde ihr Bild selbst geladen (mit Überblend-Animation) –
 * bei vielen Stunden mit Bild ruckelte dadurch das Wischen. Jetzt teilen sich alle Stunden
 * eines Fachs dasselbe, kleine Bild.
 */
internal object SubjectImageCache {
	/** Stunden sind klein – mehr Pixel braucht es nicht */
	private const val MAX_SIZE = 480

	private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
		override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
	}
	private val mutex = Mutex()

	fun peek(path: String): ImageBitmap? = cache.get(path)

	suspend fun load(path: String): ImageBitmap? {
		cache.get(path)?.let { return it }
		return mutex.withLock {
			cache.get(path) ?: withContext(Dispatchers.IO) { decode(path) }?.also { cache.put(path, it) }
		}
	}

	private fun decode(path: String): ImageBitmap? = runCatching {
		if (!File(path).exists()) return null
		val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
		BitmapFactory.decodeFile(path, bounds)
		var sample = 1
		while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIZE) sample *= 2
		val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
			?: return null
		bitmap.prepareToDraw()
		bitmap.asImageBitmap()
	}.getOrNull()
}

/** Fach-Bild aus dem gemeinsamen Speicher; beim ersten Mal wird es im Hintergrund geladen. */
@Composable
internal fun rememberSubjectImage(path: String?): ImageBitmap? {
	if (path == null) return null
	val image by produceState(SubjectImageCache.peek(path), path) {
		if (value == null) value = SubjectImageCache.load(path)
	}
	return image
}
