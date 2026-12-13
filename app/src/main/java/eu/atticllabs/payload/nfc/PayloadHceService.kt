package eu.atticllabs.payload.nfc

import android.content.Intent
import android.nfc.cardemulation.HostApduService
import android.os.Build
import android.os.Bundle
import android.util.Base64
import eu.atticllabs.payload.net.PayloadEngine
import eu.atticllabs.payload.service.PayloadForegroundService
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class PayloadHceService : HostApduService() {

    companion object {
        private val SELECT_APDU_HEADER = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x08, 0xF0.toByte(), 0x50, 0x41, 0x59, 0x4C, 0x4F, 0x41, 0x44)
        private val STATUS_SUCCESS = byteArrayOf(0x90.toByte(), 0x00)
        private val STATUS_FAILED = byteArrayOf(0x6F, 0x00)

        @Volatile var currentIp: String = "0.0.0.0"
        @Volatile var currentPort: Int = 0
        @Volatile var deviceName: String = Build.MODEL
        @Volatile var pubKeyFingerprint: String = "dev-fp"

        private val validTapNonces = ConcurrentHashMap<String, Long>()

        fun consumeValidNonce(nonce: String?): Boolean {
            if (!nonce.isNullOrBlank()) {
                val expiry = validTapNonces.remove(nonce)
                if (expiry != null && System.currentTimeMillis() <= expiry) {
                    return true
                }
            }
            return false
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureEngineRunning()
    }

    private fun ensureEngineRunning() {
        if (!PayloadEngine.isRunning) {
            PayloadEngine.start(applicationContext) { _, _, decide ->
                decide(true) // Automatically accept from NFC
            }
        }
        try {
            startForegroundService(Intent(applicationContext, PayloadForegroundService::class.java))
        } catch (e: Exception) {}
    }

    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray {
        if (commandApdu.size < SELECT_APDU_HEADER.size || 
            !commandApdu.copyOfRange(0, SELECT_APDU_HEADER.size).contentEquals(SELECT_APDU_HEADER)) {
            return STATUS_FAILED
        }

        if (currentPort == 0 || !PayloadEngine.isRunning) {
            ensureEngineRunning()
            // In pure synchronous code, we assume it gets populated quickly enough.
        }

        val nonceBytes = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val nonce = Base64.encodeToString(nonceBytes, Base64.URL_SAFE or Base64.NO_PADDING).trim()
        validTapNonces[nonce] = System.currentTimeMillis() + 15000

        val payload = JSONObject().apply {
            put("name", deviceName)
            put("ip", currentIp)
            put("port", currentPort)
            put("fp", pubKeyFingerprint)
            put("nonce", nonce)
        }.toString().toByteArray(Charsets.UTF_8)

        return payload + STATUS_SUCCESS
    }

    override fun onDeactivated(reason: Int) {
    }
}
