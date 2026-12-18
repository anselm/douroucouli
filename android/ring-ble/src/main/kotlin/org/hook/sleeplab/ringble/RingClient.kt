package org.hook.sleeplab.ringble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.hook.sleeplab.ring.Command
import org.hook.sleeplab.ring.Frame
import org.hook.sleeplab.ring.FrameAssembler
import org.hook.sleeplab.ring.LiveReading
import java.util.UUID

/**
 * Finds an O2Ring, connects, and asks it for a live reading once a second.
 * The caller must already hold BLUETOOTH_SCAN and BLUETOOTH_CONNECT.
 * Every listener call arrives on the main thread. It never sets the ring's clock.
 */
@SuppressLint("MissingPermission")
class RingClient(private val context: Context, private val listener: Listener, knownName: String? = null) {

    interface Listener {
        /** A plain-language line about what the connection is doing. */
        fun onState(text: String)
        /** A reading, with the phone's wall-clock time at the moment it arrived. */
        fun onReading(reading: LiveReading, receivedAtMillis: Long)
        /** The ring's advertised name, worth remembering: a scan for a known name works with the screen off. */
        fun onFound(name: String) {}
        /** The connection came up (true) or was lost (false). */
        fun onLink(up: Boolean) {}
    }

    private val main = Handler(Looper.getMainLooper())
    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val assembler = FrameAssembler()
    private var gatt: BluetoothGatt? = null
    private var write: BluetoothGattCharacteristic? = null
    private var running = false
    private var sequence = 0
    private var unanswered = 0
    private var lastBytesAt = 0L
    private var lastReadingAt = 0L
    private var name = knownName
    private var linked = false

    fun start() {
        if (running) return
        running = true
        scan()
    }

    fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        gatt?.disconnect(); gatt?.close(); gatt = null; write = null
        linked = false
        state("Stopped")
    }

    private fun state(text: String) = main.post { listener.onState(text) }

    private fun scan() {
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null) { state("Bluetooth is off"); retry(); return }
        state("Looking for the ring")
        // Android pauses an unfiltered scan when the screen is off, so filter by name once it is known.
        val filters = name?.let { listOf(android.bluetooth.le.ScanFilter.Builder().setDeviceName(it).build()) }
        scanner.startScan(filters, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(type: Int, result: ScanResult) {
            val found = result.scanRecord?.deviceName ?: result.device.name ?: return
            if (NAMES.none { found.startsWith(it, ignoreCase = true) } || gatt != null || !running) return
            adapter.bluetoothLeScanner?.stopScan(this)
            name = found
            main.post { listener.onFound(found) }
            state("Found the ring, connecting")
            gatt = result.device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }
        override fun onScanFailed(errorCode: Int) { state("Scan failed ($errorCode)"); retry() }
    }

    private fun retry() {
        main.removeCallbacksAndMessages(null)
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        gatt?.disconnect(); gatt?.close(); gatt = null; write = null
        assembler.reset(); unanswered = 0
        if (linked) { linked = false; listener.onLink(false) }
        if (running) main.postDelayed({ if (running) scan() }, RETRY_MS)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                state("Connected, reading services")
                if (!g.requestMtu(517)) g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                state("Disconnected (status $status)")
                main.post { retry() }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) { g.discoverServices() }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(SERVICE)
            val notify = service?.getCharacteristic(NOTIFY)
            write = service?.getCharacteristic(WRITE)
            val cccd = notify?.getDescriptor(CCCD)
            if (write == null || notify == null || cccd == null) {
                state("This device does not offer the ring service: " + g.services.joinToString { it.uuid.toString().take(8) })
                return
            }
            g.setCharacteristicNotification(notify, true)
            g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            state("Connected, asking for readings")
            main.post { unanswered = 0; poll() }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            val at = System.currentTimeMillis()
            main.post {
                lastBytesAt = SystemClock.elapsedRealtime()
                for (reply in assembler.feed(value)) {
                    if (reply.command != Command.LIVE) continue
                    val reading = LiveReading.parse(reply.payload) ?: continue
                    if (unanswered >= 0) listener.onState("Receiving")
                    unanswered = -1
                    lastReadingAt = lastBytesAt
                    if (!linked) { linked = true; listener.onLink(true) }
                    listener.onReading(reading, at)
                }
            }
        }
    }

    private fun poll() {
        val g = gatt ?: return
        val w = write ?: return
        if (!running) return
        // A reply cut short would otherwise swallow the start of the next one.
        if (SystemClock.elapsedRealtime() - lastBytesAt > STALE_MS) assembler.reset()
        if (unanswered < 0 && SystemClock.elapsedRealtime() - lastReadingAt > QUIET_MS) {
            listener.onState("The ring went quiet, reconnecting")
            retry(); return
        }
        if (unanswered >= 0 && ++unanswered == SILENT_POLLS)
            listener.onState("Connected, but the ring is not answering. It may need the app's opening message.")
        sequence = (sequence + 1) and 0xff
        g.writeCharacteristic(w, Frame.request(Command.LIVE, sequence), BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
        main.postDelayed({ poll() }, POLL_MS)
    }

    companion object {
        /** The O2Ring S advertises as "S8-AW" plus the last four digits of its serial number. */
        val NAMES = listOf("S8-AW", "O2Ring")
        const val POLL_MS = 1000L
        const val RETRY_MS = 3000L
        const val STALE_MS = 700L
        const val QUIET_MS = 15000L
        const val SILENT_POLLS = 8
        val SERVICE: UUID = UUID.fromString("e8fb0001-a14b-98f9-831b-4e2941d01248")
        val WRITE: UUID = UUID.fromString("e8fb0002-a14b-98f9-831b-4e2941d01248")
        val NOTIFY: UUID = UUID.fromString("e8fb0003-a14b-98f9-831b-4e2941d01248")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
