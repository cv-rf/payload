package eu.atticllabs.payload.net

data class TransferProgress(
    val fileName: String,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val isSending: Boolean,
    val itemIndex: Int = 1,
    val totalItems: Int = 1
) {
    val fraction: Float
        get() = if (totalBytes > 0) {
            (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
