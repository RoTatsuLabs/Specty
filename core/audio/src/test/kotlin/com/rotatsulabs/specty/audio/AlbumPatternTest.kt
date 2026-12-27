package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumPatternTest {
    @Test
    fun aSharedEdgeAcrossMostTracksIsFound() {
        val found = AlbumPattern.find(listOf(16_000.0, 16_100.0, null, 19_500.0, 15_900.0))!!
        assertEquals(3, found.matching)
        assertEquals(5, found.checked)
        assertEquals(16_000.0, found.cutoffHz, 0.1)
    }

    @Test
    fun scatteredOrRareCutoffsSayNothing() {
        assertNull(AlbumPattern.find(listOf(15_000.0, 17_000.0, 19_000.0)))
        assertNull(AlbumPattern.find(listOf(16_000.0, 16_000.0)))
        assertNull(AlbumPattern.find(listOf(16_000.0, 16_000.0, 16_000.0, null, null, null, null)))
    }
}
