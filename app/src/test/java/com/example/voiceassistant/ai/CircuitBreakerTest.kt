package com.example.voiceassistant.ai
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
class CircuitBreakerTest {
@Test
fun tripsAfterThresholdFailuresAndRecoversAfterCooldown() {
var now = 10_000L
val cb = CircuitBreaker(failureThreshold = 3, cooldownMs = 5_000L, clockMs = { now })
assertTrue(cb.allowRequest("groq", "m1"))
cb.recordFailure("groq", "m1")
cb.recordFailure("groq", "m1")
assertTrue(cb.allowRequest("groq", "m1"))
cb.recordFailure("groq", "m1")
assertFalse(cb.allowRequest("groq", "m1"))
now += 4_999L
assertFalse(cb.allowRequest("groq", "m1"))
now += 2L
assertTrue(cb.allowRequest("groq", "m1"))
}
}
