package com.sapuseven.untis.core.ai.assistant

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ToolCallParserTest {
	@Test
	fun gemmaCalls() {
		val raw = "<start_function_call>call:notiz_eintragen{fach:<escape>Sport<escape>,wann:<escape>nächste Woche Donnerstag<escape>," +
				"stunde:<escape>5./6.<escape>,text:<escape>Badmintonschläger mitnehmen, {wichtig}<escape>}<end_function_call>" +
				"<start_function_call>call:note_eintragen{fach:<escape>Religion<escape>,note:<escape>2<escape>}<end_function_call>"
		val result = ToolCallParser.parse(raw)
		assertIs<AssistantResult.Calls>(result)
		assertEquals(2, result.calls.size)
		assertEquals("Badmintonschläger mitnehmen, {wichtig}", result.calls[0].args["text"])
		assertEquals("5./6.", result.calls[0].args["stunde"])
		assertEquals("Religion", result.calls[1].args["fach"])
	}

	@Test
	fun outOfScope() {
		assertIs<AssistantResult.OutOfScope>(ToolCallParser.parse("NICHT_ZUSTAENDIG"))
	}

	/** Die App muss genau die Werkzeuge aus dem Training benutzen */
	@Test
	fun toolsMatchTraining() {
		var dir: File? = File("").absoluteFile
		while (dir != null && !File(dir, "tools/ki-training/tools.json").exists()) dir = dir.parentFile
		val training = File(dir!!, "tools/ki-training/tools.json").readText()
		val app = File(dir, "core/ai/src/main/res/raw/assistant_tools.json").readText()
		assertEquals(training, app)
	}
}
