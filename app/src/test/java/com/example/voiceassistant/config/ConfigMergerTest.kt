package com.example.voiceassistant.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ConfigMergerTest {

    private fun obj(s: String) = Json.parseToJsonElement(s).jsonObject

    @Test
    fun nestedObjectsMergeAndPrimitivesOverwrite() {
        val base = obj("""{"a":{"x":1,"y":2},"b":"keep","c":"old"}""")
        val overlay = obj("""{"a":{"y":3},"c":"new"}""")
        val merged = ConfigMerger.merge(base, overlay)
        assertEquals("1", merged["a"]!!.jsonObject["x"]!!.jsonPrimitive.content)
        assertEquals("3", merged["a"]!!.jsonObject["y"]!!.jsonPrimitive.content)
        assertEquals("keep", merged["b"]!!.jsonPrimitive.content)
        assertEquals("new", merged["c"]!!.jsonPrimitive.content)
    }
}
