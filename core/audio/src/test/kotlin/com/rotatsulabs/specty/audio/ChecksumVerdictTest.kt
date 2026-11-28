package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ChecksumVerdictTest {
    private val clean = AuthenticityReport(
        Verdict.HI_RES, null, 0.0, listOf(Note(NoteKey.FULL_BAND)), confidence = 70, hiRes = HiRes.VERIFIED,
    )

    @Test
    fun aMismatchMakesTheFileDamagedWhateverTheSpectrumShows() {
        val r = AuthenticityAnalyzer.withChecksum(clean, FlacChecksum.Result.MISMATCH)
        assertEquals(Verdict.DAMAGED, r.verdict)
        assertEquals(listOf(NoteKey.CHECKSUM_MISMATCH), r.notes.map { it.key })
        assertEquals(100, r.confidence)
        assertEquals(Evidence.STRONG, r.evidence)
        assertNull(r.hiRes)
    }

    @Test
    fun aMatchKeepsTheVerdictAndAddsAReassuringNote() {
        val r = AuthenticityAnalyzer.withChecksum(clean, FlacChecksum.Result.MATCH)
        assertEquals(Verdict.HI_RES, r.verdict)
        assertEquals(listOf(NoteKey.FULL_BAND, NoteKey.CHECKSUM_OK), r.notes.map { it.key })
    }

    @Test
    fun noChecksumLeavesTheReportAlone() {
        assertSame(clean, AuthenticityAnalyzer.withChecksum(clean, FlacChecksum.Result.UNAVAILABLE))
        assertSame(clean, AuthenticityAnalyzer.withChecksum(clean, null))
    }
}
