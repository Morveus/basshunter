package io.github.morveus.basshunter.logic

import kotlin.math.abs

/** Une fréquence notée « qui fait vibrer ». */
data class Mark(val hz: Double, val atMillis: Long, val target: Target)

object Marks {
    /** Ajoute en gardant la liste triée ; un doublon à 0,05 Hz près est remplacé. */
    fun add(list: List<Mark>, mark: Mark): List<Mark> =
        (list.filterNot { abs(it.hz - mark.hz) < 0.05 } + mark).sortedBy { it.hz }

    fun encode(list: List<Mark>): String =
        list.joinToString("|") { "${it.hz};${it.atMillis};${it.target.name}" }

    fun decode(s: String?): List<Mark> {
        if (s.isNullOrBlank()) return emptyList()
        return s.split('|').mapNotNull { part ->
            val f = part.split(';')
            if (f.size != 3) return@mapNotNull null
            val hz = f[0].toDoubleOrNull() ?: return@mapNotNull null
            val at = f[1].toLongOrNull() ?: return@mapNotNull null
            val t = Target.entries.firstOrNull { it.name == f[2] } ?: return@mapNotNull null
            Mark(hz, at, t)
        }.sortedBy { it.hz }
    }
}
