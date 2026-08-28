package com.example.basshaptics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimal iterative in-place radix-2 Cooley-Tukey FFT.
 * `real`/`imag` arrays must have a power-of-2 length. Result is written back
 * into `real`/`imag` in place (frequency domain, not normalized).
 */
object FFT {

    fun transform(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        require(n > 0 && (n and (n - 1)) == 0) { "Size must be a power of 2" }

        // Bit-reversal permutation
        var j = 0
        for (i in 0 until n - 1) {
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
            var m = n shr 1
            while (m in 1..j) {
                j -= m
                m = m shr 1
            }
            j += m
        }

        // Butterfly
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang)
            val wi = sin(ang)
            var i = 0
            while (i < n) {
                var curWr = 1.0
                var curWi = 0.0
                for (k in 0 until len / 2) {
                    val evenIdx = i + k
                    val oddIdx = i + k + len / 2
                    val tr = real[oddIdx] * curWr - imag[oddIdx] * curWi
                    val ti = real[oddIdx] * curWi + imag[oddIdx] * curWr
                    real[oddIdx] = real[evenIdx] - tr
                    imag[oddIdx] = imag[evenIdx] - ti
                    real[evenIdx] += tr
                    imag[evenIdx] += ti
                    val nextWr = curWr * wr - curWi * wi
                    val nextWi = curWr * wi + curWi * wr
                    curWr = nextWr
                    curWi = nextWi
                }
                i += len
            }
            len = len shl 1
        }
    }
}
