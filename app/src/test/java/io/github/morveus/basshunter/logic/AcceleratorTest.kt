package io.github.morveus.basshunter.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AcceleratorTest {
    @Test fun pasDeBaseAuDebut() {
        assertEquals(1.0, Accelerator.multiplier(0, 40.0), 1e-9)
        assertEquals(1.0, Accelerator.multiplier(250, 40.0), 1e-9)
    }

    @Test fun courbeCroissanteEtPlafonnee() {
        var prev = 0.0
        for (ms in 0L..10_000L step 50) {
            val m = Accelerator.multiplier(ms, 40.0)
            assertTrue(m >= prev)
            assertTrue(m <= 40.0)
            prev = m
        }
        assertEquals(5.0, Accelerator.multiplier(1250, 40.0), 1e-9)
        assertEquals(40.0, Accelerator.multiplier(60_000, 40.0), 1e-9)
    }
}
