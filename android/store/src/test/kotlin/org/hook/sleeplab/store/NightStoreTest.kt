package org.hook.sleeplab.store

import org.hook.sleeplab.ring.LiveReading
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class NightStoreTest {
    private fun reading(spo2: Int) = LiveReading.parse(ByteArray(30).also { it[0] = 7; it[5] = 1; it[6] = spo2.toByte(); it[7] = 12; it[8] = 70; it[10] = 68; it[24] = 0x9c.toByte() })!!

    @Test fun recordsANightAndListsIt() {
        val root = Files.createTempDirectory("nights").toFile()
        val store = NightStore(root)
        val night = store.create("A \"test\" night", 1797560000000, "Phone")
        night.event(1797560000100, "connected")
        repeat(25) { night.reading(reading(90 + it % 5), 1797560001000 + it * 1000) }
        night.event(1797560030000, "disconnected", drop = true)
        val f0 = night.newFile("mic", "m4a"); val f1 = night.newFile("mic", "m4a")
        assertEquals("mic-00000.m4a", f0.name); assertEquals("mic-00001.m4a", f1.name)
        night.mediaStarted(f0, 1797560000500)
        val add = night.table("camera-clock.csv", "a,b"); add("1,2"); night.flush()
        assertEquals(listOf("a,b", "1,2"), File(night.dir, "camera-clock.csv").readLines())
        assertEquals("1797560000500,mic-00000.m4a", File(night.dir, "media.csv").readLines()[1])

        // Before it is closed the files must already hold nearly everything, in case the phone dies.
        assertEquals("Recording", store.list().single().status)
        assertEquals(26, File(night.dir, "ring.csv").readLines().size)

        night.close(1797560040000, "finished")
        val s = store.list().single()
        assertEquals("Ready", s.status); assertEquals(25, s.readings); assertEquals(1, s.drops)
        assertEquals("A \"test\" night", s.title); assertEquals(1797560040000, s.end)
        val rows = File(night.dir, "ring.csv").readLines()
        assertEquals(26, rows.size)
        assertEquals("1797560001000,7,90,70,1.2,68,0,1,00000000000000000000000000", rows[1])
        assertEquals("1797560001000,9c0000000000", File(night.dir, "wave.csv").readLines()[1])
        assertEquals(4, File(night.dir, "events.csv").readLines().size)
        f0.writeText("x")
        val data = store.load(night.id)!!
        assertEquals(25, data.readings.size); assertEquals(90, data.readings[0].spo2); assertEquals(70, data.readings[0].pulse); assertEquals(0, data.readings[0].motion)
        assertEquals(listOf("mic-00000.m4a"), data.media.map { it.file.name })
        assertEquals(null, store.load("nothing"))
        assertEquals(0, store.labels(night.id).size)
        store.saveLabels(night.id, listOf(Label(20, "left"), Label(10, "back")))
        assertEquals(listOf("back", "left"), store.labels(night.id).map { it.body })
    }

    @Test fun twoNightsInTheSameSecondGetDifferentFolders() {
        val store = NightStore(Files.createTempDirectory("nights").toFile())
        val a = store.create("a", 1797560000000, "p"); val b = store.create("b", 1797560000000, "p")
        assertEquals(false, a.id == b.id); assertEquals(2, store.list().size)
    }
}
