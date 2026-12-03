package com.example.voiceassistant.text
import org.junit.Assert.assertTrue
import org.junit.Test
class TransliteratorTest {
@Test
fun normalizesAndExpandsDevanagariTokens() {
val norm = TextNormalizer().normalize("कॉल मम्मी!")
val expanded = Transliterator().expandVariants(norm)
assertTrue(expanded.any { it.contains("call") || it.contains("mummy") || it.contains("कॉल") })
}
}
