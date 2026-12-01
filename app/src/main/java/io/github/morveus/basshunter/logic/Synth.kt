package io.github.morveus.basshunter.logic

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Oscillateur sinus multicanal sans clic.
 *
 * - Phase continue (accumulateur double) : changer de fréquence ne casse jamais l'onde.
 * - Fréquence lissée dans le domaine log(f + 1) (constante de temps 40 ms) :
 *   un saut de 20 Hz à 2 kHz glisse au lieu de claquer.
 * - Gain lissé canal par canal (constante de temps 25 ms) : marche, arrêt,
 *   changement de niveau ou de canal sont des fondus, jamais des marches.
 * - Sous 1 Hz, le gain s'éteint progressivement : 0 Hz est un silence, pas un
 *   courant continu envoyé aux haut-parleurs.
 *
 * Écrit du PCM 16 bits entrelacé. Les paramètres sont lus à chaque bloc.
 */
class Synth(private val sampleRate: Int, val channels: Int) {
    @Volatile var targetHz: Double = 20.0
    @Volatile var amplitude: Double = 0.0
    @Volatile var playing: Boolean = false
    @Volatile var activeChannels: IntArray = intArrayOf()

    private var phase = 0.0
    private var logHz = ln(21.0)
    private val gains = DoubleArray(channels)
    private val freqAlpha = 1.0 - exp(-1.0 / (0.040 * sampleRate))
    private val gainAlpha = 1.0 - exp(-1.0 / (0.025 * sampleRate))

    /** Fréquence réellement produite en ce moment (après lissage). */
    val currentHz: Double get() = exp(logHz) - 1.0

    /** Gain moyen actuel des canaux actifs (pour l'affichage). */
    val currentGain: Double get() = gains.maxOrNull() ?: 0.0

    fun render(out: ShortArray, frames: Int) {
        val targets = DoubleArray(channels)
        val amp = if (playing) amplitude.coerceIn(0.0, 1.0) else 0.0
        for (c in activeChannels) if (c in 0 until channels) targets[c] = amp
        val targetLog = ln(targetHz.coerceIn(0.0, FrequencyScale.MAX_HZ) + 1.0)
        var i = 0
        for (n in 0 until frames) {
            logHz += (targetLog - logHz) * freqAlpha
            val f = exp(logHz) - 1.0
            phase += 2.0 * PI * f / sampleRate
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            val fade = min(1.0, f) // 0 Hz = silence
            val s = sin(phase) * fade
            for (c in 0 until channels) {
                gains[c] += (targets[c] - gains[c]) * gainAlpha
                out[i++] = (s * gains[c] * 32767.0).roundToInt().coerceIn(-32767, 32767).toShort()
            }
        }
    }
}
