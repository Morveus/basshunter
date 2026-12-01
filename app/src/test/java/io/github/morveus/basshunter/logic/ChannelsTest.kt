package io.github.morveus.basshunter.logic

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChannelsTest {
    @Test fun lfeEstLeQuatriemeCanal() {
        assertArrayEquals(intArrayOf(3), Channels.indices(Target.LFE, Layout.SEVEN_ONE))
        assertArrayEquals(intArrayOf(3), Channels.indices(Target.LFE, Layout.FIVE_ONE))
    }

    @Test fun ordreAndroid71() {
        assertArrayEquals(intArrayOf(6), Channels.indices(Target.SL, Layout.SEVEN_ONE))
        assertArrayEquals(intArrayOf(5), Channels.indices(Target.BR, Layout.SEVEN_ONE))
        assertArrayEquals(IntArray(8) { it }, Channels.indices(Target.ALL, Layout.SEVEN_ONE))
    }

    @Test fun pasDeLfeEnStereo() {
        assertArrayEquals(intArrayOf(), Channels.indices(Target.LFE, Layout.STEREO))
        assertFalse(Target.LFE in Target.available(Layout.STEREO))
    }
}
