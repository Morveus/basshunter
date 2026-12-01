package io.github.morveus.basshunter.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthTest {
    private fun run(s: Synth, frames: Int): ShortArray {
        val out = ShortArray(frames * s.channels)
        s.render(out, frames)
        return out
    }

    @Test fun seulLeLfeRecoitLeSignal() {
        val s = Synth(48_000, 8)
        s.targetHz = 30.0; s.amplitude = Level.linear(-6); s.playing = true
        s.activeChannels = Channels.indices(Target.LFE, Layout.SEVEN_ONE)
        val out = run(s, 48_000)
        var lfeMax = 0
        for (n in 0 until 48_000) for (c in 0 until 8) {
            val v = abs(out[n * 8 + c].toInt())
            if (c == 3) lfeMax = maxOf(lfeMax, v) else assertEquals("canal $c", 0, v)
        }
        assertTrue("LFE muet : $lfeMax", lfeMax > 15_000)
    }

    @Test fun demarrageSansClic() {
        // Au démarrage à pleine amplitude, l'écart entre deux échantillons reste
        // celui d'un sinus à 30 Hz, jamais une marche.
        val s = Synth(48_000, 8)
        s.targetHz = 30.0; s.amplitude = 1.0; s.playing = true
        s.activeChannels = intArrayOf(3)
        val out = run(s, 4_800)
        var maxDelta = 0
        for (n in 1 until 4_800) maxDelta = maxOf(maxDelta, abs(out[n * 8 + 3] - out[(n - 1) * 8 + 3]))
        // sinus 30 Hz à 32767 : pente max = 2π·30/48000·32767 ≈ 129
        assertTrue("saut de $maxDelta", maxDelta < 200)
    }

    @Test fun arretEnFondu() {
        val s = Synth(48_000, 2)
        s.targetHz = 50.0; s.amplitude = 1.0; s.playing = true; s.activeChannels = intArrayOf(0, 1)
        run(s, 48_000)
        s.playing = false
        val out = run(s, 480) // 10 ms après l'arrêt : encore audible, pas coupé net
        val tail = run(s, 48_000)
        assertTrue(out.any { abs(it.toInt()) > 1000 })
        assertTrue(tail.takeLast(200).all { abs(it.toInt()) <= 1 })
    }

    @Test fun zeroHertzEstUnSilence() {
        val s = Synth(48_000, 2)
        s.targetHz = 0.0; s.amplitude = 1.0; s.playing = true; s.activeChannels = intArrayOf(0)
        run(s, 48_000)
        val out = run(s, 4_800)
        assertTrue(out.all { abs(it.toInt()) < 400 })
    }

    @Test fun frequenceGlisse() {
        val s = Synth(48_000, 1)
        s.targetHz = 20.0; s.amplitude = 1.0; s.playing = true; s.activeChannels = intArrayOf(0)
        run(s, 48_000)
        s.targetHz = 2000.0
        run(s, 480)
        assertTrue("trop rapide : ${s.currentHz}", s.currentHz in 21.0..1000.0)
        run(s, 48_000)
        assertEquals(2000.0, s.currentHz, 0.5)
    }
}
