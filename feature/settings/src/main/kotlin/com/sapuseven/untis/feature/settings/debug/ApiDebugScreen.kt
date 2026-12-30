package com.sapuseven.untis.feature.settings.debug

import com.sapuseven.untis.core.ui.mega.MegaOutlinedButton
import com.sapuseven.untis.core.ui.mega.MegaButton
import com.sapuseven.untis.core.ui.mega.MegaTextField
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sapuseven.untis.core.domain.debug.DiagnosticStep

/**
 * Versteckter Debug-Bildschirm: zeigt die Rohdaten der neuen WebUntis-REST-API.
 * Erreichbar über Einstellungen → Über → 7× auf „App-Version“ tippen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiDebugScreen(onBack: () -> Unit) {
	val viewModel: ApiDebugViewModel = hiltViewModel()
	val state by viewModel.state.collectAsStateWithLifecycle()
	val context = LocalContext.current

	Scaffold(
		topBar = {
			TopAppBar(
				title = { Text("API-Diagnose") },
				navigationIcon = {
					IconButton(onClick = onBack) {
						Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
					}
				}
			)
		}
	) { innerPadding ->
		LazyColumn(
			modifier = Modifier
				.fillMaxSize()
				.padding(innerPadding),
			contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			item {
				Text(
					"Lädt deinen Stundenplan über die neue WebUntis-Schnittstelle und zeigt die Rohdaten. " +
							"Das Token selbst wird nicht angezeigt oder kopiert.",
					style = MaterialTheme.typography.bodyMedium
				)
			}
			item {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					MegaTextField(
						value = state.start, onValueChange = viewModel::onStartChange,
						label = { Text("Von") }, singleLine = true, modifier = Modifier.weight(1f)
					)
					MegaTextField(
						value = state.end, onValueChange = viewModel::onEndChange,
						label = { Text("Bis") }, singleLine = true, modifier = Modifier.weight(1f)
					)
				}
			}
			item {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					MegaTextField(
						value = state.studentId, onValueChange = viewModel::onStudentIdChange,
						label = { Text("studentId") }, placeholder = { Text("automatisch") },
						singleLine = true, modifier = Modifier.weight(1f),
						keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
					)
					MegaTextField(
						value = state.format, onValueChange = viewModel::onFormatChange,
						label = { Text("format") }, placeholder = { Text("weglassen") },
						singleLine = true, modifier = Modifier.weight(1f)
					)
				}
			}
			item {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					MegaButton(onClick = viewModel::run, enabled = !state.running) {
						if (state.running) {
							CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
						} else {
							Text("Laden")
						}
					}
					MegaOutlinedButton(
						onClick = { copyToClipboard(context, viewModel.report()) },
						enabled = state.steps.isNotEmpty()
					) { Text("Kopieren") }
					MegaOutlinedButton(
						onClick = { share(context, viewModel.report()) },
						enabled = state.steps.isNotEmpty()
					) { Text("Teilen") }
				}
			}
			items(state.steps) { step -> StepCard(step) }
			item { Spacer(Modifier.height(32.dp)) }
		}
	}
}

@Composable
private fun StepCard(step: DiagnosticStep) {
	var expanded by remember { mutableStateOf(step.body.length < 3000) }
	Card(
		modifier = Modifier.fillMaxWidth(),
		colors = if (step.isError)
			CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
		else CardDefaults.cardColors()
	) {
		Column(Modifier.padding(12.dp)) {
			Text(step.title, style = MaterialTheme.typography.titleSmall)
			step.status?.let { Text("HTTP-Status: $it", style = MaterialTheme.typography.labelMedium) }
			step.url?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
			Spacer(Modifier.height(8.dp))
			val text = if (expanded) step.body else step.body.take(3000) + "\n…"
			SelectionContainer {
				Text(
					text,
					fontFamily = FontFamily.Monospace,
					fontSize = 11.sp,
					modifier = Modifier.horizontalScroll(rememberScrollState())
				)
			}
			if (step.body.length >= 3000) {
				MegaOutlinedButton(onClick = { expanded = !expanded }) {
					Text(if (expanded) "Weniger anzeigen" else "Alles anzeigen (${step.body.length} Zeichen)")
				}
			}
		}
	}
}

private fun copyToClipboard(context: Context, text: String) {
	val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
	clipboard.setPrimaryClip(ClipData.newPlainText("MEGA Untis API-Diagnose", text))
	Toast.makeText(context, "In die Zwischenablage kopiert", Toast.LENGTH_SHORT).show()
}

private fun share(context: Context, text: String) {
	val intent = Intent(Intent.ACTION_SEND).apply {
		type = "text/plain"
		putExtra(Intent.EXTRA_SUBJECT, "MEGA Untis API-Diagnose")
		putExtra(Intent.EXTRA_TEXT, text)
	}
	context.startActivity(Intent.createChooser(intent, "Diagnose teilen"))
}
