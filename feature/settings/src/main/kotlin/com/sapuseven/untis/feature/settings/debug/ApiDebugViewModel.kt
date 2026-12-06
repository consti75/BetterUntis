package com.sapuseven.untis.feature.settings.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.debug.ApiDiagnosticsRepository
import com.sapuseven.untis.core.domain.debug.DiagnosticStep
import com.sapuseven.untis.core.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class ApiDebugUiState(
	val start: String,
	val end: String,
	val studentId: String = "",
	val format: String = "1",
	val running: Boolean = false,
	val steps: List<DiagnosticStep> = emptyList(),
)

@HiltViewModel
class ApiDebugViewModel @Inject constructor(
	private val repository: ApiDiagnosticsRepository,
	private val userRepository: UserRepository,
) : ViewModel() {
	private val _state = MutableStateFlow(initialState())
	val state: StateFlow<ApiDebugUiState> = _state.asStateFlow()

	private fun initialState(): ApiDebugUiState {
		// Aktuelle Woche (Montag bis Sonntag); am Wochenende die nächste Woche
		val today = LocalDate.now()
		val base = if (today.dayOfWeek >= DayOfWeek.SATURDAY) today.plusWeeks(1) else today
		val monday = base.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
		return ApiDebugUiState(start = monday.toString(), end = monday.plusDays(6).toString())
	}

	fun onStartChange(value: String) = _state.update { it.copy(start = value) }
	fun onEndChange(value: String) = _state.update { it.copy(end = value) }
	fun onStudentIdChange(value: String) = _state.update { it.copy(studentId = value.filter(Char::isDigit)) }
	fun onFormatChange(value: String) = _state.update { it.copy(format = value.trim()) }

	fun run() {
		if (_state.value.running) return
		_state.update { it.copy(running = true, steps = emptyList()) }
		viewModelScope.launch {
			val s = _state.value
			try {
				val user = userRepository.getActiveUser()
				repository.run(
					user = user,
					start = s.start.trim(),
					end = s.end.trim(),
					resourceIdOverride = s.studentId.toLongOrNull(),
					format = s.format,
				) { step -> _state.update { it.copy(steps = it.steps + step) } }
			} catch (e: Exception) {
				_state.update { it.copy(steps = it.steps + DiagnosticStep("Fehler", body = e.stackTraceToString().take(4000), isError = true)) }
			} finally {
				_state.update { it.copy(running = false) }
			}
		}
	}

	/** Alle Ergebnisse als ein Text zum Kopieren/Teilen. */
	fun report(): String = buildString {
		val s = _state.value
		appendLine("MEGA Untis – API-Diagnose")
		appendLine("Zeitraum: ${s.start} bis ${s.end}, format=${s.format.ifEmpty { "-" }}, studentId=${s.studentId.ifEmpty { "auto" }}")
		appendLine()
		s.steps.forEach { step ->
			appendLine("===== ${step.title} =====")
			step.url?.let { appendLine("URL: $it") }
			step.status?.let { appendLine("HTTP-Status: $it") }
			appendLine(step.body)
			appendLine()
		}
	}
}
