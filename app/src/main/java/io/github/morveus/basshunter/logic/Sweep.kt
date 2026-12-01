package io.github.morveus.basshunter.logic

import kotlin.math.max
import kotlin.math.pow

/**
 * Balayage automatique lent. Plage fine : linéaire en Hz/s (on cherche une
 * résonance au dixième près). Plage complète : logarithmique en octaves par
 * minute, autant de temps par octave en grave qu'en aigu.
 */
object Sweep {
    val FINE_SPEEDS = listOf(0.05, 0.1, 0.2, 0.5, 1.0, 2.0) // Hz/s
    val FULL_SPEEDS = listOf(0.25, 0.5, 1.0, 2.0, 4.0, 8.0) // octaves/min
    const val DEFAULT_FINE_INDEX = 1
    const val DEFAULT_FULL_INDEX = 2

    fun speeds(range: Range) = if (range == Range.FINE) FINE_SPEEDS else FULL_SPEEDS

    fun speedLabel(range: Range, index: Int): String {
        val v = speeds(range)[index.coerceIn(0, speeds(range).lastIndex)]
        val s = v.toString().replace('.', ',').removeSuffix(",0")
        return if (range == Range.FINE) "$s Hz/s" else "$s oct/min"
    }

    /** Fréquence après [dtSeconds] ; renvoie null quand le haut de la plage est atteint. */
    fun advance(f: Double, dtSeconds: Double, range: Range, speedIndex: Int): Double? {
        val speed = speeds(range)[speedIndex.coerceIn(0, speeds(range).lastIndex)]
        val next = when (range) {
            Range.FINE -> max(f, FrequencyScale.FINE_MIN_HZ) + speed * dtSeconds
            Range.FULL -> max(f, 1.0) * 2.0.pow(speed * dtSeconds / 60.0)
        }
        val top = if (range == Range.FINE) FrequencyScale.FINE_MAX_HZ else FrequencyScale.MAX_HZ
        return if (next >= top) null else next
    }
}
