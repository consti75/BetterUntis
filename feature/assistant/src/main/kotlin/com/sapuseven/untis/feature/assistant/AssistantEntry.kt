package com.sapuseven.untis.feature.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.sapuseven.untis.core.ai.assistant.AssistantEngine
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AssistantEntryPoint {
	fun assistantEngine(): AssistantEngine
}

/** Soll der KI-Knopf in der Leiste erscheinen? (KI an + Assistent an + Gerät geeignet) */
@Composable
fun rememberAssistantEnabled(): Boolean {
	val context = LocalContext.current
	val flow = remember {
		EntryPointAccessors.fromApplication(context.applicationContext, AssistantEntryPoint::class.java).assistantEngine().enabled
	}
	val enabled by flow.collectAsState(initial = false)
	return enabled
}
