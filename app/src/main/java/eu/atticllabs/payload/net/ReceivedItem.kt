package eu.atticllabs.payload.net

import android.net.Uri

sealed interface ReceivedItem {
    val id: Long

    data class File(
        override val id: Long,
        val fileName: String,
        val uri: Uri?,
        val mimeType: String?
    ) : ReceivedItem

    data class Url(
        override val id: Long,
        val url: String
    ) : ReceivedItem
}
