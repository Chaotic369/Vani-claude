package com.example.voiceassistant.router

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExecutionRouterTest {

    @Test
    fun affirmRecognisesYesNoAndUnknown() {
        assertEquals(true, Affirm.parse("yes"))
        assertEquals(false, Affirm.parse("cancel"))
        assertNull(Affirm.parse("banana"))
    }

    @Test
    fun choiceParserPicksOrdinalAndName() {
        val options = listOf("Rahul Sharma (1)", "Rahul Verma (2)")
        assertEquals(1, ChoiceParser.parse("second", options))
        assertEquals(0, ChoiceParser.parse("sharma", options))
    }

    @Test
    fun routeResultDefaults() {
        val r = RouteResult(handled = true, tier = 1, route = "commands:x", success = true)
        assertEquals("", r.message)
        assertNull(r.patch)
    }
}
