package com.cinema

import com.cinema.ui.components.parseTimeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeInputTest {
    @Test fun hours_minutes_seconds() = assertEquals(5_130_000L, parseTimeInput("1:25:30"))
    @Test fun minutes_and_seconds() = assertEquals(2_710_000L, parseTimeInput("45:10"))
    @Test fun a_bare_number_means_minutes() = assertEquals(5_400_000L, parseTimeInput("90"))
    @Test fun spaces_are_ignored() = assertEquals(60_000L, parseTimeInput(" 1:00 "))
    @Test fun garbage_gives_null() {
        assertNull(parseTimeInput("abc"))
        assertNull(parseTimeInput("1:2:3:4"))
        assertNull(parseTimeInput("-5"))
        assertNull(parseTimeInput(""))
    }
}
