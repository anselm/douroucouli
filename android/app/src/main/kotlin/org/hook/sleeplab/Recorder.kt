package org.hook.sleeplab

/** The state of tonight's recording. The service writes it; the screen reads it. Main thread only. */
object Recorder {
    class Snapshot(
        val recording: Boolean = false,
        val startedAt: Long = 0,
        val readings: Int = 0,
        val drops: Int = 0,
        val sound: String = "",
        val picture: String = "",
    )

    var snapshot = Snapshot(); private set
    var onChange: (() -> Unit)? = null

    fun set(s: Snapshot) { snapshot = s; onChange?.invoke() }
}
