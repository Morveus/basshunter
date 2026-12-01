package io.github.morveus.basshunter.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequencyScaleTest {
    @Test fun bornesDeLaBarreComplete() {
        assertEquals(0.0, FrequencyScale.fullToHz(0.0), 1e-9)
        assertEquals(20_000.0, FrequencyScale.fullToHz(1.0), 1e-6)
        assertEquals(0.37, FrequencyScale.hzToFull(37.0), 0.01)
    }

    @Test fun allerRetourLog() {
        for (f in listOf(0.0, 1.0, 12.3, 100.0, 1234.5, 19_999.0)) {
            assertEquals(f, FrequencyScale.fullToHz(FrequencyScale.hzToFull(f)), 1e-6)
        }
    }

    @Test fun lesBassesOccupentPresDeLaMoitieDeLaBarre() {
        val largeur = FrequencyScale.hzToFull(100.0) - FrequencyScale.hzToFull(1.0)
        assertTrue("1 à 100 Hz = $largeur de la barre", largeur > 0.38)
    }

    @Test fun pasFinAuDixieme() {
        assertEquals(1.1, FrequencyScale.step(1.0, +1, 1.0, Range.FINE), 1e-9)
        assertEquals(1.0, FrequencyScale.step(1.0, -1, 1.0, Range.FINE), 1e-9)
        assertEquals(100.0, FrequencyScale.step(99.9, +1, 40.0, Range.FINE), 1e-9)
        assertEquals(5.0, FrequencyScale.step(1.0, +1, 40.0, Range.FINE), 1e-9)
    }

    @Test fun pasCompletRelatifAvecMinimum() {
        assertEquals(0.1, FrequencyScale.step(0.0, +1, 1.0, Range.FULL), 1e-9)
        // 1/96 d'octave à 1 kHz : environ 7,2 Hz
        assertEquals(1007.2, FrequencyScale.step(1000.0, +1, 1.0, Range.FULL), 0.1)
        assertEquals(0.0, FrequencyScale.step(0.1, -1, 5.0, Range.FULL), 1e-9)
        assertEquals(20_000.0, FrequencyScale.step(19_990.0, +1, 48.0, Range.FULL), 1e-9)
    }

    @Test fun affichageFrancais() {
        assertEquals("0,0", FrequencyScale.format(0.0))
        assertEquals("37,4", FrequencyScale.format(37.43))
        assertEquals("999,9", FrequencyScale.format(999.94))
        assertEquals("1 250", FrequencyScale.format(1250.2))
        assertEquals("20 000", FrequencyScale.format(20_000.0))
    }
}
