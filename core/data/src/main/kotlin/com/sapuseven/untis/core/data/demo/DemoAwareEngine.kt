package com.sapuseven.untis.core.data.demo

import com.sapuseven.untis.core.model.demo.DemoMode
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.InternalAPI

/**
 * Leitet Anfragen an die Demo-Schule ([DemoMode.HOST]) an den eingebauten [DemoServer] weiter.
 * Alle anderen Anfragen gehen unverändert an die echte Netzwerk-Engine.
 */
class DemoAwareEngineFactory(
	private val real: HttpClientEngineFactory<*>,
) : HttpClientEngineFactory<HttpClientEngineConfig> {
	override fun create(block: HttpClientEngineConfig.() -> Unit): HttpClientEngine =
		DemoAwareEngine(real.create())
}

@OptIn(InternalAPI::class)
internal class DemoAwareEngine(
	private val real: HttpClientEngine,
) : HttpClientEngineBase("mega-demo-aware") {

	private val demoLazy = lazy {
		MockEngine { request ->
			val response = DemoServer.handle(
				method = request.method.value,
				path = request.url.encodedPath,
				query = request.url.parameters.entries().associate { it.key to it.value.firstOrNull().orEmpty() },
				body = request.body.toByteArray().decodeToString(),
			)
			respond(
				content = response.body,
				status = HttpStatusCode.fromValue(response.status),
				headers = headersOf(HttpHeaders.ContentType, "${response.contentType}; charset=UTF-8"),
			)
		}
	}
	private val demo: HttpClientEngine get() = demoLazy.value

	override val config: HttpClientEngineConfig get() = real.config

	override val supportedCapabilities get() = real.supportedCapabilities

	override suspend fun execute(data: HttpRequestData): HttpResponseData =
		if (DemoMode.isDemoHost(data.url.host)) demo.execute(data) else real.execute(data)

	override fun close() {
		super.close()
		real.close()
		if (demoLazy.isInitialized()) demo.close()
	}
}
