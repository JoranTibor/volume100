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
        /** Product name Android gives the output ("JBL Flip 5"), empty for the built-in speaker. */
        val deviceName: String = "",
    ) {
        /** Key under which the fine volume of this output is remembered: type + name. */
        val deviceKey: String get() = "$deviceType:$deviceName"
    }

    fun read(stream: Int = AudioManager.STREAM_MUSIC): Result {
        val max = audioManager.getStreamMaxVolume(stream)
        // The built-in speaker's product name is the phone model; no need to show or store it.
        val (deviceType, deviceName) = currentOutput()
        val raw = (0..max).map { i ->
            runCatching { audioManager.getStreamVolumeDb(stream, i, deviceType) }.getOrDefault(Float.NaN)
        }
        val fromDevice = VolumeCurve.fromAbsoluteDb(raw)
        return Result(fromDevice ?: VolumeCurve.synthetic(max), fromDevice != null, deviceType, raw, deviceName)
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

    /**
     * Type and product name of the output media plays on now. Before Android 13 we cannot ask, so we
     * assume the speaker.
     */
    private fun currentOutput(): Pair<Int, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to ""
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        val target = audioManager.getAudioDevicesForAttributes(attrs).firstOrNull()
            ?: return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to ""
        if (target.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return target.type to ""
        // getAudioDevicesForAttributes gives no product name; find the same output in the device list.
        // Bluetooth addresses can be anonymised differently in both lists; then take the same type.
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val name = (outputs.firstOrNull { it.type == target.type && it.address == target.address }
            ?: outputs.firstOrNull { it.type == target.type })
            ?.productName?.toString()?.trim()?.take(40).orEmpty()
        return target.type to name
    }
}
