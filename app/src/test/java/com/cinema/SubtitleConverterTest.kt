package com.cinema

import com.cinema.data.api.SubtitleConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleConverterTest {

    @Test fun srt_becomes_webvtt_with_dots_in_timecodes() {
        val srt = "1\n00:00:01,500 --> 00:00:03,200\nHello\n\n2\n00:00:04,000 --> 00:00:05,000\nWorld\n"
        val vtt = SubtitleConverter.toVtt(srt, "srt")!!
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:01.500 --> 00:00:03.200"))
        assertTrue(vtt.contains("Hello") && vtt.contains("World"))
    }

    @Test fun cue_starting_at_zero_is_kept() {
        val vtt = SubtitleConverter.toVtt("1\n00:00:00,000 --> 00:00:02,000\nFirst\n", "srt")!!
        assertTrue(vtt.contains("First"))
    }

    @Test fun a_number_as_subtitle_text_is_not_mistaken_for_an_index() {
        val vtt = SubtitleConverter.toVtt("1\n00:00:01,000 --> 00:00:02,000\n1984\n", "srt")!!
        assertTrue(vtt.contains("1984"))
    }

    @Test fun existing_webvtt_is_returned_unchanged() {
        val src = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHi\n"
        assertEquals(src.trim(), SubtitleConverter.toVtt(src, "vtt"))
    }

    @Test fun ass_dialogue_lines_are_converted() {
        val ass = "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n" +
            "Dialogue: 0,0:00:01.50,0:00:03.00,Default,,0,0,0,,{\\i1}Hello\\Nthere\n"
        val vtt = SubtitleConverter.toVtt(ass, "ass")
        assertNotNull(vtt)
        assertTrue(vtt!!.contains("00:00:01.500 --> 00:00:03.000"))
        assertTrue(vtt.contains("Hello\nthere"))
    }

    @Test fun empty_or_unreadable_text_gives_null() {
        assertNull(SubtitleConverter.toVtt("", "srt"))
        assertNull(SubtitleConverter.toVtt("just some text without times", "srt"))
    }
}
