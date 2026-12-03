package com.example.voiceassistant.ai

import com.example.voiceassistant.config.AiProvidersConfig
import com.example.voiceassistant.config.ChainEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AiOrchestratorTest {

    private class FakeClient(
        override val provider: String,
        private val result: () -> String
    ) : AiClient {
        override suspend fun complete(model: String, request: AiRequest, timeoutMs: Long): String = result()
        override suspend fun stream(model: String, request: AiRequest, timeoutMs: Long, onDelta: (String) -> Unit): String =
            result().also(onDelta)
    }

    @Test
    fun failsOverFromFirstProviderToSecondOnHttpError() = runBlocking {
        val cfg = AiProvidersConfig(
            pools = mapOf(
                AiPool.FAST.key to listOf(ChainEntry("a", "m1"), ChainEntry("b", "m2"))
            )
        )
        val source = object : AiConfigSource {
            override val aiProviders = cfg
        }
        val clients = mapOf(
            "a" to FakeClient("a") { throw AiException(AiException.Kind.HTTP, 429, "rate limited") },
            "b" to FakeClient("b") { "hello" }
        )
        val orch = AiOrchestrator(source, null, clientFactory = { p, _ -> clients[p] })
        val resp = orch.complete(AiPool.FAST, AiRequest(listOf(AiMessage("user", "hi"))))
        assertEquals("hello", resp.text)
        assertEquals("b", resp.provider)
    }
}
