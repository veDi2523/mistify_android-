package com.mystify.android.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun homeDataIgnoresUnknownKeysAndDefaultsMissingFields() {
        val raw = """
            {
                "unknownTop": 42,
                "greeting": "Good evening",
                "sections": [
                    {
                        "title": "Jump back in",
                        "extraField": "ignored",
                        "cards": [
                            {
                                "uri": "spotify:album:123",
                                "title": "Midnight"
                            }
                        ]
                    }
                ]
            }
        """.trimIndent()
        val res = decodeBridgeResult<HomeDataDto>(raw, json)
        assertTrue(res is BridgeResult.Success)
        val home = (res as BridgeResult.Success).data
        assertEquals("Good evening", home.greeting)
        assertEquals(1, home.sections.size)
        assertEquals("Jump back in", home.sections[0].title)
        assertEquals("spotify:album:123", home.sections[0].cards[0].uri)
        assertEquals("", home.sections[0].cards[0].subtitle)
    }

    @Test
    fun playerStateDefaultsMissingFieldsAndNullTrack() {
        val raw = """{"nowPlaying":null,"playing":false}"""
        val res = decodeBridgeResult<PlayerStateDto>(raw, json)
        assertTrue(res is BridgeResult.Success)
        val state = (res as BridgeResult.Success).data
        assertNull(state.nowPlaying)
        assertEquals(false, state.playing)
        assertEquals("off", state.repeat)
        assertEquals(0L, state.positionMs)
    }

    @Test
    fun errorEnvelopeReturnsBridgeFailure() {
        val raw = """{"error":"network down"}"""
        val res = decodeBridgeResult<HomeDataDto>(raw, json)
        assertTrue(res is BridgeResult.Failure)
        assertEquals("network down", (res as BridgeResult.Failure).message)
    }

    @Test
    fun seekCommandEncodesTaggedJsonForRust() {
        val cmd: PlayerCommandDto = PlayerCommandDto.SeekMs(ms = 12345L)
        val encoded = commandJson.encodeToString(cmd)
        assertEquals("""{"type":"SeekMs","ms":12345}""", encoded)
    }
}
