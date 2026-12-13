package eu.atticllabs.payload.net

data class PeerDevice(
    val id: String,
    val serviceName: String,
    val subtitle: String,
    val pubKeyFingerprint: String,
    val transport: PeerTransport
)
