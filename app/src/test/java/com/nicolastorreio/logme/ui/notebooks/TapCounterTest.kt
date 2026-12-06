package com.nicolastorreio.logme.ui.notebooks

import org.junit.Assert.assertEquals
import org.junit.Test

class TapCounterTest {

    @Test
    fun `the seventh quick tap answers, then the count starts again`() {
        val counter = TapCounter(required = 7, windowMs = 2_000)
        val answers = (1..14).map { counter.tap(it * 300L) }
        assertEquals(listOf(7, 14), answers.withIndex().filter { it.value }.map { it.index + 1 })
    }

    @Test
    fun `a pause starts the count again`() {
        val counter = TapCounter(required = 3, windowMs = 2_000)
        assertEquals(false, counter.tap(0))
        assertEquals(false, counter.tap(1_000))
        // Too late: this one counts as a first tap.
        assertEquals(false, counter.tap(3_001))
        assertEquals(false, counter.tap(5_001))
        assertEquals(true, counter.tap(7_001))
    }
}
