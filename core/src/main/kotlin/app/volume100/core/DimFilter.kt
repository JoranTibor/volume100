// SPDX-License-Identifier: GPL-3.0-or-later
//
// Screen dimmer maths. The idea of dimming below the minimum brightness with a see-through
// overlay comes from Red Moon (GPL-3.0-or-later, https://github.com/LibreShift/red-moon), itself
// based on Shades (MIT). This file is our own code. See NOTICE.md.

package app.volume100.core

import kotlin.math.roundToInt

/**
 * One overlay layer: Android draws it over the screen with window alpha [alpha] and colour
 * [red]/[green]/[blue]. Pixel on screen = original * (1 - alpha) + colour * alpha.
 */
data class DimLayer(val alpha: Float, val red: Int, val green: Int, val blue: Int) {
    val argb: Int get() = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
}

object DimFilter {
    /** Warm "candle light" colour (about 1900 K) used for the blue light filter. */
    const val WARM_RED = 255
    const val WARM_GREEN = 147
    const val WARM_BLUE = 41

    /** At 100% warmth this much of the warm colour is mixed in. More looks orange, not warm. */
    const val MAX_WARM_ALPHA = 0.4f

    /**
     * Combines darkening ([dimPercent] 0..100) and warmth ([warmPercent] 0..100) into one layer,
     * exactly as if a warm layer were drawn first and a black layer on top of it.
     *
     * [maxAlpha] is the most opacity Android allows while touches still go through to the apps
     * underneath (0.8 on Android 12+, see InputManager.getMaximumObscuringOpacityForTouch).
     * When the combination would be darker than that, the darkening is reduced first, so touches
     * keep working and the warmth stays the same.
     */
    fun layer(dimPercent: Int, warmPercent: Int, maxAlpha: Float = 1f): DimLayer {
        val w = warmPercent.coerceIn(0, 100) / 100f * MAX_WARM_ALPHA
        var d = dimPercent.coerceIn(0, 100) / 100f
        val cap = maxAlpha.coerceIn(0f, 1f)
        // Total opacity of warm-then-black: 1 - (1 - w)(1 - d). Lower d until it fits under the cap.
        if (1f - (1f - w) * (1f - d) > cap) {
            d = if (w >= cap) 0f else (1f - (1f - cap) / (1f - w)).coerceIn(0f, 1f)
        }
        val wFit = minOf(w, cap)
        val alpha = 1f - (1f - wFit) * (1f - d)
        if (alpha <= 0f) return DimLayer(0f, 0, 0, 0)
        // Colour that, at this alpha, gives the same result as both layers: warm * w * (1 - d) / alpha.
        val k = wFit * (1f - d) / alpha
        return DimLayer(alpha, (WARM_RED * k).roundToInt(), (WARM_GREEN * k).roundToInt(), (WARM_BLUE * k).roundToInt())
    }

    /** The highest darkening percentage that still fits under [maxAlpha] with no warmth. */
    fun maxDimPercent(maxAlpha: Float): Int = (maxAlpha.coerceIn(0f, 1f) * 100).toInt()
}
