package io.github.morveus.basshunter.logic

import kotlin.math.pow

/** Niveau numérique du sinus en dBFS. Bas par défaut : caissons et oreilles d'abord. */
object Level {
    const val MIN_DB = -60
    const val MAX_DB = -6
    const val DEFAULT_DB = -30
    /** Au-dessus : avertissement rouge (le processeur audio ajoute souvent +10 dB au LFE). */
    const val WARN_DB = -18

    fun clamp(db: Int) = db.coerceIn(MIN_DB, MAX_DB)
    fun linear(db: Int): Double = 10.0.pow(clamp(db) / 20.0)
}
