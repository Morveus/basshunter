package io.github.morveus.basshunter.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class MarksTest {
    @Test fun trieEtDedoublonne() {
        var l = Marks.add(emptyList(), Mark(42.0, 1, Target.LFE))
        l = Marks.add(l, Mark(23.4, 2, Target.LFE))
        l = Marks.add(l, Mark(42.02, 3, Target.ALL))
        assertEquals(listOf(23.4, 42.02), l.map { it.hz })
        assertEquals(Target.ALL, l[1].target)
    }

    @Test fun allerRetour() {
        val l = listOf(Mark(23.4, 10, Target.LFE), Mark(57.1, 20, Target.FC))
        assertEquals(l, Marks.decode(Marks.encode(l)))
        assertEquals(emptyList<Mark>(), Marks.decode("n'importe quoi|1;2"))
    }
}
