package eu.atticllabs.payload.nfc

data class NfcHandshakeResult(
    val deviceName: String,
    val ip: String,
    val port: Int,
    val fingerprint: String,
    val nonce: String
)
