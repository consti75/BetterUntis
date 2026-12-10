package com.sapuseven.untis.feature.infocenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.feature.infocenter.pages.ExamList
import com.sapuseven.untis.feature.infocenter.pages.HomeworkList

/** Eigener Bildschirm "Prüfungen" (aus der Seitenleiste) */
@Composable
fun ExamsScreen(viewModel: InfoCenterViewModel = hiltViewModel(), onBackClick: () -> Unit) {
	val state by viewModel.eventsState.collectAsStateWithLifecycle()
	val colors by viewModel.timetableColors.collectAsStateWithLifecycle()
	EventsScaffold(stringResource(R.string.feature_infocenter_mega_exams_title), onBackClick) {
		ExamList(state, colors)
	}
}

/** Eigener Bildschirm "Hausaufgaben" (aus der Seitenleiste) */
@Composable
fun HomeworkScreen(viewModel: InfoCenterViewModel = hiltViewModel(), onBackClick: () -> Unit) {
	val state by viewModel.eventsState.collectAsStateWithLifecycle()
	val colors by viewModel.timetableColors.collectAsStateWithLifecycle()
	EventsScaffold(stringResource(R.string.feature_infocenter_homework), onBackClick) {
		HomeworkList(state, colors, onToggleDone = { viewModel.setHomeworkCompleted(it.id, !it.completed) })
	}
}

/** Eigener Bildschirm "Fehlzeiten" (aus der Seitenleiste, MEGA Untis) */
@Composable
fun AbsencesScreen(viewModel: InfoCenterViewModel = hiltViewModel(), onBackClick: () -> Unit) {
	val state by viewModel.schoolYearAbsences.collectAsStateWithLifecycle()
	EventsScaffold(stringResource(R.string.feature_infocenter_mega_absences_title), onBackClick) {
		com.sapuseven.untis.feature.infocenter.pages.AbsenceList(state)
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventsScaffold(title: String, onBackClick: () -> Unit, content: @Composable () -> Unit) {
	Scaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(title) },
				navigationIcon = {
					// Im neuen Design wird über die Leiste unten gewechselt, kein Zurück-Pfeil nötig
					if (!com.sapuseven.untis.core.ui.mega.LocalMegaDesign.current.enabled) IconButton(onClick = onBackClick) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(id = com.sapuseven.untis.core.ui.R.string.all_back)
						)
					}
				}
			)
		}
	) { padding ->
		Box(Modifier.padding(padding)) { content() }
	}
}
