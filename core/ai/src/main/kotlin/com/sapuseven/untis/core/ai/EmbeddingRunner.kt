package com.sapuseven.untis.core.ai

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import java.io.Closeable

/**
 * Einzige Stelle, die LiteRT-LM für Text-Vektoren benutzt. Nur nach [AiSupport.isSupported]
 * anlegen und nur von einem Hintergrund-Thread aus verwenden (Laden dauert einige Sekunden).
 */
internal class EmbeddingRunner(modelPath: String, cacheDir: String) : Closeable {
	private val engine = EmbeddingEngine(
		EmbeddingEngineConfig(modelPath = modelPath, backend = Backend.CPU(), cacheDir = cacheDir)
	).apply { initialize() }

	private val options = EmbeddingOptions(normalize = true)

	/** Normalisierter Vektor für einen Text */
	fun embed(text: String): FloatArray =
		normalize(engine.computeEmbedding(listOf(InputData.Text(text)), options).embedding)

	override fun close() = engine.close()

	private fun normalize(v: FloatArray): FloatArray {
		var sum = 0.0
		for (x in v) sum += x * x
		val norm = kotlin.math.sqrt(sum).toFloat()
		if (norm <= 0f || kotlin.math.abs(norm - 1f) < 1e-4f) return v
		return FloatArray(v.size) { v[it] / norm }
	}
}
