package eu.atticllabs.payload.net

import android.bluetooth.BluetoothDevice
import java.net.InetAddress

sealed interface PeerTransport {
    data class Lan(val host: InetAddress, val port: Int) : PeerTransport
    data class Bluetooth(val device: BluetoothDevice, val psm: Int) : PeerTransport
}
