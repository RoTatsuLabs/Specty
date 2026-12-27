package com.rotatsulabs.specty.audio

import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Judges the top of a file's long-term spectrum for signs of a lossy or upsampled origin.
 *
 * A verdict needs positive evidence. A brick-wall cutoff points to a transcode, content that reaches the top of the
 * band points to genuine audio, and anything the measurements cannot separate (silence, too little music, a faint top
 * end, sections that disagree) is reported as inconclusive. All widths are in Hz and all levels are normalised to the
 * fixed [AnalysisVersion.AUTH_FFT] transform, so the outcome does not depend on how the spectrogram is drawn.
 */
object AuthenticityAnalyzer {
    /** Lossless above this sample rate is called Hi-Res. */
    private const val HI_RES_ABOVE_HZ = 48_000
    private const val TOP_AT_PEAKS_CONFIDENCE = 60
    private const val MIN_DYNAMIC_DB = 25.0
    private const val MIN_CLIFF_DB = 22.0

    /** A cliff this deep is a clear one; confidence rises from here. */
    private const val STRONG_CLIFF_DB = 28.0
    private const val MIN_CLIFF_DB_PER_KHZ = 12.0
    private val CLIFF_WIDTHS_HZ = doubleArrayOf(300.0, 600.0, 1200.0, 2400.0)
    private const val PERMANENT_DROP_DB = 15.0

    /** Mean level of the 1.5 to 5 kHz band (dB per bin at [AnalysisVersion.AUTH_FFT]) below which there is nothing to judge. */
    private const val SILENT_REFERENCE_DB = -95.0

    /** The top end this close to the mid band means content reaches the top. */
    private const val FULL_BAND_GAP_DB = 50.0

    /** Above the Nyquist of a 44.1 or 48 kHz source, music falls or lies flat; a floor that rises this fast is shaped noise. */
    private const val RISING_FROM_HZ = 25_000.0
    private const val RISING_DB_PER_KHZ = 0.5
    private const val RISING_MIN_SPAN_HZ = 8_000.0

    /** The top end this far below the mid band is empty. Between the two limits nothing can be said. */
    private const val EMPTY_TOP_GAP_DB = 65.0

    /** An edge this close to Nyquist is the end of the band, not a cutoff. */
    private const val NYQUIST_EDGE = 0.985

    /** In a file above 48 kHz the converter filter ends at 0.95 to 0.98 of Nyquist; that edge is not a finding. */
    private const val HIGH_RATE_NYQUIST_EDGE = 0.95

    /** A roll-off that ends below this is lower than a modern master usually goes; the cause is left open. */
    private const val LOW_ROLLOFF_HZ = 16_500.0

    /** Below this the band is too narrow for a check of the top end. */
    private const val MIN_NYQUIST_HZ = 10_000.0

    /** Sections with a clear reading needed before a section-by-section statement is made. */
    private const val MIN_CLEAR_SECTIONS = 3

    /** Below this share of agreeing sections the track gets no verdict. */
    private const val MIXED_SHARE = 0.5

    const val TIMELINE_SEGMENTS = AuthSpectrumAnalyzer.SECTIONS

    /** What the container alone shows for a lossy file whose audio could not be decoded, so nothing was measured. */
    fun unmeasured(info: AudioInfo): AuthenticityReport = AuthenticityReport(
        Verdict.LOSSY_CODEC, null, 0.0,
        listOf(Note(NoteKey.LOSSY_CODEC, Codecs.displayName(info.codec)), Note(NoteKey.NO_DECODER)),
        confidence = 99,
    )

    /**
     * What the person is told. A sharp edge or a roll-off that nothing else ties to a lossy or upsampled origin, and a
     * spectrum that cannot be read, say nothing against the file, so they are reported as lossless (Hi-Res when that
     * is verified) with the edge kept as a plain note. Only evidence of a problem changes the verdict.
     */
    fun reassure(report: AuthenticityReport, info: AudioInfo): AuthenticityReport {
        val unreadable = report.notes.any { it.key == NoteKey.NO_SIGNAL || it.key == NoteKey.NO_DECODER }
        val plain = when (report.verdict) {
            Verdict.BAND_LIMITED, Verdict.ROLLOFF -> true
            Verdict.INCONCLUSIVE -> !unreadable
            else -> false
        }
        if (!plain) return report
        val edge = report.cutoffHz ?: report.emptyAboveHz
        val kept = report.notes.filter { it.key in KEPT_NOTES }
        return report.copy(
            verdict = if (info.sampleRate > HI_RES_ABOVE_HZ && report.hiRes == HiRes.VERIFIED) Verdict.HI_RES else Verdict.GENUINE,
            confidence = 0,
            notes = (if (edge != null) listOf(Note(NoteKey.CONTENT_REACHES, fmt(edge / 1000.0))) else emptyList()) + kept,
        )
    }

    /** Says so when the file name names a codec other than the one the file holds. */
    fun withFormat(report: AuthenticityReport, info: AudioInfo): AuthenticityReport {
        val extension = FormatCheck.wrongExtension(info.displayName, info.codec) ?: return report
        return report.copy(notes = listOf(Note(NoteKey.WRONG_EXTENSION, extension, Codecs.displayName(info.codec))) + report.notes)
    }

    /** A stored checksum settles it: a mismatch means damaged audio whatever the spectrum shows. */
    fun withChecksum(report: AuthenticityReport, result: FlacChecksum.Result?): AuthenticityReport = when (result) {
        FlacChecksum.Result.MISMATCH -> report.copy(
            verdict = Verdict.DAMAGED, confidence = 100, encoderGuess = null, hiRes = null,
            notes = listOf(Note(NoteKey.CHECKSUM_MISMATCH)),
        )
        FlacChecksum.Result.MATCH -> report.copy(notes = report.notes + Note(NoteKey.CHECKSUM_OK))
        else -> report
    }

    private val KEPT_NOTES = setOf(
        NoteKey.BITS_PADDED, NoteKey.SIXTEEN_BIT_FILE, NoteKey.FLOOR_AT_16BIT, NoteKey.FLOOR_BELOW_16BIT,
        NoteKey.RATE_UNCONFIRMED, NoteKey.TOP_AT_PEAKS, NoteKey.RISING_NOISE,
    )

    /** Full judgement from the spectra built by [AuthSpectrumAnalyzer]. */
    fun assess(
        info: AudioInfo,
        spectra: AuthSpectra,
        effectiveBitDepth: Int?,
        upsample: UpsampleEvidence.Finding? = null,
    ): AuthenticityReport {
        // The spectra come from the decoded PCM, whose rate is what the frequency axis means.
        val measured = if (spectra.sampleRate != info.sampleRate) info.copy(sampleRate = spectra.sampleRate) else info
        val base = analyze(measured, spectra.whole, spectra.fftSize, effectiveBitDepth)
        val (report, signs) = insights(base, measured, spectra.whole, spectra.fftSize, spectra.sections)
        return withHiRes(withEvidence(report, measured, spectra, upsample, signs), measured, spectra, effectiveBitDepth)
    }

    /**
     * Adds what the samples themselves show, using the checks from Mornye (see [UpsampleEvidence], [NoiseFloor]).
     * A sample-and-hold or interpolation pattern is proof of upsampling whatever the spectrum says. A cutoff-based
     * upsampled verdict is backed by a noise floor at 16-bit level, and withdrawn when the floor is below it, because
     * a file with that much resolution is not a stretched CD.
     */
    /**
     * The average spectrum can show a cut where the loudest frames carry content above a 44.1 or 48 kHz source's
     * limit. That content settles it: the file is read as full band instead of as cut off.
     */
    private fun withTopContent(report: AuthenticityReport, info: AudioInfo, spectra: AuthSpectra): AuthenticityReport {
        if (info.sampleRate <= HI_RES_ABOVE_HZ) return report
        if (report.verdict == Verdict.HI_RES || report.verdict == Verdict.GENUINE) return report
        if (report.shape == SpectrumShape.NO_SIGNAL || report.shape == SpectrumShape.FULL_BAND) return report
        if (report.notes.any { it.key == NoteKey.RISING_NOISE }) return report
        if ((report.cutoffHz ?: 0.0) >= TopContent.FROM_HZ) return report
        val margin = TopContent.marginDb(spectra.peak, spectra.quietFloorVariance, spectra.sampleRate, spectra.fftSize)
        if (margin == null || margin < TopContent.MARGIN_DB) return report
        return report.copy(
            verdict = Verdict.HI_RES, cutoffHz = null, cliffDropDb = 0.0, emptyAboveHz = null, encoderGuess = null,
            shape = SpectrumShape.FULL_BAND, confidence = TOP_AT_PEAKS_CONFIDENCE,
            notes = listOf(Note(NoteKey.TOP_AT_PEAKS)) + report.notes.filter { it.key == NoteKey.BITS_PADDED },
        )
    }

    /**
     * Sets [AuthenticityReport.hiRes] for a lossless file above 48 kHz. A 16-bit file is not Hi-Res whatever its rate.
     * Real content above 24 kHz or a floor below 16-bit verifies it; a 16-bit floor beside real content leaves it
     * unconfirmed, since dither and an analog floor of the same level read alike; a 16-bit floor with nothing above
     * 24 kHz, or an upsampled CD-rate source, is not Hi-Res.
     */
    private fun withHiRes(report: AuthenticityReport, info: AudioInfo, spectra: AuthSpectra, effectiveBitDepth: Int?): AuthenticityReport {
        if (info.sampleRate <= HI_RES_ABOVE_HZ || info.isLossy || info.isDolbyAtmos) return report
        if (report.verdict == Verdict.LOSSY_CODEC || report.verdict == Verdict.DOLBY_ATMOS || report.shape == SpectrumShape.NO_SIGNAL) return report
        fun result(state: HiRes, vararg more: Note) =
            report.copy(hiRes = state, notes = report.notes + more.filter { n -> report.notes.none { it.key == n.key } })

        val padded = BitDepth.paddingNote(info.bitDepth, effectiveBitDepth).isNotEmpty()
        val upsampledFrom = if (report.verdict == Verdict.UPSAMPLED) UpsampleEdge.match(report.cutoffHz ?: 0.0, info.sampleRate) else null
        when {
            padded -> return result(HiRes.NOT_HI_RES)
            (info.bitDepth ?: Int.MAX_VALUE) <= 16 -> return result(HiRes.NOT_HI_RES, Note(NoteKey.SIXTEEN_BIT_FILE))
            report.verdict == Verdict.UPSAMPLED && upsampledFrom?.hiRes != true -> return result(HiRes.NOT_HI_RES)
            report.verdict == Verdict.LOSSY_SOURCE || report.verdict == Verdict.POSSIBLE_LOSSY_SOURCE -> return result(HiRes.NOT_HI_RES)
        }
        val floor = NoiseFloor.classify(spectra.quietFloorVariance)
        val rising = report.notes.any { it.key == NoteKey.RISING_NOISE }
        val content = !rising && (
            report.verdict == Verdict.HI_RES || report.shape == SpectrumShape.FULL_BAND ||
                report.notes.any { it.key == NoteKey.TOP_AT_PEAKS } ||
                (TopContent.marginDb(spectra.peak, spectra.quietFloorVariance, spectra.sampleRate, spectra.fftSize, report.cutoffHz) ?: Double.NEGATIVE_INFINITY) >= TopContent.MARGIN_DB
            )
        if (content) return result(if (floor?.level == NoiseFloor.Level.AT_16BIT) HiRes.UNCONFIRMED else HiRes.VERIFIED)
        return when (floor?.level) {
            NoiseFloor.Level.BELOW_16BIT -> result(HiRes.VERIFIED, Note(NoteKey.FLOOR_BELOW_16BIT))
            NoiseFloor.Level.AT_16BIT -> result(HiRes.NOT_HI_RES, Note(NoteKey.FLOOR_AT_16BIT))
            else -> result(HiRes.UNCONFIRMED)
        }
    }

    private fun withEvidence(
        reported: AuthenticityReport,
        info: AudioInfo,
        spectra: AuthSpectra,
        upsample: UpsampleEvidence.Finding?,
        signs: CutoffSigns,
    ): AuthenticityReport {
        if (reported.verdict == Verdict.LOSSY_CODEC || reported.verdict == Verdict.DOLBY_ATMOS) return reported
        if (upsample != null) {
            val key = if (upsample.kind == UpsampleEvidence.Kind.SAMPLE_HOLD) NoteKey.UPSAMPLE_HOLD else NoteKey.UPSAMPLE_LINE
            val sourceKhz = fmt(upsample.sourceHz / 1000.0)
            return reported.copy(
                verdict = Verdict.UPSAMPLED, confidence = 97, encoderGuess = null,
                notes = listOf(Note(key, upsample.ratio, sourceKhz)) + reported.notes.filter { it.key == NoteKey.BITS_PADDED },
            )
        }
        val report = withTopContent(reported, info, spectra)
        val source = if (report.verdict == Verdict.UPSAMPLED) UpsampleEdge.match(report.cutoffHz ?: 0.0, info.sampleRate) else null
        val floor = NoiseFloor.classify(spectra.quietFloorVariance, source?.let { it.nyquistHz / (info.sampleRate / 2.0) } ?: 1.0)
        val padded = report.notes.any { it.key == NoteKey.BITS_PADDED }
        if (report.verdict == Verdict.HI_RES) {
            // A high sample rate is not resolution. Full-band content is not enough when the samples themselves
            // carry no more than CD-level detail, so that file is reported as lossless without the Hi-Res label.
            return if (padded || (info.bitDepth ?: Int.MAX_VALUE) <= 16 || floor?.level == NoiseFloor.Level.AT_16BIT) {
                report.copy(verdict = Verdict.GENUINE, notes = report.notes + Note(NoteKey.RATE_UNCONFIRMED))
            } else {
                report
            }
        }
        if (report.verdict != Verdict.UPSAMPLED) return report
        // An edge where a 44.1 or 48 kHz source would end is a lead, not proof. It is confirmed by something that is
        // not the spectrum (a 16-bit noise floor, 16-bit data in a wider file) or by an edge that is steep, empty
        // above and the same all through the track. A 88.2 or 96 kHz source has no 16-bit floor to show, so for
        // that edge only the spectral signs count and a deep floor does not withdraw it.
        val cutoffKhz = fmt((report.cutoffHz ?: 0.0) / 1000.0)
        val rateKhz = fmt(info.sampleRate / 1000.0)
        val fromHiRes = source?.hiRes == true
        if (!fromHiRes && floor?.level == NoiseFloor.Level.BELOW_16BIT) {
            return report.copy(
                verdict = Verdict.BAND_LIMITED,
                confidence = (report.confidence - 15).coerceAtLeast(5),
                notes = report.notes.map {
                    if (it.key == NoteKey.UPSAMPLED) Note(NoteKey.BAND_LIMITED, it.args[0]) else it
                } + Note(NoteKey.FLOOR_BELOW_16BIT),
            )
        }
        val independent = !fromHiRes && (padded || floor?.level == NoiseFloor.Level.AT_16BIT)
        if (!independent && signs.spectral < 3) {
            return report.copy(
                verdict = Verdict.BAND_LIMITED,
                confidence = (report.confidence - 15).coerceAtLeast(5),
                notes = report.notes.map {
                    if (it.key == NoteKey.UPSAMPLED) Note(NoteKey.UPSAMPLE_POSSIBLE, cutoffKhz, rateKhz, source?.lowKhz ?: "44.1", source?.highKhz ?: "48") else it
                },
            )
        }
        return if (floor?.level == NoiseFloor.Level.AT_16BIT) {
            report.copy(
                confidence = (report.confidence + 8).coerceAtMost(95),
                notes = report.notes + Note(NoteKey.FLOOR_AT_16BIT),
            )
        } else {
            report
        }
    }

    /**
     * Whole-track reading only: the verdict the average spectrum supports before sections are checked.
     * [withInsights] completes it and may withdraw it.
     */
    fun analyze(
        info: AudioInfo,
        averageDb: FloatArray,
        fftSize: Int,
        effectiveBitDepth: Int?,
    ): AuthenticityReport {
        val d = detect(averageDb, info.sampleRate, fftSize)
        val cutoff = d.cutoff
        val cutoffKhz = cutoff?.let { fmt(it / 1000.0) }

        // What the container says does not depend on the audio.
        if (info.isDolbyAtmos) {
            return AuthenticityReport(
                Verdict.DOLBY_ATMOS, cutoff, d.drop,
                listOf(Note(NoteKey.ATMOS)),
                shape = d.shape,
            )
        }
        if (info.isLossy) {
            val name = Codecs.displayName(info.codec)
            val note = if (cutoffKhz != null) Note(NoteKey.LOSSY_CODEC_EDGE, name, cutoffKhz) else Note(NoteKey.LOSSY_CODEC, name)
            return AuthenticityReport(Verdict.LOSSY_CODEC, cutoff, d.drop, listOf(note), shape = d.shape)
        }

        val bitNote = BitDepth.paddingNote(info.bitDepth, effectiveBitDepth)  // empty unless padded
        return when (d.shape) {
            SpectrumShape.NO_SIGNAL -> AuthenticityReport(
                Verdict.INCONCLUSIVE, null, 0.0,
                listOf(Note(NoteKey.NO_SIGNAL)) + bitNote,
                shape = d.shape,
            )
            SpectrumShape.UNCLEAR -> AuthenticityReport(
                Verdict.INCONCLUSIVE, null, 0.0,
                listOf(Note(if ((d.topSlope ?: 0.0) >= RISING_DB_PER_KHZ && d.gap <= FULL_BAND_GAP_DB) NoteKey.RISING_NOISE else NoteKey.FAINT_TOP)) + bitNote,
                shape = d.shape,
            )
            SpectrumShape.FULL_BAND -> AuthenticityReport(
                if (info.sampleRate > HI_RES_ABOVE_HZ) Verdict.HI_RES else Verdict.GENUINE, null, 0.0,
                listOf(Note(NoteKey.FULL_BAND)) + bitNote,
                shape = d.shape,
            )
            SpectrumShape.GRADUAL_ROLLOFF -> AuthenticityReport(
                // An observation about the spectrum, not a statement about the source: no sharp edge was found.
                Verdict.ROLLOFF, null, 0.0,
                listOf(Note(NoteKey.ROLLOFF, fmt((d.emptyAboveHz ?: 0.0) / 1000.0))) +
                    (if ((d.emptyAboveHz ?: Double.MAX_VALUE) <= LOW_ROLLOFF_HZ) listOf(Note(NoteKey.ROLLOFF_LOW)) else emptyList()) +
                    bitNote,
                emptyAboveHz = d.emptyAboveHz, shape = d.shape,
            )
            SpectrumShape.ABRUPT_CUTOFF -> {
                val edge = cutoff ?: 0.0
                val rateKhz = fmt(info.sampleRate / 1000.0)
                val source = UpsampleEdge.match(edge, info.sampleRate)
                val (verdict, note) = when {
                    edge <= 16_800.0 -> Verdict.LOSSY_SOURCE to Note(NoteKey.HARD_CUTOFF, cutoffKhz.orEmpty())
                    source != null ->
                        Verdict.UPSAMPLED to Note(NoteKey.UPSAMPLED, cutoffKhz.orEmpty(), rateKhz, source.lowKhz, source.highKhz)
                    info.sampleRate <= 48_000 && edge <= 20_800.0 ->
                        Verdict.POSSIBLE_LOSSY_SOURCE to Note(NoteKey.SHARP_CUTOFF, cutoffKhz.orEmpty())
                    else -> Verdict.BAND_LIMITED to Note(NoteKey.BAND_LIMITED, cutoffKhz.orEmpty())
                }
                AuthenticityReport(verdict, cutoff, d.drop, listOf(note) + bitNote, emptyAboveHz = d.emptyAboveHz, shape = d.shape)
            }
        }
    }

    /**
     * Checks the verdict against sections of the track and adds confidence, a per-section cutoff track and an encoder
     * guess. [sections] holds one average spectrum per slice of the track (null for slices without audible content).
     * Sections that cannot be read clearly neither support nor contradict the verdict; they simply are not evidence.
     */
    fun withInsights(
        report: AuthenticityReport,
        info: AudioInfo,
        averageDb: FloatArray,
        fftSize: Int,
        sections: List<FloatArray?>,
    ): AuthenticityReport = insights(report, info, averageDb, fftSize, sections).first

    /**
     * What backs an abrupt cutoff beyond the edge itself. An edge alone is one spectral fact and masters are filtered
     * too, so the verdict also asks for each of these, which a lossy transcode shows and a mastering filter often does not.
     */
    class CutoffSigns(
        /** The drop is at least [STEEP_DB]: a brick wall rather than a filter slope. */
        val steep: Boolean,
        /** Nothing is left above the edge, where dither or noise would leave a floor. */
        val empty: Boolean,
        /** The edge sits at the same frequency in nearly every section of the track. */
        val stable: Boolean,
        /** The edge is where a common encoder low-passes. A hint only: many masters sit near these too. */
        val signature: Boolean,
    ) {
        /** Spectral signs only; the encoder signature is not counted, it only adds to the evidence score. */
        val spectral: Int get() = (if (steep) 1 else 0) + (if (empty) 1 else 0) + (if (stable) 1 else 0)
        val points: Int get() = spectral + (if (signature) 1 else 0)

        companion object {
            val NONE = CutoffSigns(steep = false, empty = false, stable = false, signature = false)
        }
    }

    private const val STEEP_DB = 40.0

    /** Low-pass points of common encoders, in Hz; see [encoderGuess]. */
    private val ENCODER_EDGES = doubleArrayOf(16_000.0, 17_000.0, 17_250.0, 17_500.0, 18_000.0, 18_600.0, 19_000.0, 19_500.0, 20_000.0, 20_500.0)

    private fun insights(
        report: AuthenticityReport,
        info: AudioInfo,
        averageDb: FloatArray,
        fftSize: Int,
        sections: List<FloatArray?>,
    ): Pair<AuthenticityReport, CutoffSigns> {
        if (report.verdict == Verdict.INCONCLUSIVE) return report.copy(confidence = 0) to CutoffSigns.NONE
        val whole = detect(averageDb, info.sampleRate, fftSize)
        val cutoffs = FloatArray(sections.size)
        var clear = 0
        var agreeing = 0
        for ((i, spectrum) in sections.withIndex()) {
            if (spectrum == null) continue
            val d = detect(spectrum, info.sampleRate, fftSize)
            d.cutoff?.let { cutoffs[i] = it.toFloat() }
            if (d.shape == SpectrumShape.NO_SIGNAL || d.shape == SpectrumShape.UNCLEAR) continue
            clear++
            val same = when (whole.shape) {
                SpectrumShape.ABRUPT_CUTOFF ->
                    d.shape == SpectrumShape.ABRUPT_CUTOFF && abs((d.cutoff ?: 0.0) - (whole.cutoff ?: 0.0)) <= 1000.0
                else -> d.shape == whole.shape
            }
            if (same) agreeing++
        }
        val withCounts = report.copy(
            segmentCutoffs = cutoffs, emptyAboveHz = whole.emptyAboveHz.takeIf { report.shape.hasEmptyTop() },
            sectionsJudged = clear, sectionsAgreeing = agreeing,
        )

        val fromContainer = report.verdict == Verdict.LOSSY_CODEC || report.verdict == Verdict.DOLBY_ATMOS
        if (!fromContainer) {
            if (clear >= MIN_CLEAR_SECTIONS && agreeing.toDouble() / clear < MIXED_SHARE) {
                return withCounts.copy(
                    verdict = Verdict.INCONCLUSIVE, cutoffHz = null, cliffDropDb = 0.0, confidence = 0, encoderGuess = null,
                    notes = listOf(Note(NoteKey.SECTIONS_DISAGREE, agreeing, clear)),
                ) to CutoffSigns.NONE
            }
            if (clear < MIN_CLEAR_SECTIONS && report.shape != SpectrumShape.ABRUPT_CUTOFF) {
                return withCounts.copy(
                    verdict = Verdict.INCONCLUSIVE, cutoffHz = null, cliffDropDb = 0.0, confidence = 0, encoderGuess = null,
                    notes = listOf(Note(NoteKey.TOO_LITTLE_CLEAR)),
                ) to CutoffSigns.NONE
            }
        }

        val edge = report.cutoffHz
        val signs = if (!fromContainer && report.shape == SpectrumShape.ABRUPT_CUTOFF && edge != null) {
            val spread = cutoffs.filter { it > 0f }.map { abs(it - edge.toFloat()) }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2].toDouble() }
            CutoffSigns(
                steep = report.cliffDropDb >= STEEP_DB,
                empty = whole.emptyAboveHz?.let { it - edge <= 1500.0 } == true,
                stable = clear >= MIN_CLEAR_SECTIONS && agreeing.toDouble() / clear >= 0.7 && spread <= 400.0,
                signature = ENCODER_EDGES.any { abs(it - edge) <= 150.0 },
            )
        } else {
            CutoffSigns.NONE
        }
        val classified = if (signs !== CutoffSigns.NONE) classifyEdge(withCounts, info, edge!!, signs) else withCounts

        val guess = if (classified.shape == SpectrumShape.ABRUPT_CUTOFF &&
            (classified.verdict == Verdict.LOSSY_SOURCE || classified.verdict == Verdict.POSSIBLE_LOSSY_SOURCE)
        ) {
            classified.cutoffHz?.let { encoderGuess(it, info.codec) }
        } else {
            null
        }
        val limited = !fromContainer && clear < MIN_CLEAR_SECTIONS
        return classified.copy(
            confidence = confidence(classified, whole, clear, agreeing, signs),
            encoderGuess = guess,
            notes = if (limited) classified.notes + Note(NoteKey.FEW_SECTIONS, clear) else classified.notes,
        ) to signs
    }

    /**
     * Words an abrupt edge once its supporting signs are known. Lossy origin needs more than the edge: a low edge
     * needs two signs, a high one three, and an edge with fewer is reported as what it is, a sharp cutoff.
     */
    private fun classifyEdge(report: AuthenticityReport, info: AudioInfo, edge: Double, signs: CutoffSigns): AuthenticityReport {
        val khz = fmt(edge / 1000.0)
        val rateKhz = fmt(info.sampleRate / 1000.0)
        val source = UpsampleEdge.match(edge, info.sampleRate)
        val (verdict, note) = when {
            source != null -> Verdict.UPSAMPLED to Note(NoteKey.UPSAMPLED, khz, rateKhz, source.lowKhz, source.highKhz)
            edge <= 16_800.0 ->
                if (signs.points >= 2) Verdict.LOSSY_SOURCE to Note(NoteKey.HARD_CUTOFF, khz)
                else Verdict.POSSIBLE_LOSSY_SOURCE to Note(NoteKey.SHARP_CUTOFF, khz)
            edge <= 20_800.0 ->
                if (signs.points >= 3) Verdict.POSSIBLE_LOSSY_SOURCE to Note(NoteKey.SHARP_CUTOFF, khz)
                else Verdict.BAND_LIMITED to Note(NoteKey.BAND_LIMITED, khz)
            else -> Verdict.BAND_LIMITED to Note(NoteKey.BAND_LIMITED, khz)
        }
        return report.copy(verdict = verdict, notes = listOf(note) + report.notes.drop(1))
    }

    private fun SpectrumShape.hasEmptyTop() = this == SpectrumShape.ABRUPT_CUTOFF || this == SpectrumShape.GRADUAL_ROLLOFF

    /**
     * Built from measured evidence only: how strong the signature is and how much of the track shows it. Sections that
     * could not be read add nothing, and a verdict without enough clear sections is held below 50.
     */
    private fun confidence(r: AuthenticityReport, d: Detection, clear: Int, agreeing: Int, signs: CutoffSigns): Int {
        if (r.verdict == Verdict.LOSSY_CODEC || r.verdict == Verdict.DOLBY_ATMOS) return 99
        val agree = if (clear >= MIN_CLEAR_SECTIONS) agreeing.toDouble() / clear else null
        var c = when (r.shape) {
            SpectrumShape.ABRUPT_CUTOFF ->
                28.0 + ((r.cliffDropDb - STRONG_CLIFF_DB) / 32.0 * 22.0).coerceIn(0.0, 22.0) +
                    (if (d.dynamic >= 35.0) 5.0 else 0.0) + 25.0 * (agree ?: 0.0) + 4.0 * signs.points
            SpectrumShape.FULL_BAND ->
                30.0 + ((FULL_BAND_GAP_DB - d.gap) / FULL_BAND_GAP_DB * 20.0).coerceIn(0.0, 20.0) + 40.0 * (agree ?: 0.0)
            SpectrumShape.GRADUAL_ROLLOFF ->
                25.0 + ((d.gap - EMPTY_TOP_GAP_DB) / 30.0 * 20.0).coerceIn(0.0, 20.0) + 30.0 * (agree ?: 0.0)
            else -> 0.0
        }
        c -= when (r.verdict) {
            Verdict.POSSIBLE_LOSSY_SOURCE -> 8.0
            Verdict.BAND_LIMITED -> 12.0
            else -> 0.0
        }
        if (agree == null) c = min(c, 49.0)
        return c.roundToInt().coerceIn(5, 95)
    }

    /** Typical low-pass frequencies of common encoders; a hint, since presets and encoders vary. */
    fun encoderGuess(cutoffHz: Double, codec: String): String? {
        val khz = cutoffHz / 1000.0
        val family = if (codec.equals("aac", true)) "AAC" else if (codec.equals("opus", true)) "Opus" else "MP3 / AAC"
        return when {
            khz < 10.0 -> null
            khz < 15.2 -> "$family at a low bitrate (about 96 kbps or less)"
            khz < 16.4 -> "$family around 112 to 128 kbps"
            khz < 17.6 -> "$family around 128 to 160 kbps (LAME 128 kbps low-passes near 17 kHz)"
            khz < 19.0 -> "$family around 160 to 192 kbps (LAME V2 is near 18.6 kHz)"
            khz < 20.2 -> "$family around 224 to 256 kbps (LAME V0 is near 19.5 kHz)"
            khz < 21.2 -> "$family at 256 to 320 kbps (LAME 320 kbps is near 20.5 kHz)"
            else -> null
        }
    }

    /** What the search of an average spectrum found. Levels are dB per bin of the spectrum passed in. */
    class Detection(
        /** Mean level of the 1.5 to 5 kHz band. */
        val reference: Double,
        /** Reference minus the level of the top few percent of bins. */
        val dynamic: Double,
        /** Reference minus the level just below Nyquist. */
        val gap: Double,
        val drop: Double,
        val shape: SpectrumShape,
        /** Edge of a steep cutoff, or null. Nyquist is never used as a stand-in. */
        val cutoff: Double?,
        /** Start of the empty top band, set only when the shape has one. */
        val emptyAboveHz: Double?,
        /** dB per kHz above [RISING_FROM_HZ]; null at 48 kHz or less. */
        val topSlope: Double? = null,
    ) {
        val hasCliff: Boolean get() = cutoff != null
    }

    fun detect(averageDb: FloatArray, sampleRate: Int, fftSize: Int): Detection {
        val bins = averageDb.size
        val binHz = sampleRate.toDouble() / fftSize
        val nyquist = sampleRate / 2.0
        val none = Detection(-200.0, 0.0, 0.0, 0.0, SpectrumShape.NO_SIGNAL, null, null)
        if (nyquist < MIN_NYQUIST_HZ || bins < 64) return none

        // Per-bin levels of noise-like signals rise by 3 dB per halving of the transform; this brings them to AUTH_FFT.
        val norm = 10.0 * log10(fftSize.toDouble() / AnalysisVersion.AUTH_FFT)
        val s = smooth(averageDb, max(1, (65.0 / binHz).roundToInt()))

        val k1 = (1500.0 / binHz).toInt().coerceIn(0, bins - 1)
        val k2 = (5000.0 / binHz).toInt().coerceIn(k1 + 1, bins)
        var reference = 0.0
        for (k in k1 until k2) reference += s[k]
        reference /= (k2 - k1)
        if (reference + norm < SILENT_REFERENCE_DB) return Detection(reference, 0.0, 0.0, 0.0, SpectrumShape.NO_SIGNAL, null, null)

        val floorBins = max(8, bins * 3 / 100).coerceAtMost(bins)
        val floor = median(s.copyOfRange(bins - floorBins, bins))
        val dynamic = reference - floor

        val topFrom = (bins * 0.92).toInt()
        val topTo = (bins * 0.99).toInt().coerceAtLeast(topFrom + 8).coerceAtMost(bins)
        val topLevel = median(s.copyOfRange(topFrom, topTo))
        val gap = reference - topLevel

        // A cliff is a steep drop after which the spectrum never climbs back up. A brick-wall filter drops in a few
        // hundred Hz, a resampler's transition band takes a few kHz, so several widths are tried. The drop has to be
        // at least MIN_CLIFF_DB and at least MIN_CLIFF_DB_PER_KHZ for its width. Notches and gradual roll-off do not qualify.
        val startK = (4000.0 / binHz).roundToInt()
        val suffixMax = FloatArray(bins)
        run {
            var running = Float.NEGATIVE_INFINITY
            for (k in bins - 1 downTo 0) {
                if (s[k] > running) running = s[k]
                suffixMax[k] = running
            }
        }
        var bestDrop = 0.0
        var bestK = -1
        var bestWindow = 0
        if (dynamic >= MIN_DYNAMIC_DB) {
            for (widthHz in CLIFF_WIDTHS_HZ) {
                val window = max(3, (widthHz / binHz).roundToInt())
                if (startK + window >= bins) continue
                val needed = max(MIN_CLIFF_DB, MIN_CLIFF_DB_PER_KHZ * widthHz / 1000.0)
                for (k in startK until bins - window) {
                    val drop = (s[k] - s[k + window]).toDouble()
                    if (drop >= needed && drop > bestDrop && suffixMax[k + window] <= s[k] - PERMANENT_DROP_DB) {
                        bestDrop = drop
                        bestK = k
                        bestWindow = window
                    }
                }
            }
        }
        var cutoff: Double? = null
        if (bestK >= 0) {
            // Edge = first bin that falls below the midpoint of the drop.
            val mid = (s[bestK] + s[bestK + bestWindow]) / 2f
            var edge = bestK
            while (edge < bestK + bestWindow && s[edge] > mid) edge++
            val hz = edge * binHz
            if (hz < nyquist * (if (sampleRate > HI_RES_ABOVE_HZ) HIGH_RATE_NYQUIST_EDGE else NYQUIST_EDGE)) cutoff = hz
        }

        // Highest frequency still above the noise floor: everything past it is empty.
        var emptyAbove: Double? = null
        val threshold = max(floor + 6.0, -110.0 - norm).toFloat()
        var top = bins - 1
        while (top > 0 && s[top] <= threshold) top--
        val topHz = (top + 1) * binHz
        if (top < bins - 1 && topHz < nyquist * 0.97 && topHz > 1000.0) emptyAbove = topHz

        val topSlope = if (sampleRate > HI_RES_ABOVE_HZ) slopeAboveSourceLimit(s, binHz, nyquist) else null
        val rising = topSlope != null && topSlope >= RISING_DB_PER_KHZ
        val shape = when {
            cutoff != null -> SpectrumShape.ABRUPT_CUTOFF
            // Noise that climbs toward Nyquist is noise shaping (as in PCM made from DSD), not music.
            gap <= FULL_BAND_GAP_DB && rising -> SpectrumShape.UNCLEAR
            gap <= FULL_BAND_GAP_DB -> SpectrumShape.FULL_BAND
            gap >= EMPTY_TOP_GAP_DB && emptyAbove != null -> SpectrumShape.GRADUAL_ROLLOFF
            else -> SpectrumShape.UNCLEAR
        }
        val hasEmptyTop = shape == SpectrumShape.ABRUPT_CUTOFF || shape == SpectrumShape.GRADUAL_ROLLOFF
        return Detection(
            reference, dynamic, gap,
            if (cutoff != null) bestDrop else 0.0,
            shape, cutoff, emptyAbove.takeIf { hasEmptyTop },
            topSlope,
        )
    }

    private fun slopeAboveSourceLimit(s: FloatArray, binHz: Double, nyquist: Double): Double? {
        val from = (RISING_FROM_HZ / binHz).roundToInt()
        val to = minOf(s.size - 1, (nyquist * 0.99 / binHz).toInt())
        if ((to - from) * binHz < RISING_MIN_SPAN_HZ) return null
        var sumX = 0.0
        var sumY = 0.0
        var sumXY = 0.0
        var sumXX = 0.0
        val n = to - from + 1
        for (k in from..to) {
            val x = k * binHz / 1000.0
            sumX += x
            sumY += s[k]
            sumXY += x * s[k]
            sumXX += x * x
        }
        return (n * sumXY - sumX * sumY) / (n * sumXX - sumX * sumX)
    }

    private fun smooth(values: FloatArray, radius: Int): FloatArray {
        val out = FloatArray(values.size)
        for (i in values.indices) {
            val lo = max(0, i - radius)
            val hi = minOf(values.size - 1, i + radius)
            var sum = 0.0f
            for (j in lo..hi) sum += values[j]
            out[i] = sum / (hi - lo + 1)
        }
        return out
    }

    private fun median(values: FloatArray): Float {
        val sorted = values.copyOf()
        sorted.sort()
        return sorted[sorted.size / 2]
    }

    private fun fmt(value: Double): String = String.format(Locale.US, "%.1f", value)
}
