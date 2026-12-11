package com.sapuseven.untis.feature.timetable.lateness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessData
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessPromptController
import com.sapuseven.untis.core.domain.lateness.TeacherLatenessRepository
import com.sapuseven.untis.core.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Übersicht der Verspätungen aller Lehrkräfte (MEGA Untis) */
@HiltViewModel
class TeacherLatenessViewModel @Inject constructor(
	private val userRepository: UserRepository,
	private val repository: TeacherLatenessRepository,
	private val promptController: TeacherLatenessPromptController,
) : ViewModel() {
	val data: StateFlow<TeacherLatenessData?> = flow {
		emitAll(repository.observe(userRepository.getActiveUser().id))
	}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

	fun removeTeacher(teacherId: Long) {
		viewModelScope.launch {
			repository.removeTeacher(userRepository.getActiveUser().id, teacherId)
			promptController.refresh()
		}
	}
}
