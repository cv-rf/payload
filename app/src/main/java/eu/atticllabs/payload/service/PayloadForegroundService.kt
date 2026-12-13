package eu.atticllabs.payload.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import eu.atticllabs.payload.net.PayloadEngine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class PayloadForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "payload_service"
        const val INCOMING_CHANNEL_ID = "payload_incoming"
        const val NOTIF_ID = 1001
        
        const val ACTION_ACCEPT_TRANSFER = "eu.atticllabs.payload.ACCEPT_TRANSFER"
        const val ACTION_DECLINE_TRANSFER = "eu.atticllabs.payload.DECLINE_TRANSFER"
        private const val EXTRA_REQUEST_ID = "request_id"
        private const val EXTRA_NOTIF_ID = "notif_id"
    }

    private val pendingDecisions = ConcurrentHashMap<Long, (Boolean) -> Unit>()
    private val nextNotifId = AtomicInteger(2000)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Payload Ready")
            .setContentText("Tap phones via NFC or receive files over Wi-Fi & Bluetooth")
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setOngoing(true)
            .build()
            
        startForeground(NOTIF_ID, notification)
        
        PayloadEngine.start(this) { fileName, size, decide ->
            showIncomingPromptNotification(fileName, size, decide)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_STICKY
        
        if (action == ACTION_ACCEPT_TRANSFER || action == ACTION_DECLINE_TRANSFER) {
            val reqId = intent.getLongExtra(EXTRA_REQUEST_ID, -1L)
            val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
            
            if (notifId != -1) {
                getSystemService(NotificationManager::class.java).cancel(notifId)
            }
            
            val decide = pendingDecisions.remove(reqId)
            decide?.invoke(action == ACTION_ACCEPT_TRANSFER)
        }
        
        return START_STICKY
    }
    
    private fun showIncomingPromptNotification(fileName: String, size: Long, decide: (Boolean) -> Unit) {
        val reqId = System.nanoTime()
        val notifId = nextNotifId.getAndIncrement()
        pendingDecisions[reqId] = decide
        
        val acceptIntent = Intent(this, PayloadForegroundService::class.java).apply {
            action = ACTION_ACCEPT_TRANSFER
            putExtra(EXTRA_REQUEST_ID, reqId)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        
        val declineIntent = Intent(this, PayloadForegroundService::class.java).apply {
            action = ACTION_DECLINE_TRANSFER
            putExtra(EXTRA_REQUEST_ID, reqId)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        
        val acceptPi = PendingIntent.getService(this, notifId * 2, acceptIntent, PendingIntent.FLAG_IMMUTABLE)
        val declinePi = PendingIntent.getService(this, notifId * 2 + 1, declineIntent, PendingIntent.FLAG_IMMUTABLE)
        
        val sizeStr = if (size > 0) " (\${size / 1024} KB)" else ""
        
        val notif = NotificationCompat.Builder(this, INCOMING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Incoming transfer")
            .setContentText(fileName + sizeStr)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setTimeoutAfter(30000L)
            .addAction(0, "Accept", acceptPi)
            .addAction(0, "Decline", declinePi)
            .build()
            
        getSystemService(NotificationManager::class.java).notify(notifId, notif)
    }

    override fun onDestroy() {
        pendingDecisions.values.forEach { it.invoke(false) }
        pendingDecisions.clear()
        PayloadEngine.stop()
        super.onDestroy()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Payload Background Receiver", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(INCOMING_CHANNEL_ID, "Incoming Transfers", NotificationManager.IMPORTANCE_HIGH))
    }
}
