package com.sapuseven.untis.core.ai.assistant

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.tool
import com.sapuseven.untis.core.ai.AiModel
import com.sapuseven.untis.core.ai.AiSupport
import com.sapuseven.untis.core.ai.ModelDownloader
import com.sapuseven.untis.core.ai.R
import com.sapuseven.untis.core.datastore.GlobalSettingsDataSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Der Befehls-Assistent: wandelt einen Satz („Notiz für Sport morgen: Schläger mitnehmen“) mit
 * einem kleinen Sprachmodell auf dem Handy in Befehle um. Das Modell rechnet nichts aus – Datum,
 * Fach und Stunde löst danach die App selbst auf, und gespeichert wird erst nach Bestätigung.
 *
 * Jede Eingabe ist ein eigenes, kurzes Gespräch (so wurde das Modell trainiert). Das Modell bleibt
 * zwei Minuten geladen und wird dann wieder freigegeben.
 */
@Singleton
class AssistantEngine @Inject constructor(
	@ApplicationContext private val context: Context,
	private val downloader: ModelDownloader,
	private val globalSettings: GlobalSettingsDataSource,
) {
	@OptIn(ExperimentalCoroutinesApi::class)
	private val worker = Dispatchers.IO.limitedParallelism(1)
	private val scope = CoroutineScope(SupervisorJob() + worker)

	private var engine: Engine? = null
	private var loadedModel: AiModel? = null
	private var releaseJob: Job? = null

	private val toolJson: List<String> by lazy {
		val text = context.resources.openRawResource(R.raw.assistant_tools).bufferedReader().use { it.readText() }
		val arr = JSONArray(text)
		(0 until arr.length()).map { i -> arr.getJSONObject(i).let { it.optJSONObject("function") ?: it }.toString() }
	}

	/** Welches Modell gerade eingestellt ist (eigenes Modell, sonst Qwen3) */
	suspend fun selectedModel(): AiModel {
		val id = globalSettings.getSettings().first().aiAssistantModel
		return AiModel.byId(id)?.takeIf { it.available && (it == AiModel.ASSISTANT_MEGA_UNTIS || it == AiModel.ASSISTANT_QWEN3) }
			?: defaultModel()
	}

	/** Für den Knopf in der Leiste: eingeschaltet (Hauptschalter + Assistent) und Gerät geeignet */
	val enabled: Flow<Boolean> = globalSettings.getSettings()
		.map { it.aiEnabled && it.aiAssistant && AiSupport.isSupported }
		.distinctUntilChanged()

	/** Ist der Assistent eingeschaltet (Hauptschalter + Assistent)? */
	suspend fun isEnabled(): Boolean {
		val s = globalSettings.getSettings().first()
		return s.aiEnabled && s.aiAssistant && AiSupport.isSupported
	}

	/** Wandelt eine Eingabe in Befehle um. Wirft bei Ladefehlern des Modells. */
	suspend fun interpret(input: String): AssistantResult = withContext(worker) {
		val model = selectedModel()
		val e = ensureLoaded(model)
		try {
			val qwen = model == AiModel.ASSISTANT_QWEN3
			val config = ConversationConfig(
				systemInstruction = Contents.of(
					if (qwen) AssistantTools.DEVELOPER + ". " + QWEN_HINT else AssistantTools.DEVELOPER
				),
				tools = toolJson.map { json -> tool(JsonTool(json)) },
				samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 1),
				automaticToolCalling = false,
				thinkingConfig = if (qwen) ThinkingConfig(false) else null,
			)
			e.createConversation(config).use { conversation ->
				val reply = conversation.sendMessage(input)
				val calls = reply.toolCalls.map { AssistantCall(it.name, ToolCallParser.stringArgs(it.arguments)) }
					.filter { it.name in AssistantTools.ALL }
				if (calls.isNotEmpty()) AssistantResult.Calls(calls)
				else ToolCallParser.parse(reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
			}
		} finally {
			scheduleRelease()
		}
	}

	private fun ensureLoaded(model: AiModel): Engine {
		releaseJob?.cancel()
		engine?.takeIf { loadedModel == model }?.let { return it }
		release()
		val file = downloader.fileOf(model)
		check(file.exists()) { "model missing" }
		return Engine(
			EngineConfig(
				modelPath = file.absolutePath,
				backend = Backend.CPU(),
				maxNumTokens = if (model == AiModel.ASSISTANT_QWEN3) 2048 else 1024,
				cacheDir = File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath,
			)
		).apply { initialize() }.also {
			engine = it
			loadedModel = model
		}
	}

	private fun scheduleRelease() {
		releaseJob?.cancel()
		releaseJob = scope.launch {
			delay(IDLE_RELEASE_MS)
			release()
		}
	}

	private fun release() {
		runCatching { engine?.close() }
		engine = null
		loadedModel = null
	}

	/** Gibt das Modell sofort frei (z. B. nach dem Löschen) */
	fun close() {
		scope.launch { release() }
	}

	/** Werkzeug nur zur Beschreibung – ausgeführt wird nichts automatisch */
	private class JsonTool(private val json: String) : OpenApiTool {
		override fun getToolDescriptionJsonString(): String = json
		override fun execute(paramsJsonString: String): String = "{}"
	}

	companion object {
		private const val IDLE_RELEASE_MS = 120_000L

		/** Qwen kennt das eigene Training nicht – deshalb ein kurzer Hinweis (Deutsch, nur App-Themen) */
		private const val QWEN_HINT = "Answer only by calling functions. The user writes German. " +
				"Copy subject, day and text exactly as the user said them. " +
				"If the request has nothing to do with timetable, homework, exams, grades or notes, answer only: " +
				AssistantTools.OUT_OF_SCOPE

		fun defaultModel(): AiModel =
			if (AiModel.ASSISTANT_MEGA_UNTIS.available) AiModel.ASSISTANT_MEGA_UNTIS else AiModel.ASSISTANT_QWEN3
	}
}
