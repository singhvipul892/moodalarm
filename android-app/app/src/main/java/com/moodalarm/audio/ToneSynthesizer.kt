package com.moodalarm.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.moodalarm.data.model.Mood
import kotlin.math.*

private const val SAMPLE_RATE = 44100

// ─── Wave types ───────────────────────────────────────────────────────────────
private enum class WaveType { SINE, TRIANGLE, SQUARE }

// ─── Per-note spec for sequenced moods ───────────────────────────────────────
private data class NoteSpec(
    val freqHz: Double,
    val wave: WaveType,
    val durationSamples: Int,
    val gainPeak: Float,
    val fadeInSamples: Int,
    val fadeOutSamples: Int,
    val gapSamples: Int        // silence after this note
)

private fun seconds(s: Double) = (s * SAMPLE_RATE).toInt()

// ─── Mood note tables ─────────────────────────────────────────────────────────
private val CALM_NOTES = listOf(
    NoteSpec(432.0, WaveType.SINE, seconds(1.2), 0.5f, seconds(0.4), seconds(0.5), seconds(0.4)),
    NoteSpec(360.0, WaveType.SINE, seconds(1.0), 0.4f, seconds(0.3), seconds(0.4), seconds(0.4)),
    NoteSpec(396.0, WaveType.SINE, seconds(1.4), 0.45f, seconds(0.4), seconds(0.6), seconds(0.4))
)
private val GENTLE_NOTES = listOf(
    NoteSpec(523.0, WaveType.TRIANGLE, seconds(0.6), 0.4f, seconds(0.05), seconds(0.45), seconds(0.5)),
    NoteSpec(659.0, WaveType.TRIANGLE, seconds(0.6), 0.35f, seconds(0.05), seconds(0.45), seconds(0.5)),
    NoteSpec(784.0, WaveType.TRIANGLE, seconds(0.8), 0.3f, seconds(0.05), seconds(0.6), seconds(0.5))
)
private val ENERGETIC_NOTES = listOf(
    NoteSpec(880.0, WaveType.SQUARE, seconds(0.12), 0.35f, seconds(0.01), seconds(0.06), seconds(0.25)),
    NoteSpec(1100.0, WaveType.SQUARE, seconds(0.12), 0.35f, seconds(0.01), seconds(0.06), seconds(0.25)),
    NoteSpec(880.0, WaveType.SQUARE, seconds(0.12), 0.35f, seconds(0.01), seconds(0.06), seconds(0.25)),
    NoteSpec(1320.0, WaveType.SQUARE, seconds(0.25), 0.4f, seconds(0.01), seconds(0.15), seconds(0.25))
)
private val ALERT_NOTES = listOf(
    NoteSpec(1000.0, WaveType.SINE, seconds(0.2), 0.6f, seconds(0.01), seconds(0.05), seconds(0.2)),
    NoteSpec(1000.0, WaveType.SINE, seconds(0.2), 0.6f, seconds(0.01), seconds(0.05), seconds(0.2)),
    NoteSpec(1000.0, WaveType.SINE, seconds(0.2), 0.6f, seconds(0.01), seconds(0.05), seconds(0.2))
)

// ─── Mutable synthesis state (one per playback instance) ─────────────────────
class SynthState {
    // For sequenced moods (Calm, Gentle, Energetic, Alert)
    var noteIndex: Int = 0
    var sampleInNote: Int = 0
    var inGap: Boolean = false
    var gapSamplesLeft: Int = 0
    var phase: Double = 0.0   // continuous phase accumulator

    // For Nature chirps
    var chirpIndex: Int = 0        // 0,1,2 within a burst
    var sampleInChirp: Int = 0
    var intervalSamplesLeft: Int = 0
    var inInterval: Boolean = false
    var chirpPhase: Double = 0.0
    var chirpStartFreq: Double = 900.0
    var chirpEndFreq: Double = 1200.0
    private val rng = java.util.Random(42L)
    fun nextChirpFreqs() {
        chirpStartFreq = 900.0 + rng.nextDouble() * 400.0
        chirpEndFreq = chirpStartFreq + 200.0 + rng.nextDouble() * 300.0
    }

    // For Meditation bowl
    var bowlSample: Int = 0
    var bowlIntervalLeft: Int = 0
    var inBowlInterval: Boolean = false
    val bowlPhases = doubleArrayOf(0.0, 0.0, 0.0)
    val bowlFreqs = doubleArrayOf(210.0, 420.0, 630.0)
    val bowlAmps = floatArrayOf(0.5f, 0.3f, 0.15f)
    val bowlDecayRate = 1.97   // -ln(0.001/0.5) / 3.5 ≈ 1.97
    val bowlDurationSamples = seconds(3.6)
    val bowlIntervalSamples = seconds(4.0)
}

// ─── Sample generators ────────────────────────────────────────────────────────
private fun sineAt(phase: Double, amp: Float): Short =
    (sin(2.0 * PI * phase) * amp * 32767.0).toInt().coerceIn(-32768, 32767).toShort()

private fun triangleAt(phase: Double, amp: Float): Short {
    val p = phase % 1.0
    val v = if (p < 0.5) 4.0 * p - 1.0 else 3.0 - 4.0 * p
    return (v * amp * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
}

private fun squareAt(phase: Double, amp: Float): Short {
    val v = if (sin(2.0 * PI * phase) >= 0.0) amp else -amp
    return (v * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
}

private fun envelope(s: Int, total: Int, fadeIn: Int, fadeOut: Int, peak: Float): Float {
    return when {
        s < fadeIn -> (s.toFloat() / fadeIn) * peak
        s > total - fadeOut -> ((total - s).toFloat() / fadeOut.coerceAtLeast(1)) * peak
        else -> peak
    }.coerceIn(0f, 1f)
}

// ─── Main generator ───────────────────────────────────────────────────────────
object ToneSynthesizer {

    fun createAudioTrack(volumeFraction: Float): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    /** Fill [buf] with [count] PCM samples for [mood] at master [volume] (0..1). */
    fun fillBuffer(buf: ShortArray, count: Int, mood: Mood, volume: Float, state: SynthState) {
        when (mood) {
            Mood.CALM        -> fillSequenced(buf, count, CALM_NOTES, volume, state)
            Mood.GENTLE      -> fillSequenced(buf, count, GENTLE_NOTES, volume, state)
            Mood.ENERGETIC   -> fillSequenced(buf, count, ENERGETIC_NOTES, volume, state)
            Mood.ALERT       -> fillSequenced(buf, count, ALERT_NOTES, volume, state)
            Mood.NATURE      -> fillNature(buf, count, volume, state)
            Mood.MEDITATION  -> fillMeditation(buf, count, volume, state)
        }
    }

    // ─── Sequenced (Calm / Gentle / Energetic / Alert) ────────────────────────
    private fun fillSequenced(
        buf: ShortArray, count: Int, notes: List<NoteSpec>, volume: Float, s: SynthState
    ) {
        var i = 0
        while (i < count) {
            if (s.inGap) {
                buf[i++] = 0
                s.gapSamplesLeft--
                if (s.gapSamplesLeft <= 0) {
                    s.inGap = false
                    s.noteIndex = (s.noteIndex + 1) % notes.size
                    s.sampleInNote = 0
                    s.phase = 0.0
                }
            } else {
                val note = notes[s.noteIndex]
                val env = envelope(s.sampleInNote, note.durationSamples, note.fadeInSamples, note.fadeOutSamples, note.gainPeak) * volume
                val sample = when (note.wave) {
                    WaveType.SINE     -> sineAt(s.phase, env)
                    WaveType.TRIANGLE -> triangleAt(s.phase, env)
                    WaveType.SQUARE   -> squareAt(s.phase, env)
                }
                buf[i++] = sample
                s.phase += note.freqHz / SAMPLE_RATE
                s.sampleInNote++
                if (s.sampleInNote >= note.durationSamples) {
                    s.inGap = true
                    s.gapSamplesLeft = note.gapSamples
                }
            }
        }
    }

    // ─── Nature chirps ────────────────────────────────────────────────────────
    private val CHIRP_DUR = seconds(0.14)
    private val CHIRP_ATTAK = seconds(0.03)
    private val CHIRP_OFFSET = seconds(0.18)
    private val BURST_INTERVAL = seconds(1.2)

    private fun fillNature(buf: ShortArray, count: Int, volume: Float, s: SynthState) {
        if (s.chirpStartFreq == 900.0 && s.chirpEndFreq == 1200.0 && s.sampleInChirp == 0) {
            s.nextChirpFreqs()
        }
        var i = 0
        while (i < count) {
            if (s.inInterval) {
                buf[i++] = 0
                s.intervalSamplesLeft--
                if (s.intervalSamplesLeft <= 0) {
                    s.inInterval = false
                    s.chirpIndex = 0
                    s.sampleInChirp = 0
                    s.chirpPhase = 0.0
                    s.nextChirpFreqs()
                }
            } else {
                val offsetSamples = s.chirpIndex * CHIRP_OFFSET
                val posInBurst = s.chirpIndex * CHIRP_OFFSET + s.sampleInChirp
                if (s.sampleInChirp < CHIRP_DUR) {
                    // active chirp sample
                    val t = s.sampleInChirp.toDouble() / CHIRP_DUR
                    val instFreq = s.chirpStartFreq + (s.chirpEndFreq - s.chirpStartFreq) * t
                    s.chirpPhase += instFreq / SAMPLE_RATE
                    val env = when {
                        s.sampleInChirp < CHIRP_ATTAK -> (s.sampleInChirp.toFloat() / CHIRP_ATTAK) * 0.4f * volume
                        s.sampleInChirp > CHIRP_DUR - CHIRP_ATTAK -> ((CHIRP_DUR - s.sampleInChirp).toFloat() / CHIRP_ATTAK.coerceAtLeast(1)) * 0.4f * volume
                        else -> 0.4f * volume
                    }
                    buf[i++] = sineAt(s.chirpPhase, env)
                    s.sampleInChirp++
                } else {
                    // gap between chirps within burst
                    buf[i++] = 0
                    s.sampleInChirp++
                    if (s.sampleInChirp >= CHIRP_OFFSET) {
                        s.chirpIndex++
                        s.sampleInChirp = 0
                        s.chirpPhase = 0.0
                        if (s.chirpIndex >= 3) {
                            s.inInterval = true
                            s.intervalSamplesLeft = BURST_INTERVAL
                        }
                    }
                }
            }
        }
    }

    // ─── Meditation singing bowl ───────────────────────────────────────────────
    private fun fillMeditation(buf: ShortArray, count: Int, volume: Float, s: SynthState) {
        var i = 0
        while (i < count) {
            if (s.inBowlInterval) {
                buf[i++] = 0
                s.bowlIntervalLeft--
                if (s.bowlIntervalLeft <= 0) {
                    s.inBowlInterval = false
                    s.bowlSample = 0
                    s.bowlPhases.fill(0.0)
                }
            } else {
                val t = s.bowlSample.toDouble() / SAMPLE_RATE
                var sample = 0.0
                for (h in 0..2) {
                    val decay = s.bowlAmps[h] * exp(-s.bowlDecayRate * t).toFloat()
                    val attackEnv = if (s.bowlSample < seconds(0.05))
                        s.bowlSample.toFloat() / seconds(0.05) else 1f
                    val amp = decay * attackEnv * volume
                    s.bowlPhases[h] += s.bowlFreqs[h] / SAMPLE_RATE
                    sample += sin(2.0 * PI * s.bowlPhases[h]) * amp
                }
                buf[i++] = sample.times(32767.0).toInt().coerceIn(-32768, 32767).toShort()
                s.bowlSample++
                if (s.bowlSample >= s.bowlDurationSamples) {
                    s.inBowlInterval = true
                    s.bowlIntervalLeft = s.bowlIntervalSamples
                }
            }
        }
    }
}
