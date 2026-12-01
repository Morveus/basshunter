package io.github.morveus.basshunter.ui

import android.content.SharedPreferences
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.morveus.basshunter.audio.OutputStatus
import io.github.morveus.basshunter.audio.ToneEngine
import io.github.morveus.basshunter.logic.Accelerator
import io.github.morveus.basshunter.logic.Channels
import io.github.morveus.basshunter.logic.FrequencyScale
import io.github.morveus.basshunter.logic.Layout
import io.github.morveus.basshunter.logic.Level
import io.github.morveus.basshunter.logic.Mark
import io.github.morveus.basshunter.logic.Marks
import io.github.morveus.basshunter.logic.Range
import io.github.morveus.basshunter.logic.Sweep
import io.github.morveus.basshunter.logic.Target

enum class Row(val label: String) {
    FREQUENCY("Fréquence"),
    RANGE("Plage"),
    SWEEP("Balayage"),
    LEVEL("Niveau"),
    CHANNEL("Canal"),
    MARK("Marquer"),
    MARKS("Repères"),
}

/**
 * État de l'appli et pilotage à la télécommande. Toute la saisie passe par
 * [onKey] (appelé depuis dispatchKeyEvent) : pas de focus Compose à suivre,
 * la ligne choisie est un simple état.
 */
class HunterState(private val prefs: SharedPreferences) {
    var hz by mutableDoubleStateOf(1.0) // départ à 1 Hz
    var range by mutableStateOf(Range.FINE)
    var row by mutableStateOf(Row.FREQUENCY)
    var sound by mutableStateOf(false)
    var sweeping by mutableStateOf(false)
    var fineSpeed by mutableIntStateOf(prefs.getInt(K_FINE_SPEED, Sweep.DEFAULT_FINE_INDEX))
    var fullSpeed by mutableIntStateOf(prefs.getInt(K_FULL_SPEED, Sweep.DEFAULT_FULL_INDEX))
    // Jamais au-dessus du seuil d'avertissement au lancement.
    var levelDb by mutableIntStateOf(minOf(prefs.getInt(K_LEVEL, Level.DEFAULT_DB), Level.WARN_DB))
    var target by mutableStateOf(Target.entries.firstOrNull { it.name == prefs.getString(K_TARGET, null) } ?: Target.LFE)
    var marks by mutableStateOf(Marks.decode(prefs.getString(K_MARKS, null)))
    var markIndex by mutableIntStateOf(0)
    var output by mutableStateOf<OutputStatus?>(null)
    var confirm by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var toastAt by mutableLongStateOf(0L)
    var onExit: () -> Unit = {}

    private var accepted = false
    private var centerLongDone = false
    var engine: ToneEngine? = null

    val speedIndex: Int get() = if (range == Range.FINE) fineSpeed else fullSpeed
    val layout: Layout get() = output?.layout ?: Layout.SEVEN_ONE
    val targetAvailable: Boolean get() = target in Target.available(layout)

    /** Recopie l'état vers l'oscillateur (lu par le fil audio à chaque bloc de 10 ms). */
    fun push() {
        val s = engine?.synth ?: return
        s.targetHz = hz
        s.amplitude = Level.linear(levelDb)
        s.activeChannels = Channels.indices(target, layout)
        s.playing = sound
    }

    private fun say(msg: String) { toast = msg; toastAt = System.currentTimeMillis() }

    fun switchSound(on: Boolean) {
        if (on && !accepted) { confirm = true; return }
        sound = on
        if (!on) sweeping = false
        push()
    }

    fun toggleSweep() {
        if (sweeping) { sweeping = false; say("Balayage en pause à ${FrequencyScale.format(hz)} Hz"); return }
        if (!sound) {
            if (!accepted) { confirm = true; pendingSweep = true; return }
            switchSound(true)
        }
        sweeping = true
        say("Balayage : ${Sweep.speedLabel(range, speedIndex)}")
    }
    private var pendingSweep = false

    /** Une image du balayage ; [dt] en secondes. */
    fun sweepTick(dt: Double) {
        if (!sweeping) return
        val next = Sweep.advance(hz, dt, range, speedIndex)
        if (next == null) {
            hz = if (range == Range.FINE) FrequencyScale.FINE_MAX_HZ else FrequencyScale.MAX_HZ
            sweeping = false
            say("Fin du balayage")
        } else hz = next
        push()
    }

    fun markNow() {
        marks = Marks.add(marks, Mark(FrequencyScale.quantize(hz), System.currentTimeMillis(), target))
        markIndex = marks.indexOfFirst { kotlin.math.abs(it.hz - FrequencyScale.quantize(hz)) < 0.05 }.coerceAtLeast(0)
        prefs.edit().putString(K_MARKS, Marks.encode(marks)).apply()
        say("Repère noté : ${FrequencyScale.format(hz)} Hz")
    }

    private fun deleteMark() {
        val m = marks.getOrNull(markIndex) ?: return
        marks = marks - m
        markIndex = markIndex.coerceAtMost((marks.size - 1).coerceAtLeast(0))
        prefs.edit().putString(K_MARKS, Marks.encode(marks)).apply()
        say("Repère ${FrequencyScale.format(m.hz)} Hz supprimé")
    }

    private fun adjustFrequency(dir: Int, heldMs: Long) {
        val mult = Accelerator.multiplier(heldMs, Accelerator.cap(range))
        hz = FrequencyScale.step(hz, dir, mult, range)
        push()
    }

    private fun adjust(dir: Int, e: KeyEvent) {
        val first = e.repeatCount == 0
        when (row) {
            Row.FREQUENCY -> adjustFrequency(dir, e.eventTime - e.downTime)
            Row.RANGE -> if (first) toggleRange()
            Row.SWEEP -> if (first) {
                val n = Sweep.speeds(range).size
                val i = (speedIndex + dir).coerceIn(0, n - 1)
                if (range == Range.FINE) fineSpeed = i else fullSpeed = i
                prefs.edit().putInt(K_FINE_SPEED, fineSpeed).putInt(K_FULL_SPEED, fullSpeed).apply()
            }
            Row.LEVEL -> if (first || e.repeatCount % 3 == 0) {
                levelDb = Level.clamp(levelDb + dir)
                prefs.edit().putInt(K_LEVEL, levelDb).apply()
                push()
            }
            Row.CHANNEL -> if (first) {
                val all = Target.available(layout)
                val i = all.indexOf(target).let { if (it < 0) 0 else it }
                target = all[(i + dir + all.size) % all.size]
                prefs.edit().putString(K_TARGET, target.name).apply()
                push()
            }
            Row.MARK -> adjustFrequency(dir, e.eventTime - e.downTime)
            Row.MARKS -> if (marks.isNotEmpty() && (first || e.repeatCount % 4 == 0)) {
                markIndex = (markIndex + dir).coerceIn(0, marks.size - 1)
            }
        }
    }

    private fun toggleRange() {
        range = if (range == Range.FULL) Range.FINE else Range.FULL
        if (range == Range.FINE) hz = hz.coerceIn(FrequencyScale.FINE_MIN_HZ, FrequencyScale.FINE_MAX_HZ)
        push()
    }

    private fun center() {
        when (row) {
            Row.FREQUENCY, Row.LEVEL, Row.CHANNEL -> switchSound(!sound)
            Row.RANGE -> toggleRange()
            Row.SWEEP -> toggleSweep()
            Row.MARK -> markNow()
            Row.MARKS -> marks.getOrNull(markIndex)?.let {
                if (it.hz > FrequencyScale.FINE_MAX_HZ) range = Range.FULL
                hz = it.hz; target = it.target; sweeping = false
                say("Retour à ${FrequencyScale.format(it.hz)} Hz")
                push()
            }
        }
    }

    fun onKey(e: KeyEvent): Boolean {
        val down = e.action == KeyEvent.ACTION_DOWN
        val up = e.action == KeyEvent.ACTION_UP
        if (confirm) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
                    if (up) {
                        confirm = false; accepted = true; switchSound(true)
                        if (pendingSweep) { pendingSweep = false; toggleSweep() }
                    }
                KeyEvent.KEYCODE_BACK -> if (up) { confirm = false; pendingSweep = false }
                KeyEvent.KEYCODE_HOME -> return false
            }
            return true
        }
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> if (down) row = Row.entries[(row.ordinal - 1).coerceAtLeast(0)]
            KeyEvent.KEYCODE_DPAD_DOWN -> if (down) row = Row.entries[(row.ordinal + 1).coerceAtMost(Row.entries.size - 1)]
            KeyEvent.KEYCODE_DPAD_LEFT -> if (down) adjust(-1, e)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) adjust(+1, e)
            KeyEvent.KEYCODE_MEDIA_REWIND -> if (down) adjustFrequency(-1, e.eventTime - e.downTime)
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> if (down) adjustFrequency(+1, e.eventTime - e.downTime)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                // Appui long sur un repère : suppression ; sinon action au relâché.
                if (down && e.repeatCount == 0) centerLongDone = false
                if (down && row == Row.MARKS && e.repeatCount == 12 && !centerLongDone) {
                    centerLongDone = true; deleteMark()
                }
                if (up && !centerLongDone) center()
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_SPACE -> if (down && e.repeatCount == 0) toggleSweep()
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_M ->
                if (down && e.repeatCount == 0) markNow()
            KeyEvent.KEYCODE_MEDIA_STOP -> if (down) switchSound(false)
            KeyEvent.KEYCODE_BACK -> if (up) {
                if (sound) { switchSound(false); say("Son coupé") } else onExit()
            }
            else -> return false
        }
        return true
    }

    /** L'appli passe en arrière-plan : silence immédiat. */
    fun silence() { sound = false; sweeping = false; confirm = false; pendingSweep = false; push() }

    companion object {
        private const val K_FINE_SPEED = "fineSpeed"
        private const val K_FULL_SPEED = "fullSpeed"
        private const val K_LEVEL = "levelDb"
        private const val K_TARGET = "target"
        private const val K_MARKS = "marks"
    }
}
