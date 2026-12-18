package org.hook.sleeplab.ring

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Frames copied from the ViHealth capture of 2026-12-17 (devlog: o2ring-live-protocol). */
class FrameTest {
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private val whole = hex("a504fb0124d8001900000001015a1248004400006400000000000000000000be00494a4b4d4e9c505253555758595b5c5d5e5f6061626263636464646464636362626161616060606060606061616262636364646565656565656565656565656565656565656565646463636262626161616262626161605e5d5a5855524f4d4a48464544444445469c484a4c4e50525456585a5b5d5e5f616262636465656566666666666565656464646463636363636464656566666767686869696969696a6a6a6a6a6a6a6a6b6b6b6b6b6b6b6b6b6b6a6a6a69696969696969696969a7")
    private val first = hex("a504fb0126da001c0000000101590d4d004400006400000000000000000000c0007272727171706f6e6e6d6c6c6c6b6b6b6c6c6c6c6c6d6c6c6a6866625e5955504a45")
    private val rest = hex("413d3a383737383a3c9c3f4246494c4f5355585b5d606264666768696a6b6b6b6a6a6a6968676766656463636262626262636465666768696a6a6b6c6c6d6d6d6e6e6f6f70707171717171717070706f6f6f6e6e6e6e6e6e6e6e6e6e6e6d6c6a6865615d58534e49443f3b38363636383a9c3d4144484c4f5356595b5e606263656668696a6a6b6b6b6b6a6a6968676766656464636362626263646465665a")

    @Test fun requestMatchesWhatTheAppSent() {
        assertContentEquals(hex("a504fb000300002e"), Frame.request(Command.LIVE, 3))
        assertContentEquals(hex("a504fb00210000bb"), Frame.request(Command.LIVE, 0x21))
    }

    @Test fun decodesALiveReading() {
        val reply = FrameAssembler().feed(whole).single()
        assertEquals(Command.LIVE, reply.command)
        val r = LiveReading.parse(reply.payload)!!
        assertEquals(90, r.spo2)
        assertEquals(72, r.pulse)
        assertEquals(1.8, r.perfusion)
        assertEquals(68, r.battery)
        assertEquals(25L, r.seconds)
        assertEquals(true, r.fingerOn)
    }

    @Test fun joinsAReplySplitAcrossNotifications() {
        val a = FrameAssembler()
        assertEquals(0, a.feed(first).size)
        val r = LiveReading.parse(a.feed(rest).single().payload)!!
        assertEquals(89, r.spo2)
        assertEquals(77, r.pulse)
    }

    @Test fun skipsRubbishAndADamagedFrame() {
        val a = FrameAssembler()
        val damaged = whole.copyOf().also { it[40] = (it[40] + 1).toByte() }
        assertEquals(1, a.feed(hex("00ffa5") + damaged + whole).size)
    }

    @Test fun noFingerMeansNoValues() {
        val p = hex("0000000001" + "00" + "ff" + "ff" + "ffff" + "44" + "00".repeat(13))
        val r = LiveReading.parse(p)!!
        assertEquals(null, r.spo2); assertEquals(null, r.pulse); assertEquals(null, r.perfusion); assertEquals(false, r.fingerOn)
    }
}
