package io.github.morveus.basshunter.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.morveus.basshunter.logic.FrequencyScale

object C {
    val bg0 = Color(0xFF07060F)
    val bg1 = Color(0xFF130A2C)
    val panel = Color(0xFF151129)
    val panelHi = Color(0xFF241B48)
    val line = Color(0xFF2E2754)
    val text = Color(0xFFEDEBFF)
    val dim = Color(0xFF9B95C9)
    val faint = Color(0xFF5F5992)
    val violet = Color(0xFF8B5CF6)
    val cyan = Color(0xFF22E5FF)
    val magenta = Color(0xFFFF3DCB)
    val amber = Color(0xFFFFB020)
    val red = Color(0xFFFF4D6D)
    val green = Color(0xFF3DFFA8)

    /** Couleur d'une fréquence : violet dans l'infra, cyan dans les basses, magenta en aigu. */
    fun forHz(hz: Double): Color {
        val p = FrequencyScale.hzToFull(hz).toFloat()
        return if (p < 0.47f) lerp(violet, cyan, (p / 0.47f).coerceIn(0f, 1f))
        else lerp(cyan, magenta, ((p - 0.47f) / 0.53f).coerceIn(0f, 1f))
    }
}
