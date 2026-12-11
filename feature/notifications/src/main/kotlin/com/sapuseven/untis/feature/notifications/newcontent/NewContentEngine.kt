package com.sapuseven.untis.feature.notifications.newcontent

import com.sapuseven.untis.core.ui.utils.AppLanguage
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sapuseven.untis.core.datastore.UserSettingsDataSource
import com.sapuseven.untis.core.domain.infocenter.GetExamsUseCase
import com.sapuseven.untis.core.domain.infocenter.GetHomeworkUseCase
import com.sapuseven.untis.core.domain.repository.DirectMessageRepository
import com.sapuseven.untis.core.domain.repository.InfoCenterRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.user.User
import com.sapuseven.untis.feature.notifications.R
import com.sapuseven.untis.feature.notifications.changes.ChangeNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Meldet neue Nachrichten, Hausaufgaben und Prüfungen (MEGA Untis).
 *
 * Merkt sich pro Nutzer, welche Einträge schon bekannt sind (Datei im App-Speicher). Beim ersten Mal
 * wird nur gemerkt, damit nicht alle alten Einträge auf einmal gemeldet werden. Liest nur – es wird
 * nichts an den Schul-Server geschickt.
 */
@Singleton
class NewContentEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val userRepository: UserRepository,
	private val userSettings: UserSettingsDataSource,
	private val messages: DirectMessageRepository,
	private val infoCenter: InfoCenterRepository,
	private val getHomework: GetHomeworkUseCase,
	private val getExams: GetExamsUseCase,
) {
	companion object {
		private const val TAG = "NewContent"
		const val CHANNEL_MESSAGES = "mega_new_messages"
		const val CHANNEL_HOMEWORK = "mega_new_homework"
		const val CHANNEL_EXAMS = "mega_new_exams"
		private const val NOTIFICATION_BASE = 7_600_000
		private const val MAX_SINGLE = 3
		private const val MAX_REMEMBERED = 2000
		private const val LOAD_TIMEOUT = 25_000L

		const val KIND_MESSAGES = "messages"
		const val KIND_HOMEWORK = "homework"
		const val KIND_EXAMS = "exams"
	}

	/** Was pro Nutzer schon bekannt ist (je Art) */
	@Serializable
	data class Seen(val kinds: Map<String, List<String>> = emptyMap())

	data class UserConfig(
		val user: User,
		val messages: Boolean,
		val homework: Boolean,
		val exams: Boolean,
		val intervalMinutes: Int,
		val hiddenSubjects: Set<String>,
	)

	/** Ergebnis einer Prüfung */
	data class Outcome(val enabled: Boolean, val found: Int = 0, val firstRun: Boolean = false, val failed: Boolean = false)

	private data class Item(val id: String, val title: String, val text: String)

	private val mutex = Mutex()
	private val json = Json { ignoreUnknownKeys = true }
	private val dir get() = File(context.filesDir, "new_content").apply { mkdirs() }
	private fun file(userId: Long) = File(dir, "$userId.json")
	private val zone get() = TimeZone.currentSystemDefault()

	suspend fun enabledUsers(): List<UserConfig> =
		runCatching { userRepository.getAllUsers() }.getOrDefault(emptyList())
			.filter { !it.isAnonymous && it.element != null }
			.mapNotNull { user ->
				val s = runCatching { userSettings.getSettings(user.id).first() }.getOrNull() ?: return@mapNotNull null
				if (!s.newContentMessages && !s.newContentHomework && !s.newContentExams) null
				else UserConfig(
					user, s.newContentMessages, s.newContentHomework, s.newContentExams,
					s.newContentInterval.takeIf { it > 0 } ?: 60, s.hiddenSubjectsList.toSet()
				)
			}

	/** Neueste Antwort eines Ablaufs (Zwischenspeicher, dann Server); null, wenn nichts kam */
	private suspend fun <T> Flow<T>.latest(): T? {
		var last: T? = null
		withTimeoutOrNull(LOAD_TIMEOUT) {
			runCatching { collect { last = it } }.onFailure { Log.w(TAG, "Laden fehlgeschlagen: ${it.javaClass.simpleName}") }
		}
		return last
	}

	suspend fun check(): Outcome = mutex.withLock {
		val users = enabledUsers()
		if (users.isEmpty()) return@withLock Outcome(enabled = false)
		var found = 0
		var first = false
		var failed = false
		users.forEach { config ->
			val seen = load(config.user.id)
			val kinds = seen.kinds.toMutableMap()

			fun handle(kind: String, items: List<Item>?, channel: String, summary: Int) {
				if (items == null) {
					failed = true
					return
				}
				val known = kinds[kind]
				if (known == null) {
					first = true
				} else {
					val fresh = items.filter { it.id !in known }
					if (fresh.isNotEmpty()) {
						found += fresh.size
						show(config.user.id, kind, channel, fresh, summary)
					}
				}
				// Gemerkte Liste: aktuelle Einträge zuerst, ältere bleiben (z. B. abgelaufene Hausaufgaben)
				kinds[kind] = (items.map { it.id } + known.orEmpty()).distinct().take(MAX_REMEMBERED)
			}

			if (config.messages) handle(KIND_MESSAGES, loadMessages(config.user), CHANNEL_MESSAGES, R.string.feature_notifications_mega_new_messages_summary)
			if (config.homework) handle(KIND_HOMEWORK, loadHomework(config), CHANNEL_HOMEWORK, R.string.feature_notifications_mega_new_homework_summary)
			if (config.exams) handle(KIND_EXAMS, loadExams(config), CHANNEL_EXAMS, R.string.feature_notifications_mega_new_exams_summary)
			save(config.user.id, Seen(kinds))
		}
		Outcome(enabled = true, found = found, firstRun = first, failed = failed)
	}

	private suspend fun loadMessages(user: User): List<Item>? {
		val direct = messages.getMessages(user).latest() ?: return null
		val today = Clock.System.todayIn(zone)
		val ofDay = infoCenter.getMessagesOfDay(user, today).latest().orEmpty()
		return direct.map { m ->
			val sender = m.sender?.name?.takeIf { it.isNotBlank() }
			Item(
				id = "m${m.id}",
				title = if (sender != null) AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_message_from, sender)
				else AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_message),
				text = listOfNotNull(m.subject?.takeIf { it.isNotBlank() }, m.body?.takeIf { it.isNotBlank() }?.let(::plain))
					.joinToString("\n")
			)
		} + ofDay.map { m ->
			Item(
				id = "d${m.id}",
				title = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_message_of_day),
				text = listOf(m.subject, plain(m.body)).filter { it.isNotBlank() }.joinToString("\n")
			)
		}
	}

	private suspend fun loadHomework(config: UserConfig): List<Item>? {
		val list = getHomework(config.user, includeOwnCompletion = false).latest()?.getOrNull() ?: return null
		return list.filter { it.subject?.shortName !in config.hiddenSubjects }.map { hw ->
			val subject = hw.subject?.let { it.longName.ifBlank { it.shortName } } ?: "–"
			Item(
				id = "h${hw.id}",
				title = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_homework, subject),
				text = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_homework_text, date(hw.endDate), hw.text.trim())
			)
		}
	}

	private suspend fun loadExams(config: UserConfig): List<Item>? {
		val list = getExams(config.user).latest()?.getOrNull() ?: return null
		return list.filter { it.subject?.shortName !in config.hiddenSubjects }.map { exam ->
			val subject = exam.subject?.let { it.longName.ifBlank { it.shortName } } ?: "–"
			val name = exam.name?.takeIf { it.isNotBlank() } ?: exam.type?.takeIf { it.isNotBlank() }
				?: AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_exam_default)
			Item(
				id = "e${exam.id}",
				title = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_exam, subject),
				text = AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_exam_text, name, date(exam.startDateTime.date)) +
					(exam.text?.takeIf { it.isNotBlank() }?.let { "\n" + it.trim() } ?: "")
			)
		}
	}

	private fun date(date: LocalDate): String =
		date.toJavaLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

	/** HTML-Reste aus Nachrichten entfernen */
	private fun plain(text: String): String =
		androidx.core.text.HtmlCompat.fromHtml(text, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()

	private fun load(userId: Long): Seen =
		runCatching { json.decodeFromString(Seen.serializer(), file(userId).readText()) }.getOrDefault(Seen())

	private fun save(userId: Long, seen: Seen) {
		runCatching { file(userId).writeText(json.encodeToString(Seen.serializer(), seen)) }
			.onFailure { Log.w(TAG, "Konnte nicht speichern", it) }
	}

	fun setupChannels() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
		val manager = context.getSystemService(NotificationManager::class.java) ?: return
		listOf(
			Triple(CHANNEL_MESSAGES, R.string.feature_notifications_mega_channel_new_messages, R.string.feature_notifications_mega_channel_new_messages_desc),
			Triple(CHANNEL_HOMEWORK, R.string.feature_notifications_mega_channel_new_homework, R.string.feature_notifications_mega_channel_new_homework_desc),
			Triple(CHANNEL_EXAMS, R.string.feature_notifications_mega_channel_new_exams, R.string.feature_notifications_mega_channel_new_exams_desc),
		).forEach { (id, name, desc) ->
			manager.createNotificationChannel(
				NotificationChannel(id, AppLanguage.localized(context).getString(name), NotificationManager.IMPORTANCE_DEFAULT).apply {
					description = AppLanguage.localized(context).getString(desc)
				}
			)
		}
	}

	private fun openApp(): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
		?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
		?.let { PendingIntent.getActivity(context, 3, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }

	private fun notificationId(userId: Long, kind: String, id: String) =
		NOTIFICATION_BASE + ("$userId|$kind|$id".hashCode() and 0x7ffff)

	@SuppressLint("MissingPermission")
	private fun show(userId: Long, kind: String, channel: String, items: List<Item>, summaryRes: Int) {
		if (!ChangeNotifier.canPost(context)) return
		setupChannels()
		val nm = NotificationManagerCompat.from(context)
		if (items.size <= MAX_SINGLE) {
			items.forEach { item -> nm.notify(notificationId(userId, kind, item.id), build(channel, item.title, item.text)) }
		} else {
			val title = AppLanguage.localized(context).getString(summaryRes, items.size)
			val style = NotificationCompat.InboxStyle().also { s -> items.take(7).forEach { s.addLine(it.title) } }
			val notification = builder(channel, title, items.joinToString(" · ") { it.title }).setStyle(style).build()
			nm.notify(notificationId(userId, kind, "summary"), notification)
		}
	}

	private fun builder(channel: String, title: String, text: String) = NotificationCompat.Builder(context, channel)
		.setSmallIcon(R.drawable.feature_notifications_clock)
		.setContentTitle(title)
		.setContentText(text)
		.setPriority(NotificationCompat.PRIORITY_DEFAULT)
		.setCategory(NotificationCompat.CATEGORY_MESSAGE)
		.setAutoCancel(true)
		.setContentIntent(openApp())

	private fun build(channel: String, title: String, text: String) =
		builder(channel, title, text).setStyle(NotificationCompat.BigTextStyle().bigText(text)).build()

	@SuppressLint("MissingPermission")
	fun showTest() {
		if (!ChangeNotifier.canPost(context)) return
		setupChannels()
		NotificationManagerCompat.from(context).notify(
			NOTIFICATION_BASE - 1,
			build(
				CHANNEL_MESSAGES,
				AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_test_title),
				AppLanguage.localized(context).getString(R.string.feature_notifications_mega_new_test_text)
			)
		)
	}
}
