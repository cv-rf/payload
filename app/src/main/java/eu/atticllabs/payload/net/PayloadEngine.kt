package eu.atticllabs.payload.net

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.content.Intent
import android.webkit.MimeTypeMap
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.nfc.PayloadHceService
import eu.atticllabs.payload.service.PayloadForegroundService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import kotlin.random.Random

object PayloadEngine {
    const val SERVICE_TYPE = "_payload._tcp."
    private const val TAG = "PayloadEngine"
    private const val URL_SENTINEL = "__PAYLOAD_URL__"

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val deviceName: String = Build.MODEL + "-" + Random.nextInt(1000, 9999)
    val pubKeyFingerprint: String = "fp-" + Build.FINGERPRINT.hashCode().toUInt().toString(16)

    private val _lanPeers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())
    private val _btPeers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())
    
    private val _peers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())
    val peers: StateFlow<Map<String, PeerDevice>> = _peers.asStateFlow()

    private val _endpoint = MutableStateFlow<String?>(null)
    val endpoint: StateFlow<String?> = _endpoint.asStateFlow()

    private val _receivedItems = MutableStateFlow<List<ReceivedItem>>(emptyList())
    val receivedItems: StateFlow<List<ReceivedItem>> = _receivedItems.asStateFlow()

    private val _transferProgress = MutableStateFlow<TransferProgress?>(null)
    val transferProgress: StateFlow<TransferProgress?> = _transferProgress.asStateFlow()

    var isRunning = false
        private set

    private var serverSocket: ServerSocket? = null
    private var activeSendSocket: Closeable? = null
    @Volatile
    private var transferCancelled = false
    
    private var nsdManager: NsdManager? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var readySignal = CompletableDeferred<Unit>()
    private var appContext: Context? = null

    private var lastManualPrompt: ((String, Long, (Boolean) -> Unit) -> Unit)? = null

    @Synchronized
    fun start(
        context: Context,
        onManualPrompt: (String, Long, (Boolean) -> Unit) -> Unit
    ) {
        lastManualPrompt = onManualPrompt
        if (isRunning) {
            startBluetooth(context)
            return
        }
        isRunning = true
        readySignal = CompletableDeferred()
        appContext = context.applicationContext
        UserSettings.init(appContext!!)
        
        nsdManager = appContext?.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val wifiManager = appContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        multicastLock = wifiManager?.createMulticastLock("payload_mdns")?.apply {
            setReferenceCounted(true)
            acquire()
        }

        registerNetworkCallback(appContext!!)
        startBluetooth(appContext!!)

        scope.launch {
            serverSocket = ServerSocket(0)
            val localPort = serverSocket!!.localPort
            var localWifiIp = getLocalWifiIp(appContext!!) ?: "0.0.0.0"

            PayloadHceService.currentIp = localWifiIp
            PayloadHceService.currentPort = localPort
            PayloadHceService.deviceName = deviceName
            PayloadHceService.pubKeyFingerprint = pubKeyFingerprint

            _endpoint.value = "$localWifiIp:$localPort"
            readySignal.complete(Unit)

            registerMdns(localPort)
            startDiscovery()

            while (isActive) {
                try {
                    val client = serverSocket!!.accept()
                    launch { handleIncomingClient(client, onManualPrompt) }
                } catch (e: Exception) {
                    if (isActive) Log.e(TAG, "Server socket accept error", e)
                }
            }
        }
    }

    private fun startBluetooth(context: Context) {
        val appCtx = context.applicationContext ?: appContext ?: return
        BluetoothTransport.start(
            context = appCtx,
            scope = scope,
            deviceName = deviceName,
            onIncomingSocket = { socket ->
                scope.launch { handleIncomingBluetoothClient(socket, lastManualPrompt ?: { _, _, _ -> }) }
            },
            onPeerFound = { device, name, psm ->
                if (name != deviceName && !name.startsWith(deviceName)) {
                    val id = "bt:${device.address}"
                    val peer = PeerDevice(id, name, "Bluetooth", "bt", PeerTransport.Bluetooth(device, psm))
                    _btPeers.value = _btPeers.value + (id to peer)
                    rebuildPeers()
                }
            },
            onPeerLost = { address ->
                _btPeers.value = _btPeers.value - "bt:$address"
                rebuildPeers()
            }
        )
    }

    private fun rebuildPeers() {
        val lanList = _lanPeers.value.values.toList()
        val btList = _btPeers.value.values.toList()
        
        val seenLan = mutableSetOf<String>()
        val merged = mutableMapOf<String, PeerDevice>()
        
        for (lan in lanList) {
            val matchingBt = btList.find { 
                it.serviceName == lan.serviceName || (it.serviceName.length >= 16 && lan.serviceName.startsWith(it.serviceName.take(16)))
            }
            if (matchingBt != null) {
                seenLan.add(matchingBt.id)
                merged[lan.id] = lan.copy(subtitle = "${lan.subtitle} · Bluetooth")
            } else {
                merged[lan.id] = lan
            }
        }
        
        for (bt in btList) {
            if (!seenLan.contains(bt.id)) {
                merged[bt.id] = bt
            }
        }
        
        _peers.value = merged
    }

    private fun registerMdns(port: Int) {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = deviceName
            serviceType = SERVICE_TYPE
            setPort(port)
            setAttribute("fp", pubKeyFingerprint)
        }
        
        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(s: NsdServiceInfo) {
                Log.i(TAG, "mDNS registered: ${s.serviceName}:${port}")
            }
            override fun onRegistrationFailed(s: NsdServiceInfo, err: Int) {}
            override fun onServiceUnregistered(s: NsdServiceInfo) {}
            override fun onUnregistrationFailed(s: NsdServiceInfo, err: Int) {}
        }
        try {
            nsdManager?.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register mDNS service", e)
        }
    }

    private fun startDiscovery() {
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, err: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, err: Int) {}

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType == SERVICE_TYPE && service.serviceName != deviceName && !service.serviceName.startsWith(deviceName)) {
                    try {
                        nsdManager?.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(s: NsdServiceInfo, err: Int) {}
                            override fun onServiceResolved(s: NsdServiceInfo) {
                                val fp = s.attributes["fp"]?.let { String(it) }
                                if (fp != pubKeyFingerprint) {
                                    val host = s.host
                                    if (host != null) {
                                        val id = "lan:${s.serviceName}"
                                        val peer = PeerDevice(id, s.serviceName, "Wi-Fi", fp ?: "", PeerTransport.Lan(host, s.port))
                                        _lanPeers.value = _lanPeers.value + (id to peer)
                                        rebuildPeers()
                                    }
                                }
                            }
                        })
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to resolve NSD service", e)
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _lanPeers.value = _lanPeers.value - "lan:${service.serviceName}"
                rebuildPeers()
            }
        }
        try {
            nsdManager?.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to discover NSD services", e)
        }
    }

    private suspend fun handleIncomingClient(socket: Socket, onManualPrompt: (String, Long, (Boolean) -> Unit) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                handleIncomingStreams(socket.getInputStream(), socket.getOutputStream(), onManualPrompt)
            } finally {
                socket.close()
            }
        }
    }

    private suspend fun handleIncomingBluetoothClient(socket: BluetoothSocket, onManualPrompt: (String, Long, (Boolean) -> Unit) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                handleIncomingStreams(socket.inputStream, socket.outputStream, onManualPrompt)
            } finally {
                socket.close()
            }
        }
    }

    private suspend fun handleIncomingStreams(
        rawIn: InputStream,
        rawOut: OutputStream,
        onManualPrompt: (String, Long, (Boolean) -> Unit) -> Unit
    ) {
        val din = DataInputStream(BufferedInputStream(rawIn))
        val dout = DataOutputStream(BufferedOutputStream(rawOut))
        
        val nonce = din.readUTF()
        val meta = din.readUTF()
        val size = din.readLong()

        val isValidNonce = PayloadHceService.consumeValidNonce(nonce)
        val accepted = if (isValidNonce || !UserSettings.popupsEnabled.value) {
            true
        } else {
            val promptName = if (meta == URL_SENTINEL) "Link" else meta
            val deferred = CompletableDeferred<Boolean>()
            withContext(Dispatchers.Main) {
                onManualPrompt(promptName, size) { res -> deferred.complete(res) }
            }
            deferred.await()
        }
        
        if (accepted) {
            dout.writeUTF("ACCEPT")
            dout.flush()
            if (meta == URL_SENTINEL) {
                val url = readUrlPayload(size, din)
                if (url.isNotBlank()) {
                    prependReceivedItem(ReceivedItem.Url(System.nanoTime(), url))
                    if (UserSettings.directOpenLinks.value) {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            appContext?.startActivity(intent)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to direct open link: $url", e)
                        }
                    }
                }
            } else {
                val uri = saveToDownloads(meta, size, din)
                val ext = meta.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                prependReceivedItem(ReceivedItem.File(System.nanoTime(), meta, uri, mime))
            }
        } else {
            dout.writeUTF("REJECT")
            dout.flush()
        }
    }
    
    private fun readUrlPayload(fileSize: Long, input: DataInputStream): String {
        val data = ByteArray(fileSize.coerceIn(0L, 65536L).toInt())
        input.readFully(data)
        return String(data, Charsets.UTF_8).trim()
    }

    private fun saveToDownloads(fileName: String, fileSize: Long, input: DataInputStream): Uri? {
        val context = appContext ?: return null
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Payload")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues) ?: return null
        try {
            _transferProgress.value = TransferProgress(fileName, 0L, fileSize, false)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteArray(65536)
                var remaining = fileSize
                var transferred = 0L
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(65536L, remaining).toInt())
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    transferred += read
                    remaining -= read
                    _transferProgress.value = TransferProgress(fileName, transferred, fileSize, false)
                }
            }
            contentValues.clear()
            contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
            context.contentResolver.update(uri, contentValues, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "Save to downloads failed", e)
            context.contentResolver.delete(uri, null, null)
            _transferProgress.value = null
        }
        return uri
    }

    private fun prependReceivedItem(item: ReceivedItem) {
        _receivedItems.value = (listOf(item) + _receivedItems.value).take(20)
    }

    fun clearReceivedItems() {
        _receivedItems.value = emptyList()
    }

    private fun getLocalWifiIp(context: Context): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        if (network != null) {
            val linkProps = cm.getLinkProperties(network)
            val addr = linkProps?.linkAddresses?.map { it.address }?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            if (addr?.hostAddress != null) return addr.hostAddress
        }
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isUp && !iface.isLoopback) {
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val a = addrs.nextElement()
                        if (a is Inet4Address && !a.isLoopbackAddress) {
                            return a.hostAddress
                        }
                    }
                }
            }
        } catch (e: Exception) {}
        return null
    }
    
    private fun registerNetworkCallback(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                val addr = linkProperties.linkAddresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                if (addr != null && addr.hostAddress != null && serverSocket != null) {
                    val ip = addr.hostAddress!!
                    val port = serverSocket!!.localPort
                    PayloadHceService.currentIp = ip
                    _endpoint.value = "$ip:$port"
                }
            }
        }
        try {
            cm.registerNetworkCallback(req, networkCallback!!)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback", e)
        }
    }
    
    fun cancelActiveTransfer() {
        transferCancelled = true
        try {
            activeSendSocket?.close()
        } catch (e: Exception) {}
        activeSendSocket = null
        _transferProgress.value = null
    }

    suspend fun awaitReady(timeoutMs: Long = 2000L) {
        readySignal.await()
    }
    
    private suspend fun <T> withTransportStreams(transport: PeerTransport, block: suspend (DataInputStream, DataOutputStream) -> T): T {
        transferCancelled = false
        if (transport is PeerTransport.Lan) {
            val socket = Socket(transport.host, transport.port)
            try {
                activeSendSocket = socket
                return block(DataInputStream(BufferedInputStream(socket.getInputStream())), DataOutputStream(BufferedOutputStream(socket.getOutputStream())))
            } finally {
                if (activeSendSocket === socket) activeSendSocket = null
                try { socket.close() } catch(e: Exception) {}
            }
        } else if (transport is PeerTransport.Bluetooth) {
            val socket = transport.device.createInsecureL2capChannel(transport.psm)
            try {
                activeSendSocket = socket
                socket.connect()
                return block(DataInputStream(BufferedInputStream(socket.inputStream)), DataOutputStream(BufferedOutputStream(socket.outputStream)))
            } finally {
                if (activeSendSocket === socket) activeSendSocket = null
                try { socket.close() } catch(e: Exception) {}
            }
        }
        throw IllegalArgumentException("Unknown transport")
    }

    suspend fun sendUrl(host: InetAddress, port: Int, url: String, nfcNonce: String = ""): Boolean {
        return sendUrlWithTransport(PeerTransport.Lan(host, port), url, nfcNonce)
    }

    suspend fun sendUrlToPeer(peer: PeerDevice, url: String, nfcNonce: String = ""): Boolean {
        return sendUrlWithTransport(peer.transport, url, nfcNonce)
    }

    private suspend fun sendUrlWithTransport(transport: PeerTransport, url: String, nfcNonce: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val bytes = url.toByteArray(Charsets.UTF_8)
                withTransportStreams(transport) { din, dout ->
                    dout.writeUTF(nfcNonce)
                    dout.writeUTF(URL_SENTINEL)
                    dout.writeLong(bytes.size.toLong())
                    dout.flush()
                    
                    if (din.readUTF() == "ACCEPT") {
                        dout.write(bytes)
                        dout.flush()
                        true
                    } else false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Send URL failed", e)
                false
            }
        }
    }
    
    suspend fun sendFiles(context: Context, host: InetAddress, port: Int, uris: List<Uri>, nfcNonce: String = ""): Boolean {
        return sendFilesWithTransport(context, PeerTransport.Lan(host, port), uris, nfcNonce)
    }
    
    suspend fun sendFilesToPeer(context: Context, peer: PeerDevice, uris: List<Uri>, nfcNonce: String = ""): Boolean {
        return sendFilesWithTransport(context, peer.transport, uris, nfcNonce)
    }

    private suspend fun sendFilesWithTransport(context: Context, transport: PeerTransport, uris: List<Uri>, nfcNonce: String): Boolean {
        var allSuccess = true
        for ((index, uri) in uris.withIndex()) {
            if (transferCancelled) break
            val success = sendFileWithTransport(context, transport, uri, if (index == 0) nfcNonce else "", index + 1, uris.size)
            if (!success) {
                allSuccess = false
                break
            }
        }
        return allSuccess
    }

    private fun getFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = "shared_file"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex != -1) name = cursor.getString(nameIndex)
                if (sizeIndex != -1) size = cursor.getLong(sizeIndex)
            }
        }
        return Pair(name, size)
    }

    private suspend fun sendFileWithTransport(context: Context, transport: PeerTransport, uri: Uri, nfcNonce: String, itemIndex: Int, totalItems: Int): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val (fileName, fileSize) = getFileMeta(context, uri)
                val res = withTransportStreams(transport) { din, dout ->
                    dout.writeUTF(nfcNonce)
                    dout.writeUTF(fileName)
                    dout.writeLong(fileSize)
                    dout.flush()
                    
                    if (din.readUTF() != "ACCEPT") {
                        return@withTransportStreams false
                    }
                    
                    _transferProgress.value = TransferProgress(fileName, 0L, fileSize, true, itemIndex, totalItems)
                    
                    context.contentResolver.openInputStream(uri)?.use { fin ->
                        val buffer = ByteArray(65536)
                        var transferred = 0L
                        while (true) {
                            val read = fin.read(buffer)
                            if (read == -1) break
                            dout.write(buffer, 0, read)
                            transferred += read
                            _transferProgress.value = TransferProgress(fileName, transferred, fileSize, true, itemIndex, totalItems)
                        }
                        dout.flush()
                        true
                    } ?: true
                }
                _transferProgress.value = null
                res
            } catch (e: Exception) {
                Log.e(TAG, "Send failed", e)
                _transferProgress.value = null
                false
            }
        }
    }

    fun stop() {
        isRunning = false
        _endpoint.value = null
        BluetoothTransport.stop()
        
        try { networkCallback?.let { (appContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.unregisterNetworkCallback(it) } } catch (e: Exception) {}
        networkCallback = null
        
        try { registrationListener?.let { nsdManager?.unregisterService(it) } } catch(e:Exception){}
        try { discoveryListener?.let { nsdManager?.stopServiceDiscovery(it) } } catch(e:Exception){}
        
        try { serverSocket?.close() } catch(e:Exception){}
        try { if (multicastLock?.isHeld == true) multicastLock?.release() } catch(e:Exception){}
    }
}
