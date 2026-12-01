package io.github.morveus.basshunter.logic

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

/**
 * Échelles de la barre de fréquence.
 *
 * Plage complète : 0 à 20 000 Hz en logarithmique, f = 10^(p·log10(20 001)) − 1,
 * donc p = 0 donne 0 Hz et p = 1 donne 20 000 Hz, et 1 à 100 Hz occupent près
 * de la moitié de la barre.
 * Plage fine : 1 à 100 Hz en linéaire, au dixième de hertz.
 */
object FrequencyScale {
    const val MAX_HZ = 20_000.0
    const val FINE_MIN_HZ = 1.0
    const val FINE_MAX_HZ = 100.0
    private val LOG_SPAN = log10(MAX_HZ + 1.0)

    /** Position 0..1 sur la barre complète vers une fréquence. */
    fun fullToHz(p: Double): Double = 10.0.pow(p.coerceIn(0.0, 1.0) * LOG_SPAN) - 1.0

    /** Fréquence vers position 0..1 sur la barre complète. */
    fun hzToFull(f: Double): Double = log10(f.coerceIn(0.0, MAX_HZ) + 1.0) / LOG_SPAN

    fun fineToHz(p: Double): Double = FINE_MIN_HZ + p.coerceIn(0.0, 1.0) * (FINE_MAX_HZ - FINE_MIN_HZ)

    fun hzToFine(f: Double): Double =
        ((f - FINE_MIN_HZ) / (FINE_MAX_HZ - FINE_MIN_HZ)).coerceIn(0.0, 1.0)

    /** Arrondi au dixième de hertz (résolution de l'appli). */
    fun quantize(f: Double): Double = round(f * 10.0) / 10.0

    /**
     * Un pas de réglage. [multiplier] vient de l'accélération (1 = pas de base).
     * Plage fine : 0,1 Hz × multiplicateur, bornée à 1..100 Hz.
     * Plage complète : 1/96 d'octave × multiplicateur, au moins 0,1 Hz × multiplicateur,
     * bornée à 0..20 000 Hz.
     */
    fun step(f: Double, direction: Int, multiplier: Double, range: Range): Double {
        val dir = direction.coerceIn(-1, 1)
        if (dir == 0) return f
        return when (range) {
            Range.FINE -> quantize((f + dir * 0.1 * multiplier).coerceIn(FINE_MIN_HZ, FINE_MAX_HZ))
            Range.FULL -> {
                val relative = f * (2.0.pow(dir * multiplier / 96.0) - 1.0)
                val minimum = 0.1 * multiplier * dir
                val delta = if (abs(relative) < abs(minimum)) minimum else relative
                quantize((f + delta).coerceIn(0.0, MAX_HZ))
            }
        }
    }

    /** « 37,4 », « 440,0 », « 1 250 », « 20 000 » (espace fine insécable). */
    fun format(f: Double): String {
        val q = quantize(f)
        return if (q < 1000.0) {
            val tenths = round(q * 10.0).toLong()
            "${tenths / 10},${tenths % 10}"
        } else {
            val n = round(q).toLong()
            if (n < 1000) n.toString() else "${n / 1000} ${(n % 1000).toString().padStart(3, '0')}"
        }
    }
}

enum class Range { FULL, FINE }
