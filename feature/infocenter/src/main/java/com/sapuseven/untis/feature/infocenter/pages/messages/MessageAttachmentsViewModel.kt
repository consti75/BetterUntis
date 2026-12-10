package com.sapuseven.untis.feature.infocenter.pages.messages

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.repository.DirectMessageRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.timetable.Attachment
import com.sapuseven.untis.core.ui.files.FileSharing
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Nachrichten-Anhänge laden, zwischenspeichern, öffnen, teilen und (auf Wunsch) speichern.
 * Idee nach saimonn/BetterUntis (feature/message-attachments), für MEGA Untis neu geschrieben.
 */
@HiltViewModel
class MessageAttachmentsViewModel @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val directMessageRepository: DirectMessageRepository,
	private val userSettingsDataSource: UserSettingsDataSource,
) : ViewModel() {
	sealed interface State {
		data object Loading : State
		data class Ready(val file: File) : State
		data class Failed(val error: String) : State
	}

	private val _states = MutableStateFlow<Map<String, State>>(emptyMap())
	val states: StateFlow<Map<String, State>> = _states

	/** Immer nur ein Download gleichzeitig: jeder braucht eine Anmeldung beim Server */
	private val downloadMutex = Mutex()

	private val savedFile get() = File(context.filesDir, "attachments_saved.txt")

	fun key(messageId: String, attachment: Attachment) = "$messageId/${attachment.storageId ?: attachment.url}/${attachment.name}"

	private fun cacheFile(userId: Long, messageId: String, attachment: Attachment): File {
		val id = (attachment.storageId ?: attachment.url).hashCode().toUInt().toString(16)
		val safeName = attachment.name.replace(Regex("""[^\p{L}\p{N}._ -]"""), "_").take(80).ifBlank { "anhang" }
		return File(context.cacheDir, "message_attachments/$userId/${messageId.replace(Regex("[^A-Za-z0-9_-]"), "_")}/${id}_$safeName")
	}

	/** Lädt den Anhang (falls nötig) und ruft danach [onReady] auf */
	fun load(messageId: String, attachment: Attachment, retry: Boolean = false, onReady: (File) -> Unit = {}) {
		val key = key(messageId, attachment)
		val current = _states.value[key]
		if (current is State.Ready && current.file.isFile) return onReady(current.file)
		if (current is State.Loading || (current is State.Failed && !retry)) return

		_states.update { it + (key to State.Loading) }
		viewModelScope.launch {
			val result = runCatching {
				val user = userRepository.getActiveUser()
				val file = cacheFile(user.id, messageId, attachment)
				if (!file.isFile || file.length() == 0L) downloadMutex.withLock {
					withContext(Dispatchers.IO) { directMessageRepository.downloadAttachment(user, attachment, file) }
				}
				autoSave(user.id, key, file, attachment.name)
				file
			}
			_states.update {
				it + (key to result.fold(
					onSuccess = { file -> State.Ready(file) },
					onFailure = { e -> State.Failed(e.message ?: e::class.simpleName.orEmpty()) }
				))
			}
			result.getOrNull()?.let(onReady)
		}
	}

	/** Automatisch in „Downloads/MEGA Untis“ speichern, falls eingeschaltet (jeden Anhang nur einmal) */
	private suspend fun autoSave(userId: Long, key: String, file: File, name: String) {
		if (!userSettingsDataSource.getSettings(userId).first().messageAttachmentsAutoSave) return
		withContext(Dispatchers.IO) {
			val id = "$userId/$key"
			val saved = runCatching { savedFile.readLines().toSet() }.getOrDefault(emptySet())
			if (id in saved) return@withContext
			if (FileSharing.saveToDownloads(context, file, name)) savedFile.appendText(id.replace("\n", " ") + "\n")
		}
	}

	suspend fun saveToDownloads(file: File, name: String): Boolean =
		withContext(Dispatchers.IO) { FileSharing.saveToDownloads(context, file, name) }
}

/** Bilder werden direkt in der Nachricht gezeigt (die API liefert keinen Dateityp, daher die Endung) */
internal fun Attachment.isImage(): Boolean =
	name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")

/** Anhang kann in der App geladen werden (sonst nur im Browser öffnen) */
internal fun Attachment.isDownloadable(): Boolean = storageId != null || url.startsWith("http", ignoreCase = true)
