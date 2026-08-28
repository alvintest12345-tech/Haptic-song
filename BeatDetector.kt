package com.example.basshaptics

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class BeatResult(val triggered: Boolean, val intensity: Float)

/**
 * Feed it consecutive PCM16 mono frames of FRAME_SIZE samples (call [process]).
 * It isolates bass-band energy (~20-160 Hz) via FFT, keeps a short rolling
 * history of that energy, and fires a "beat" when the current frame's energy
 * spikes above an adaptive threshold derived from the recent average and
 * variance (variance-based sensitivity, similar in spirit to Frederic Patin's
 * classic beat-detection approach). A debounce window prevents one bass hit
 * from firing multiple vibrations.
 */
class BeatDetector(
    private val sampleRate: Int,
    var sensitivity: Float = 0.5f, // 0..1, from UI slider. Higher = more sensitive.
) {
    companion object {
        const val FRAME_SIZE = 2048 // power of 2; ~46ms at 44100Hz
        private const val HISTORY_SIZE = 43 // ~1 second of history at ~46ms/frame
        private const val MIN_TRIGGER_INTERVAL_MS = 150L
    }

    private val window = DoubleArray(FRAME_SIZE) { i ->
        0.5 - 0.5 * cos(2 * Math.PI * i / (FRAME_SIZE - 1)) // Hann window
    }
    private val energyHistory = ArrayDeque<Double>()
    private var lastTriggerTime = 0L

    // Bass band ~20-160 Hz -> bin indices at this sample rate/frame size
    private val binHz = sampleRate.toDouble() / FRAME_SIZE
    private val lowBin = max(1, (20.0 / binHz).toInt())
    private val highBin = max(lowBin + 1, (160.0 / binHz).toInt())

    /** samples: FRAME_SIZE 16-bit PCM samples (mono). */
    fun process(samples: ShortArray, nowMs: Long): BeatResult {
        val real = DoubleArray(FRAME_SIZE)
        val imag = DoubleArray(FRAME_SIZE)
        for (i in 0 until FRAME_SIZE) {
            real[i] = (samples[i] / 32768.0) * window[i]
        }
        FFT.transform(real, imag)

        var bassEnergy = 0.0
        for (k in lowBin..highBin) {
            val mag = sqrt(real[k] * real[k] + imag[k] * imag[k])
            bassEnergy += mag * mag
        }
        bassEnergy /= (highBin - lowBin + 1)

        val avg = if (energyHistory.isEmpty()) bassEnergy else energyHistory.average()
        val variance = if (energyHistory.size < 2) 0.0 else {
            val m = energyHistory.average()
            energyHistory.sumOf { (it - m) * (it - m) } / energyHistory.size
        }

        energyHistory.addLast(bassEnergy)
        if (energyHistory.size > HISTORY_SIZE) energyHistory.removeFirst()

        // Base multiplier from Patin-style variance sensitivity curve, then
        // shifted by the user's sensitivity slider (0..1 -> lower threshold
        // as sensitivity increases).
        val varianceFactor = (-0.0025714 * variance + 1.5142857).coerceIn(1.05, 3.0)
        val sensitivityAdjust = 1.0 - (sensitivity * 0.5) // slider 1.0 -> up to -0.5 off threshold
        val threshold = (varianceFactor * sensitivityAdjust).coerceIn(1.02, 3.0)

        val isSilence = avg < 1e-6
        val spike = !isSilence && bassEnergy > avg * threshold
        val cooledDown = nowMs - lastTriggerTime > MIN_TRIGGER_INTERVAL_MS

        return if (spike && cooledDown) {
            lastTriggerTime = nowMs
            val ratio = if (avg > 0) (bassEnergy / (avg * threshold)) else 1.0
            val intensity = min(1.0, max(0.15, ratio - 1.0 + 0.3)).toFloat()
            BeatResult(true, intensity)
        } else {
            BeatResult(false, 0f)
        }
    }
}
