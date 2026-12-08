// SPDX-License-Identifier: GPL-3.0-or-later
//
// Idea credit: granular-volume by Rzuss (GPL-3.0) reads the real curve with
// AudioManager.getStreamVolumeDb. See NOTICE.md.

package app.volume100.audio

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import app.volume100.core.VolumeCurve

/** Reads the loudness curve of the media stream for the current output (speaker, headphones...). */
class DeviceCurveReader(private val audioManager: AudioManager) {

    data class Result(
        val curve: VolumeCurve,
        val fromDevice: Boolean,
        val deviceType: Int,
        val rawDb: List<Float>,
    )

    fun read(stream: Int = AudioManager.STREAM_MUSIC): Result {
        val max = audioManager.getStreamMaxVolume(stream)
        val deviceType = currentOutputType()
        val raw = (0..max).map { i ->
            runCatching { audioManager.getStreamVolumeDb(stream, i, deviceType) }.getOrDefault(Float.NaN)
        }
        val fromDevice = VolumeCurve.fromAbsoluteDb(raw)
        return Result(fromDevice ?: VolumeCurve.synthetic(max), fromDevice != null, deviceType, raw)
    }

    companion object {
        /** Readable name for an AudioDeviceInfo type, for the device check. */
        fun typeName(type: Int): String = when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece"
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "wired headphones"
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB-C audio"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth (A2DP)"
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE Audio"
            else -> "other"
        } + " ($type)"
    }

    private fun currentOutputType(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
            audioManager.getAudioDevicesForAttributes(attrs).firstOrNull()?.let { return it.type }
        }
        return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    }
}
