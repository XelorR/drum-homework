package app.drumhomework.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Synthesized sounds: no sample files. */
object Sounds {
    /** Short, low, woody "thock" used for every stroke. ~50 ms, truncated further when strokes are dense. */
    fun thock(sr: Int): FloatArray {
        val n = (sr * 0.05).toInt()
        val out = FloatArray(n)
        val rnd = Random(7)
        var ph = 0.0
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val f = 170.0 + 380.0 * exp(-t * 70.0)          // pitch drop -> "thock"
            ph += 2 * PI * f / sr
            val body = sin(ph) * exp(-t * 75.0)
            val partial = 0.3 * sin(ph * 2.71) * exp(-t * 140.0) // woodblock-ish overtone
            val noise = rnd.nextDouble() * 2 - 1
            lp += (noise - lp) * 0.35
            val click = lp * exp(-t * 600.0)                 // stick contact
            val attack = min(1.0, i / (sr * 0.0008))
            out[i] = ((0.85 * body + partial + 0.5 * click) * attack).toFloat()
        }
        return normalize(out, 0.9f)
    }

    /** Quiet high tick for the beat pulse. */
    fun tick(sr: Int, freq: Double, seconds: Double): FloatArray {
        val n = (sr * seconds).toInt()
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val env = exp(-t * 180.0) * min(1.0, i / (sr * 0.0005))
            out[i] = ((sin(2 * PI * freq * t) + 0.25 * sin(4 * PI * freq * t)) * env).toFloat()
        }
        return normalize(out, 0.9f)
    }

    private fun normalize(a: FloatArray, peak: Float): FloatArray {
        var m = 0f
        for (v in a) m = maxOf(m, abs(v))
        if (m > 0f) for (i in a.indices) a[i] = a[i] / m * peak
        return a
    }
}
