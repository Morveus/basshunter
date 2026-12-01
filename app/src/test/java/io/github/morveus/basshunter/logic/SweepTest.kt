package io.github.morveus.basshunter.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SweepTest {
    @Test fun fineLineaire() {
        assertEquals(1.1, Sweep.advance(1.0, 1.0, Range.FINE, 1)!!, 1e-9)
        assertEquals(1.0 + 0.05, Sweep.advance(0.0, 1.0, Range.FINE, 0)!!, 1e-9)
    }

    @Test fun completeEnOctaves() {
        // 1 octave par minute : 30 s = une demi-octave
        assertEquals(20.0 * Math.sqrt(2.0), Sweep.advance(20.0, 30.0, Range.FULL, 2)!!, 1e-9)
        assertEquals(1.0 * Math.pow(2.0, 1.0 / 60.0), Sweep.advance(0.0, 1.0, Range.FULL, 2)!!, 1e-9)
    }

    @Test fun sArreteEnHaut() {
        assertNull(Sweep.advance(99.99, 1.0, Range.FINE, 5))
        assertNull(Sweep.advance(19_999.0, 60.0, Range.FULL, 5))
    }

    @Test fun libelles() {
        assertEquals("0,1 Hz/s", Sweep.speedLabel(Range.FINE, 1))
        assertEquals("1 oct/min", Sweep.speedLabel(Range.FULL, 2))
    }
}
