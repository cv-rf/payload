package eu.atticllabs.payload.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.tech.IsoDep
import android.util.Log
import org.json.JSONObject

class NfcTapSender(
    private val activity: Activity,
    private val onPeerTapped: (NfcHandshakeResult) -> Unit
) {
    private val nfcAdapter = NfcAdapter.getDefaultAdapter(activity)
    private val selectCommand = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x08, 0xF0.toByte(), 0x50, 0x41, 0x59, 0x4C, 0x4F, 0x41, 0x44, 0x00)

    fun startListening() {
        nfcAdapter?.enableReaderMode(activity, { tag ->
            val isoDep = IsoDep.get(tag) ?: return@enableReaderMode
            try {
                isoDep.timeout = 5000
                isoDep.connect()
                val response = isoDep.transceive(selectCommand)
                if (response.size >= 2 && response[response.size - 2] == 0x90.toByte() && response[response.size - 1] == 0x00.toByte()) {
                    val jsonStr = String(response.copyOfRange(0, response.size - 2), Charsets.UTF_8)
                    val json = JSONObject(jsonStr)
                    val result = NfcHandshakeResult(
                        deviceName = json.optString("name", "Nearby Phone"),
                        ip = json.getString("ip"),
                        port = json.getInt("port"),
                        fingerprint = json.getString("fp"),
                        nonce = json.getString("nonce")
                    )
                    activity.runOnUiThread {
                        onPeerTapped(result)
                    }
                }
            } catch (e: Exception) {
                Log.e("PayloadNFC", "NFC handshake failed", e)
            } finally {
                try { isoDep.close() } catch (e: Exception) {}
            }
        }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null)
    }

    fun stopListening() {
        nfcAdapter?.disableReaderMode(activity)
    }
}
