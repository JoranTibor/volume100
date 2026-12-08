// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * A steady, soft 440 Hz tone on the media stream, so every test uses the same sound and you can
 * hear each 1% step without depending on music that gets louder or softer by itself.
 * Nothing is recorded or saved; the tone is generated in memory.
 */
class TestTone {

    private var track: AudioTrack? = null

    val isPlaying: Boolean get() = track != null

    fun start() {
        if (track != null) return
        val rate = 44_100
        // Exactly 440 cycles in one second, so the loop point has no click.
        val samples = ShortArray(rate) { i ->
            (sin(2 * PI * 440 * i / rate) * Short.MAX_VALUE * AMPLITUDE).toInt().toShort()
        }
        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also {
                it.write(samples, 0, samples.size)
                it.setLoopPoints(0, samples.size, -1)
                it.play()
            }
    }

    fun stop() {
        track?.run { runCatching { stop(); release() } }
        track = null
    }

    private companion object {
        /** About -12 dB below full scale: clearly audible, never harsh at 100%. */
        const val AMPLITUDE = 0.25
    }
}
