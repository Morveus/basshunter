package io.github.morveus.basshunter.logic

/**
 * Disposition PCM entrelacée d'Android : 7.1 = FL FR FC LFE BL BR SL SR,
 * 5.1 = FL FR FC LFE BL BR, stéréo = FL FR. Le LFE est toujours l'indice 3
 * en 5.1 et 7.1 : c'est le canal des caissons de basses.
 */
enum class Layout(val label: String, val channels: Int) {
    SEVEN_ONE("PCM 7.1", 8),
    FIVE_ONE("PCM 5.1", 6),
    STEREO("Stéréo", 2),
}

enum class Target(val label: String, val short: String) {
    LFE("Caissons (LFE)", "LFE"),
    ALL("Toutes les enceintes", "Tout"),
    FL("Avant gauche", "FL"),
    FR("Avant droite", "FR"),
    FC("Centre", "C"),
    SL("Côté gauche", "SL"),
    SR("Côté droit", "SR"),
    BL("Arrière gauche", "BL"),
    BR("Arrière droit", "BR");

    companion object {
        /** Cibles possibles avec cette disposition (LFE impossible en stéréo). */
        fun available(layout: Layout): List<Target> = when (layout) {
            Layout.SEVEN_ONE -> entries
            Layout.FIVE_ONE -> listOf(LFE, ALL, FL, FR, FC, BL, BR)
            Layout.STEREO -> listOf(ALL, FL, FR)
        }
    }
}

object Channels {
    /** Indices de canaux PCM qui reçoivent le signal. */
    fun indices(target: Target, layout: Layout): IntArray = when (layout) {
        Layout.SEVEN_ONE -> when (target) {
            Target.FL -> intArrayOf(0); Target.FR -> intArrayOf(1); Target.FC -> intArrayOf(2)
            Target.LFE -> intArrayOf(3); Target.BL -> intArrayOf(4); Target.BR -> intArrayOf(5)
            Target.SL -> intArrayOf(6); Target.SR -> intArrayOf(7)
            Target.ALL -> IntArray(8) { it }
        }
        Layout.FIVE_ONE -> when (target) {
            Target.FL -> intArrayOf(0); Target.FR -> intArrayOf(1); Target.FC -> intArrayOf(2)
            Target.LFE -> intArrayOf(3); Target.BL -> intArrayOf(4); Target.BR -> intArrayOf(5)
            Target.ALL -> IntArray(6) { it }
            Target.SL, Target.SR -> intArrayOf()
        }
        Layout.STEREO -> when (target) {
            Target.FL -> intArrayOf(0); Target.FR -> intArrayOf(1)
            Target.ALL -> intArrayOf(0, 1)
            else -> intArrayOf()
        }
    }
}
