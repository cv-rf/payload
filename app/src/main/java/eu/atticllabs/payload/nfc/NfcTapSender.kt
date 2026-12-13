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
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

        adapter.enableReaderMode(activity, { tag ->
            Log.d("PayloadNFC", "NFC Tag discovered: ${tag.id.joinToString { "%02X".format(it) }}")
            val isoDep = IsoDep.get(tag)
            if (isoDep == null) {
                Log.w("PayloadNFC", "Tag does not support IsoDep")
                return@enableReaderMode
            }

            try {
                isoDep.timeout = 5000
                isoDep.connect()
                Log.d("PayloadNFC", "Transceiving SELECT APDU...")
                val response = isoDep.transceive(selectCommand)
                Log.d("PayloadNFC", "APDU Response size: ${response.size}")

                if (response.size >= 2 &&
                    response[response.size - 2] == 0x90.toByte() &&
                    response[response.size - 1] == 0x00.toByte()) {

                    val jsonStr = String(response.copyOfRange(0, response.size - 2), Charsets.UTF_8)
                    Log.d("PayloadNFC", "Handshake JSON: $jsonStr")
                    val json = JSONObject(jsonStr)

                    val result = NfcHandshakeResult(
                        deviceName = json.optString("name", "Nearby Phone"),
                        ip = json.getString("ip"),
                        port = json.getInt("port"),
                        fingerprint = json.optString("fp", ""),
                        nonce = json.getString("nonce")
                    )

                    activity.runOnUiThread {
                        onPeerTapped(result)
                    }
                } else {
                    Log.w("PayloadNFC", "APDU Select failed with code: ${response.takeLast(2).joinToString { "%02X".format(it) }}")
                }
            } catch (e: Exception) {
                Log.e("PayloadNFC", "NFC handshake failed: ${e.localizedMessage}", e)
            } finally {
                try { isoDep.close() } catch (e: Exception) {}
            }
        }, flags, null)
    }

    fun stopListening() {
        try {
            nfcAdapter?.disableReaderMode(activity)
        } catch (e: Exception) {
            Log.w("PayloadNFC", "Failed to disable reader mode", e)
        }
    }
}
