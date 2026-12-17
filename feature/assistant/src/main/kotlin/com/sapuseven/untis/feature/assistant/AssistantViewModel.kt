package com.sapuseven.untis.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.ai.AiModel
import com.sapuseven.untis.core.ai.ModelDownloader
import com.sapuseven.untis.core.ai.ModelState
import com.sapuseven.untis.core.ai.assistant.AssistantEngine
import com.sapuseven.untis.core.ai.assistant.AssistantResult
import com.sapuseven.untis.core.domain.assistant.SubjectRef
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AssistantViewModel @Inject constructor(
	private val engine: AssistantEngine,
	private val downloader: ModelDownloader,
	private val data: AssistantData,
) : ViewModel() {
	private val _items = MutableStateFlow<List<ChatItem>>(emptyList())
	val items: StateFlow<List<ChatItem>> = _items.asStateFlow()

	private val _busy = MutableStateFlow(false)
	val busy: StateFlow<Boolean> = _busy.asStateFlow()

	private val _subjects = MutableStateFlow<List<SubjectRef>>(emptyList())
	val subjects: StateFlow<List<SubjectRef>> = _subjects.asStateFlow()

	/** Eingestelltes Modell und sein Zustand (fehlt / lädt / bereit) */
	val model: StateFlow<Pair<AiModel, ModelState>?> =
		combine(flow { emit(engine.selectedModel()) }, downloader.states) { m, states ->
			m to (states[m] ?: downloader.state(m))
		}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	private var nextId = 0L
	private fun id() = nextId++

	init {
		viewModelScope.launch { data.user()?.let { _subjects.value = data.subjects(it) } }
	}

	fun download(model: AiModel) = downloader.download(model)

	fun send(text: String) {
		val input = text.trim()
		if (input.isEmpty() || _busy.value) return
		_items.update { it + ChatItem.User(id(), input) }
		viewModelScope.launch {
			_busy.value = true
			try {
				handle(input)
			} finally {
				_busy.value = false
			}
		}
	}

	private suspend fun handle(input: String) {
		val user = data.user() ?: return info(InfoKind.NO_USER)
		if (!downloader.isReady(engine.selectedModel())) return info(InfoKind.MODEL_MISSING)
		val result = runCatching { engine.interpret(input) }.getOrElse { return info(InfoKind.ERROR) }
		when (result) {
			AssistantResult.OutOfScope -> info(InfoKind.OUT_OF_SCOPE)
			is AssistantResult.NotUnderstood -> info(InfoKind.NOT_UNDERSTOOD)
			is AssistantResult.Calls -> {
				if (_subjects.value.isEmpty()) _subjects.value = data.subjects(user)
				var any = false
				for (call in result.calls) {
					val item: ChatItem? = if (call.name.startsWith("zeige_")) runCatching { data.query(user, call) }.getOrNull()
					else runCatching { data.propose(user, call) }.getOrNull()?.let { ChatItem.ProposalCard(id(), it) }
					if (item != null) {
						any = true
						_items.update { it + item }
					}
				}
				if (!any) info(InfoKind.NOT_UNDERSTOOD)
			}
		}
	}

	private fun info(kind: InfoKind) = _items.update { it + ChatItem.Info(id(), kind) }

	private fun setCard(id: Long, transform: (ChatItem.ProposalCard) -> ChatItem.ProposalCard) = _items.update { list ->
		list.map { if (it is ChatItem.ProposalCard && it.id == id) transform(it) else it }
	}

	fun cancel(id: Long) = setCard(id) { it.copy(state = ProposalState.CANCELLED) }

	fun save(id: Long, homeworkPrefix: String) {
		val card = _items.value.filterIsInstance<ChatItem.ProposalCard>().firstOrNull { it.id == id } ?: return
		viewModelScope.launch {
			val user = data.user() ?: return@launch
			if (data.save(user, card.proposal, homeworkPrefix)) setCard(id) { it.copy(state = ProposalState.SAVED) }
		}
	}

	/** Nach dem Bearbeiten: Vorschlag ersetzen (bei Notizen die Stunde neu suchen) */
	fun update(id: Long, proposal: Proposal) {
		viewModelScope.launch {
			val user = data.user() ?: return@launch
			val checked = if (proposal is Proposal.Note) data.resolveNote(user, proposal.copy(lesson = null)) else data.validate(proposal)
			setCard(id) { it.copy(proposal = checked) }
		}
	}

	fun clear() = _items.update { emptyList() }

}
