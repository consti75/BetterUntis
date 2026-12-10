package com.sapuseven.untis.feature.infocenter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.infocenter.GetAbsencesUseCase
import com.sapuseven.untis.core.domain.infocenter.GetDirectMessagesUseCase
import com.sapuseven.untis.core.domain.infocenter.GetExamsUseCase
import com.sapuseven.untis.core.domain.infocenter.GetExcusesUseCase
import com.sapuseven.untis.core.domain.infocenter.GetHomeworkUseCase
import com.sapuseven.untis.core.domain.infocenter.GetMessagesOfDayUseCase
import com.sapuseven.untis.core.domain.infocenter.GetOfficeHoursUseCase
import com.sapuseven.untis.core.domain.repository.UserRepository
import com.sapuseven.untis.core.model.user.UserRight
import com.sapuseven.untis.feature.infocenter.pages.AbsencesUiState
import com.sapuseven.untis.feature.infocenter.pages.EventsUiState
import com.sapuseven.untis.feature.infocenter.pages.OfficeHoursUiState
import com.sapuseven.untis.feature.infocenter.pages.messages.Message
import com.sapuseven.untis.feature.infocenter.pages.messages.MessageDetailsState
import com.sapuseven.untis.feature.infocenter.pages.messages.MessagesUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@HiltViewModel
class InfoCenterViewModel @Inject constructor(
	userRepository: UserRepository,
	private val getDirectMessages: GetDirectMessagesUseCase,
	getMessagesOfDay: GetMessagesOfDayUseCase,
	getExams: GetExamsUseCase,
	getHomework: GetHomeworkUseCase,
	getAbsences: GetAbsencesUseCase,
	getExcuses: GetExcusesUseCase,
	getOfficeHours: GetOfficeHoursUseCase,
	getSchoolYearAbsences: com.sapuseven.untis.core.domain.infocenter.GetSchoolYearAbsencesUseCase,
	userSettingsDataSource: com.sapuseven.untis.core.datastore.UserSettingsDataSource,
	private val directMessageRepository: com.sapuseven.untis.core.domain.repository.DirectMessageRepository,
	private val homeworkCompletion: com.sapuseven.untis.core.domain.homework.HomeworkCompletionRepository,
) : ViewModel() {
	/** Hausaufgabe selbst abhaken (wird nur auf dem Handy gespeichert, nicht an die Schule geschickt) */
	fun setHomeworkCompleted(homeworkId: Long, completed: Boolean) {
		viewModelScope.launch {
			val user = currentUser.first() ?: return@launch
			homeworkCompletion.setCompleted(user.id, homeworkId, completed)
		}
	}

	/** Fächerfarben wie im Stundenplan */
	val timetableColors: StateFlow<com.sapuseven.untis.core.ui.timetable.TimetableColors> = userSettingsDataSource.getSettings()
		.map { com.sapuseven.untis.core.ui.timetable.TimetableColors.from(it) }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.sapuseven.untis.core.ui.timetable.TimetableColors.from(null))

	private val currentUser = userRepository.observeActiveUser()

	private fun hasRight(right: UserRight): StateFlow<Boolean> = currentUser
		.map { it?.hasRight(right) ?: false }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

	val shouldShowAbsences = hasRight(UserRight.R_MY_ABSENCES)
	val shouldShowAbsencesAdd = hasRight(UserRight.W_OWN_ABSENCE)
	val shouldShowAbsencesAddReason = hasRight(UserRight.W_OWN_ABSENCEREASON)
	val shouldShowOfficeHours = hasRight(UserRight.R_OFFICEHOURS)

	private val _selectedMessage = MutableStateFlow<Message?>(null)

	private val _messageListState = currentUser
		.filterNotNull()
		.flatMapLatest { user ->
			combine(getMessagesOfDay(user), getDirectMessages(user)) { day, direct ->
				MessagesUiState.Success(
					errors = listOfNotNull(day.exceptionOrNull(), direct.exceptionOrNull()?.let(::friendlyDirectMessageError)),
					messages = day.getOrDefault(emptyList()).map(Message::Day) +
						direct.getOrDefault(emptyList()).map(Message::Direct)
				)
			}
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = MessagesUiState.Loading
		)

	private val _messageDetailsState = _selectedMessage.flatMapLatest { message ->
		if (message == null) return@flatMapLatest flowOf(null)

		if (message is Message.Day) {
			flowOf(MessageDetailsState.Success(message, message.content))
		} else
			currentUser.filterNotNull().flatMapLatest { user ->
				getDirectMessages(user, message.id.removePrefix("direct-").toLong())
					.map { result ->
						result.fold(
							onSuccess = { MessageDetailsState.Success(message, it.body, it.attachments) },
							onFailure = {
								MessageDetailsState.Error(
									message,
									it.message ?: "Unknown error"
								)
							}
						)
					}
					.onStart { emit(MessageDetailsState.Loading(message)) }
			}
	}

	/** Posteingang (false) oder gesendete Nachrichten (true) – MEGA Untis */
	val showSent = MutableStateFlow(false)

	val sentMessagesState: StateFlow<MessagesUiState> = showSent
		.flatMapLatest { sent ->
			if (!sent) flowOf(MessagesUiState.Loading)
			else currentUser.filterNotNull().flatMapLatest { user ->
				directMessageRepository.getMessagesSent(user)
					.map<List<com.sapuseven.untis.core.model.messages.DirectMessage>, MessagesUiState> { list ->
						MessagesUiState.Success(emptyList(), list.map(Message::Direct))
					}
					.onStart { emit(MessagesUiState.Loading) }
					.catch { emit(MessagesUiState.Success(listOfNotNull(friendlyDirectMessageError(it)), emptyList())) }
			}
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = MessagesUiState.Loading
		)

	val messagesState =
		combine(_messageListState, _messageDetailsState) { listState, detailsState ->
			if (detailsState != null) {
				MessagesUiState.Details(detailsState)
			} else {
				listState
			}
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = MessagesUiState.Loading
		)

	val eventsState = currentUser
		.filterNotNull()
		.flatMapLatest { user ->
			combine(getExams(user), getHomework(user), EventsUiState::Success)
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = EventsUiState.Loading
		)

	val absencesState = shouldShowAbsences
		.flatMapLatest { hasRight ->
			if (!hasRight) flowOf(AbsencesUiState.Hidden)
			else currentUser.filterNotNull().flatMapLatest { user ->
				combine(getAbsences(user), getExcuses(user), AbsencesUiState::Success)
			}
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = AbsencesUiState.Loading
		)

	/** Alle Fehlzeiten des Schuljahres für die eigene Seite (MEGA Untis) – ohne Rechte-Prüfung, Fehler werden angezeigt */
	val schoolYearAbsences: StateFlow<Result<List<com.sapuseven.untis.core.domain.infocenter.AbsenceEntry>>?> = currentUser
		.filterNotNull()
		.flatMapLatest { user -> getSchoolYearAbsences(user) }
		.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = null
		)

	val officeHoursState = shouldShowOfficeHours
		.flatMapLatest { hasRight ->
			if (!hasRight) flowOf(OfficeHoursUiState.Hidden)
			else currentUser.filterNotNull().flatMapLatest { user ->
				getOfficeHours(user).map { OfficeHoursUiState.Success(it) }
			}
		}.stateIn(
			scope = viewModelScope,
			started = SharingStarted.WhileSubscribed(5_000),
			initialValue = OfficeHoursUiState.Loading
		)

	fun onMessageClicked(message: Message) {
		_selectedMessage.value = message
	}

	fun onMessageDismiss() {
		_selectedMessage.value = null
	}

	fun onMessageReply() {
		_selectedMessage.value = null
	}

	fun onMessageDelete() {
		_selectedMessage.value = null
	}

	/**
	 * Messenger-Fehler verständlich machen. 403/404 heißt: Die Schule hat den Messenger
	 * für dieses Konto nicht freigeschaltet – dann einfach nichts anzeigen.
	 */
	private fun friendlyDirectMessageError(error: Throwable): Throwable? {
		val text = error.message.orEmpty()
		return when {
			"HTTP 403" in text || "HTTP 404" in text -> null
			"HTTP 401" in text -> Exception("Nachrichten konnten nicht geladen werden: Die Schule erlaubt den Zugriff auf den Messenger nicht.")
			else -> error
		}
	}
}
