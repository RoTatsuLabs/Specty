package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatCheckTest {
    @Test
    fun aLossyFileNamedAsLosslessIsCaught() {
        assertEquals("flac", FormatCheck.wrongExtension("Song.FLAC", "mp3"))
        assertEquals("alac", FormatCheck.wrongExtension("a.alac", "aac"))
        assertEquals("wv", FormatCheck.wrongExtension("a.wv", "flac"))
    }

    @Test
    fun aFileThatHoldsWhatItsNameSaysIsFine() {
        assertNull(FormatCheck.wrongExtension("a.flac", "FLAC"))
        assertNull(FormatCheck.wrongExtension("a.mp3", "mp3"))
    }

    @Test
    fun containersThatHoldSeveralCodecsAndUnknownNamesAreNotChecked() {
        for (name in listOf("a.m4a", "a.wav", "a.ogg", "a.aif", "a.dsf", "noextension", "a.")) {
            assertNull(name, FormatCheck.wrongExtension(name, "flac"))
        }
    }

    @Test
    fun theNoteNamesTheExtensionAndWhatTheFileHolds() {
        val info = AudioInfo("Song.flac", "mp3", "mp3", 44_100, 2, null, null, 320_000, 30.0, 1000)
        val report = AuthenticityReport(Verdict.LOSSY_CODEC, null, 0.0, listOf(Note(NoteKey.FULL_BAND)), confidence = 90)
        val r = AuthenticityAnalyzer.withFormat(report, info)
        assertEquals(Note(NoteKey.WRONG_EXTENSION, "flac", "MP3"), r.notes.first())
        assertEquals(report, AuthenticityAnalyzer.withFormat(report, info.copy(displayName = "Song.mp3")))
    }
}
