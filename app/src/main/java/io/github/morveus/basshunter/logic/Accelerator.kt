package io.github.morveus.basshunter.logic

import kotlin.math.max
import kotlin.math.min

/**
 * Accélération quand on maintient une flèche : pas de base pendant 250 ms,
 * puis courbe quadratique (douce au départ, franche ensuite) jusqu'au plafond.
 * Le temps vient de l'événement de touche (eventTime − downTime), donc la courbe
 * ne dépend pas de la cadence de répétition de la télécommande.
 */
object Accelerator {
    const val GRACE_MS = 250L

    fun multiplier(heldMs: Long, cap: Double): Double {
        val t = max(0L, heldMs - GRACE_MS) / 500.0
        return min(cap, 1.0 + t * t)
    }

    /** Plafonds : la plage fine traverse 1 à 100 Hz en 3 à 4 s, la complète 20 kHz en 5 s. */
    fun cap(range: Range): Double = when (range) {
        Range.FINE -> 40.0
        Range.FULL -> 48.0
    }
}
