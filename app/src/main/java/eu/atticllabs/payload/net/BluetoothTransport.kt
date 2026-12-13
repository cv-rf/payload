package eu.atticllabs.payload.net

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission")
object BluetoothTransport {
    private const val TAG = "PayloadBT"
    private const val PEER_TTL_MS = 12000L
    private val PAYLOAD_SERVICE_UUID = ParcelUuid.fromString("0000FE42-0000-1000-8000-00805F9B34FB")

    var isRunning: Boolean = false
        private set

    private var serverSocket: BluetoothServerSocket? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var scanner: BluetoothLeScanner? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var scanCallback: ScanCallback? = null
    private var acceptJob: Job? = null
    private var pruneJob: Job? = null

    private val lastSeen = ConcurrentHashMap<String, Long>()

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasPermissions(context: Context): Boolean {
        return requiredPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun start(
        context: Context,
        scope: CoroutineScope,
        deviceName: String,
        onIncomingSocket: (BluetoothSocket) -> Unit,
        onPeerFound: (BluetoothDevice, String, Int) -> Unit,
        onPeerLost: (String) -> Unit
    ) {
        if (isRunning || !hasPermissions(context)) return

        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bluetoothManager?.adapter ?: return
        if (!adapter.isEnabled) return

        isRunning = true
        try {
            val listenSocket = adapter.listenUsingInsecureL2capChannel()
            serverSocket = listenSocket
            val psm = listenSocket.psm
            Log.i(TAG, "Bluetooth L2CAP listening on PSM \$psm")

            acceptJob = scope.launch(Dispatchers.IO) {
                while (isActive && isRunning) {
                    try {
                        val client = listenSocket.accept()
                        onIncomingSocket(client)
                    } catch (e: Exception) {
                        if (isActive && isRunning) Log.e(TAG, "BT accept error", e)
                    }
                }
            }

            startAdvertising(adapter, psm, deviceName)
            startScanning(adapter, onPeerFound)

            pruneJob = scope.launch(Dispatchers.Default) {
                while (isActive && isRunning) {
                    delay(3000)
                    val now = System.currentTimeMillis()
                    val it = lastSeen.iterator()
                    while (it.hasNext()) {
                        val entry = it.next()
                        if (now - entry.value > PEER_TTL_MS) {
                            it.remove()
                            onPeerLost(entry.key)
                        }
                    }
                }
            }

        } catch (e: SecurityException) {
            Log.w(TAG, "Bluetooth permission denied", e)
            stop()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Bluetooth transport", e)
            stop()
        }
    }

    private fun startAdvertising(adapter: BluetoothAdapter, psm: Int, deviceName: String) {
        val leAdvertiser = adapter.bluetoothLeAdvertiser ?: return
        advertiser = leAdvertiser

        var nameBytes = deviceName.toByteArray(Charsets.UTF_8)
        if (nameBytes.size > 18) {
            nameBytes = nameBytes.copyOf(18)
        }

        val serviceData = ByteBuffer.allocate(nameBytes.size + 2)
            .putShort(psm.toShort())
            .put(nameBytes)
            .array()

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(PAYLOAD_SERVICE_UUID)
            .build()

        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceData(PAYLOAD_SERVICE_UUID, serviceData)
            .build()

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                Log.i(TAG, "BLE advertising started")
            }
            override fun onStartFailure(errorCode: Int) {
                Log.w(TAG, "BLE advertise failed: \$errorCode")
            }
        }
        advertiseCallback = callback
        leAdvertiser.startAdvertising(settings, data, scanResponse, callback)
    }

    private fun startScanning(
        adapter: BluetoothAdapter,
        onPeerFound: (BluetoothDevice, String, Int) -> Unit
    ) {
        val leScanner = adapter.bluetoothLeScanner ?: return
        scanner = leScanner

        val filter = ScanFilter.Builder()
            .setServiceUuid(PAYLOAD_SERVICE_UUID)
            .build()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val scanRecord = result.scanRecord ?: return
                val serviceData = scanRecord.getServiceData(PAYLOAD_SERVICE_UUID)
                if (serviceData != null && serviceData.size >= 2) {
                    val psm = ByteBuffer.wrap(serviceData, 0, 2).short.toInt() and 0xFFFF
                    if (psm > 0) {
                        val name = if (serviceData.size > 2) {
                            val str = String(serviceData, 2, serviceData.size - 2, Charsets.UTF_8)
                            if (str.isBlank()) "Bluetooth Device" else str
                        } else {
                            result.device.name ?: "Bluetooth Device"
                        }
                        
                        lastSeen[result.device.address] = System.currentTimeMillis()
                        onPeerFound(result.device, name, psm)
                    }
                }
            }
        }
        scanCallback = callback
        leScanner.startScan(listOf(filter), settings, callback)
    }

    fun stop() {
        isRunning = false
        acceptJob?.cancel()
        pruneJob?.cancel()
        acceptJob = null
        pruneJob = null
        lastSeen.clear()

        try {
            advertiseCallback?.let { advertiser?.stopAdvertising(it) }
        } catch (e: Exception) {}
        advertiseCallback = null
        advertiser = null

        try {
            scanCallback?.let { scanner?.stopScan(it) }
        } catch (e: Exception) {}
        scanCallback = null
        scanner = null

        try {
            serverSocket?.close()
        } catch (e: Exception) {}
        serverSocket = null
    }
}
