package com.example.nasvoeyvolne

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class ComfortTest {
    @Test fun batteryVisibility() {
        assertEquals(null, batteryLevel(""))
        assertEquals(0, batteryLevel("0"))
        assertEquals(100, batteryLevel("100"))
        assertEquals(null, batteryLevel("101"))
        assertEquals(50, batteryLevel("slow"))
    }

    @Test fun wholeInterestsOnly() {
        assertEquals(listOf("кино"), sharedInterests("Кино, кино, рок", " КИНО; рококо, "))
    }

    @Test fun overlappingPages() {
        val m = ChatMessage(1, "a", "b", "hi", "", false)
        assertEquals(listOf(m.copy(read = true), m.copy(id = 2)),
            mergeHistory(listOf(m.copy(id = 2), m), listOf(m.copy(read = true))))
    }

    @Test fun localDayBoundary() {
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+03:00"))
            assertEquals("02.01 01:15", localTime("2026-01-01T22:15:00.000Z"))
        } finally { TimeZone.setDefault(zone) }
    }
}
