package com.example

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.sin
import kotlin.math.PI

object PlayfulSoundSynthesizer {
    private const val SAMPLE_RATE = 22050

    fun playRetroBeep() {
        playTone(600f, 1200f, 150, "sine")
    }

    fun playLaser() {
        playTone(1500f, 300f, 300, "sawtooth")
    }

    fun playCoin() {
        Thread {
            playToneSync(987.77f, 987.77f, 80, "sine")
            try { Thread.sleep(50) } catch (e: Exception) {}
            playToneSync(1318.51f, 1318.51f, 150, "sine")
        }.start()
    }

    fun playPowerUp() {
        Thread {
            val notes = listOf(261.63f, 329.63f, 392.00f, 523.25f, 659.25f)
            for (note in notes) {
                playToneSync(note, note, 90, "sine")
            }
        }.start()
    }

    fun playFail() {
        playTone(350f, 120f, 400, "triangle")
    }

    fun playExplosion() {
        playTone(300f, 60f, 500, "noise")
    }

    fun playBeat1() {
        playTone(80f, 150f, 120, "square")
    }

    fun playHiHat() {
        playTone(4000f, 8000f, 50, "noise")
    }

    private fun playTone(frequencyStart: Float, frequencyEnd: Float, durationMs: Int, type: String) {
        Thread {
            playToneSync(frequencyStart, frequencyEnd, durationMs, type)
        }.start()
    }

    private fun playToneSync(frequencyStart: Float, frequencyEnd: Float, durationMs: Int, type: String) {
        val numSamples = (SAMPLE_RATE * (durationMs / 1000f)).toInt()
        val sample = ByteArray(numSamples)
        
        for (i in 0 until numSamples) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = i.toFloat() / numSamples
            val currentFreq = frequencyStart + (frequencyEnd - frequencyStart) * progress
            val angle = 2.0 * PI * currentFreq * t
            
            val value = when (type) {
                "sine" -> sin(angle)
                "square" -> if (sin(angle) >= 0) 1.0 else -1.0
                "triangle" -> {
                    val x = (angle / (2 * PI)) % 1.0
                    if (x < 0.5) 4.0 * x - 1.0 else 3.0 - 4.0 * x
                }
                "sawtooth" -> 2.0 * ((angle / (2 * PI)) % 1.0) - 1.0
                "noise" -> Math.random() * 2.0 - 1.0
                else -> sin(angle)
            }
            
            // Convert to 8-bit PCM byte (-128 to 127)
            sample[i] = (value * 127).toInt().toByte()
        }

        try {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_8BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(numSamples)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(sample, 0, numSamples)
            audioTrack.play()
            Thread.sleep(durationMs.toLong() + 30)
            audioTrack.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
