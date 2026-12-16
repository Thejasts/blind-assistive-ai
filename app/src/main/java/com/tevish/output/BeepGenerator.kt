package com.tevish.output

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.tevish.distance.DistanceBucket
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates proximity beep sounds for distance feedback.
 *
 * Beep rate encodes distance:
 *   MID       → slow beep (~every 1s)
 *   NEAR      → medium beep (~every 0.5s)
 *   IMMEDIATE → fast beep (~every 0.2s)
 *
 * Beeps are short (50-100ms) and moderate volume.
 * Must NOT mask ambient sounds (critical for blind users' safety).
 */
class BeepGenerator {

    companion object {
        private const val TAG = "BeepGenerator"
        private const val SAMPLE_RATE = 44100
        private const val BEEP_FREQUENCY_HZ = 880f // A5 note
        private const val URGENT_FREQUENCY_HZ = 1320f // E6 note (more attention-grabbing)

        // Beep durations in ms
        private const val SHORT_BEEP_MS = 50
        private const val MEDIUM_BEEP_MS = 80

        // Volume (0.0 to 1.0) — moderate to preserve ambient hearing
        private const val NORMAL_VOLUME = 0.3f
        private const val URGENT_VOLUME = 0.5f
    }

    private var audioTrack: AudioTrack? = null

    init {
        try {
            val bufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            Log.i(TAG, "BeepGenerator initialized")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize BeepGenerator: ${e.message}")
        }
    }

    /**
     * Play a proximity beep based on distance.
     *
     * @param bucket Distance bucket determining beep characteristics
     * @param isUrgent Whether this is an urgent alert (vehicle approaching, etc.)
     */
    fun playBeep(bucket: DistanceBucket, isUrgent: Boolean = false) {
        val frequency = if (isUrgent) URGENT_FREQUENCY_HZ else BEEP_FREQUENCY_HZ
        val durationMs = if (bucket == DistanceBucket.IMMEDIATE) SHORT_BEEP_MS else MEDIUM_BEEP_MS
        val volume = if (isUrgent) URGENT_VOLUME else NORMAL_VOLUME

        try {
            playTone(frequency, durationMs, volume)
        } catch (e: Exception) {
            Log.e(TAG, "Beep playback error: ${e.message}")
        }
    }

    /**
     * Spatial audio beep for directional guidance (Object Finder).
     * @param pan -1.0f (full left) to 1.0f (full right), 0.0f (center)
     */
    fun playSpatialBeep(pan: Float, bucket: DistanceBucket = DistanceBucket.NEAR, isUrgent: Boolean = false) {
        val frequency = if (isUrgent) URGENT_FREQUENCY_HZ else BEEP_FREQUENCY_HZ
        val durationMs = if (bucket == DistanceBucket.IMMEDIATE) SHORT_BEEP_MS else MEDIUM_BEEP_MS
        val volume = if (isUrgent) URGENT_VOLUME else NORMAL_VOLUME

        try {
            playStereoTone(frequency, durationMs, pan, volume)
        } catch (e: Exception) {
            Log.e(TAG, "Spatial beep error: ${e.message}")
        }
    }

    fun playLeftBeep(bucket: DistanceBucket = DistanceBucket.NEAR) = playSpatialBeep(-1.0f, bucket)

    fun playRightBeep(bucket: DistanceBucket = DistanceBucket.NEAR) = playSpatialBeep(1.0f, bucket)

    /**
     * Confirmation tone when target object is aligned directly ahead.
     */
    fun playConfirmationTone() {
        try {
            playStereoTone(1046.5f, 90, 0.0f, 0.45f) // C6 clean chime
        } catch (e: Exception) {
            Log.e(TAG, "Confirmation tone error: ${e.message}")
        }
    }

    /**
     * Generate and play a mono sine wave tone.
     */
    private fun playTone(frequencyHz: Float, durationMs: Int, volume: Float) {
        val numSamples = (SAMPLE_RATE * durationMs / 1000)
        val samples = ShortArray(numSamples)

        // Generate sine wave with fade-in/fade-out to avoid clicks
        val fadeLength = (numSamples * 0.1).toInt().coerceAtLeast(1)

        for (i in 0 until numSamples) {
            val angle = 2.0 * PI * frequencyHz * i / SAMPLE_RATE
            var sample = sin(angle) * volume

            // Apply fade envelope
            if (i < fadeLength) {
                sample *= i.toDouble() / fadeLength
            } else if (i > numSamples - fadeLength) {
                sample *= (numSamples - i).toDouble() / fadeLength
            }

            samples[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }

        // Write and play
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()

            // Release after playback completes
            Thread {
                Thread.sleep(durationMs.toLong() + 50)
                track.stop()
                track.release()
            }.start()
        } catch (e: Exception) {
            Log.e(TAG, "Tone playback error: ${e.message}")
        }
    }

    /**
     * Generate and play a stereo sine wave tone panned between left and right ears.
     */
    private fun playStereoTone(frequencyHz: Float, durationMs: Int, pan: Float, volume: Float) {
        val numFrames = (SAMPLE_RATE * durationMs / 1000)
        val numSamples = numFrames * 2 // Interleaved stereo [L, R, L, R, ...]
        val samples = ShortArray(numSamples)

        val fadeLength = (numFrames * 0.1).toInt().coerceAtLeast(1)
        val leftGain = ((1f - pan) / 2f).coerceIn(0f, 1f)
        val rightGain = ((1f + pan) / 2f).coerceIn(0f, 1f)

        for (i in 0 until numFrames) {
            val angle = 2.0 * PI * frequencyHz * i / SAMPLE_RATE
            var sample = sin(angle) * volume

            if (i < fadeLength) {
                sample *= i.toDouble() / fadeLength
            } else if (i > numFrames - fadeLength) {
                sample *= (numFrames - i).toDouble() / fadeLength
            }

            val lSample = (sample * leftGain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val rSample = (sample * rightGain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            samples[i * 2] = lSample.toShort()
            samples[i * 2 + 1] = rSample.toShort()
        }

        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()

            Thread {
                Thread.sleep(durationMs.toLong() + 50)
                track.stop()
                track.release()
            }.start()
        } catch (e: Exception) {
            Log.e(TAG, "Stereo playback error: ${e.message}")
        }
    }

    /**
     * Release audio resources.
     */
    fun release() {
        audioTrack?.release()
        audioTrack = null
    }
}
