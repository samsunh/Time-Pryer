package com.example.alarm

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.math.PI

object AdhanSynthesizer {
    private const val SAMPLE_RATE = 22050 // Optimized sample rate for faster processing
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    // Scale notes in Maqam Hijaz (frequencies in Hz)
    private const val D4 = 293.66
    private const val Eb4 = 311.13
    private const val Fs4 = 369.99
    private const val G4 = 392.00
    private const val A4 = 440.00
    private const val Bb4 = 466.16
    private const val C5 = 523.25
    private const val D5 = 587.33

    class Note(
        val startFreq: Double,
        val endFreq: Double,
        val durationMs: Int,
        val hasVibrato: Boolean = false,
        val vibratoFreq: Double = 5.2,
        val vibratoDepth: Double = 0.012
    )

    fun play(scope: CoroutineScope, onFinished: () -> Unit = {}) {
        stop()

        playJob = scope.launch(Dispatchers.Default) {
            val notes = listOf(
                Note(D4, D4, 1200, hasVibrato = true),
                Note(D4, Fs4, 600), // Elegant slides
                Note(Fs4, Fs4, 1400, hasVibrato = true),
                Note(Fs4, G4, 400),
                Note(G4, A4, 800),
                Note(A4, A4, 2000, hasVibrato = true, vibratoDepth = 0.014), // Spiritual peak
                Note(A4, G4, 600),
                Note(G4, Fs4, 800),
                Note(Fs4, Eb4, 1000, hasVibrato = true),
                Note(Eb4, D4, 800),
                Note(D4, D4, 2200, hasVibrato = true) // Beautiful fade resolving back to the root
            )

            // Total samples we will generate
            var totalSamples = 0
            val noteSampleCounts = IntArray(notes.size)
            for (i in notes.indices) {
                val samples = (SAMPLE_RATE * (notes[i].durationMs / 1000.0)).toInt()
                noteSampleCounts[i] = samples
                totalSamples += samples
            }

            // Create float block for synthesis
            val buffer = FloatArray(totalSamples)
            var currentSampleIndex = 0
            var phase = 0.0

            for (i in notes.indices) {
                val note = notes[i]
                val noteSamples = noteSampleCounts[i]

                for (s in 0 until noteSamples) {
                    val progress = s.toDouble() / noteSamples
                    var freq = note.startFreq + (note.endFreq - note.startFreq) * progress

                    // Apply vocal-style vibrato
                    if (note.hasVibrato) {
                        val t = currentSampleIndex.toDouble() / SAMPLE_RATE
                        val vibrato = sin(2.0 * PI * note.vibratoFreq * t) * note.vibratoDepth
                        freq *= (1.0 + vibrato)
                    }

                    // Increment phase step
                    phase += (2.0 * PI * freq) / SAMPLE_RATE
                    if (phase > 2.0 * PI) phase -= 2.0 * PI

                    // Wave blending: Primary sine + 2nd harmonic throat resonance + 3rd harmonic reed warmness
                    val sineVal = sin(phase)
                    val secondHarmonic = sin(phase * 2.0) * 0.18
                    val thirdHarmonic = sin(phase * 3.0) * 0.06
                    val baseWave = sineVal + secondHarmonic + thirdHarmonic

                    // Amplitude envelope for notes transition (Attack/Release per note)
                    val attackSamples = (SAMPLE_RATE * 0.10).toInt() // 100ms
                    val decaySamples = (SAMPLE_RATE * 0.15).toInt()  // 150ms
                    var envelope = 1.0

                    // First note intro fade, otherwise soft transitions
                    if (s < attackSamples && i == 0) {
                        envelope = s.toDouble() / attackSamples
                    } else if (s < attackSamples * 0.5) {
                        envelope = 0.75 + 0.25 * (s.toDouble() / (attackSamples * 0.5))
                    }

                    // Last note outro fade
                    if (i == notes.lastIndex && (noteSamples - s) < (SAMPLE_RATE * 1.2)) {
                        envelope = (noteSamples - s).toDouble() / (SAMPLE_RATE * 1.2)
                    } else if ((noteSamples - s) < decaySamples) {
                        val p = (noteSamples - s).toDouble() / decaySamples
                        envelope = 0.82 + 0.18 * p
                    }

                    buffer[currentSampleIndex] = (baseWave * envelope).toFloat()
                    currentSampleIndex++
                }
            }

            // Apply Grand Mosque Digital Reverb / Echo simulation
            val reverbBuffer = FloatArray(totalSamples)
            val delaySamples = (SAMPLE_RATE * 0.30).toInt() // 300ms delay echo
            val decay = 0.42f // beautiful dampening ratio

            for (s in 0 until totalSamples) {
                var echo = buffer[s]
                if (s >= delaySamples) {
                    echo += reverbBuffer[s - delaySamples] * decay
                }
                reverbBuffer[s] = echo
            }

            // Convert and normalize to 16-bit PCM shorts
            val pcmData = ShortArray(totalSamples)
            var maxVal = 0.0f
            for (valItem in reverbBuffer) {
                val absVal = kotlin.math.abs(valItem)
                if (absVal > maxVal) maxVal = absVal
            }
            if (maxVal == 0.0f) maxVal = 1.0f

            for (s in 0 until totalSamples) {
                val scaled = (reverbBuffer[s] / maxVal) * 31500f
                pcmData[s] = scaled.toInt().coerceIn(-32768, 32767).toShort()
            }

            val minBufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            try {
                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBufferSize, pcmData.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack?.let { track ->
                    track.write(pcmData, 0, pcmData.size)
                    track.play()

                    // Loop check safely
                    val durationMs = (totalSamples.toDouble() / SAMPLE_RATE * 1000).toLong()
                    val startTime = System.currentTimeMillis()
                    while (track.playState == AudioTrack.PLAYSTATE_PLAYING && (System.currentTimeMillis() - startTime) < durationMs + 400) {
                        delay(100)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                onFinished()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        try {
            audioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.stop()
                }
                it.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        audioTrack = null
    }
}
