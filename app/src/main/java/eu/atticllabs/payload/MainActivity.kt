package eu.atticllabs.payload

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import eu.atticllabs.payload.net.PayloadEngine
import eu.atticllabs.payload.net.PeerDevice
import eu.atticllabs.payload.net.ReceivedItem
import eu.atticllabs.payload.nfc.NfcTapSender
import eu.atticllabs.payload.service.PayloadForegroundService
import eu.atticllabs.payload.ui.theme.PayloadTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var nfcTapSender: NfcTapSender? = null
    private var sharedUris = mutableStateOf<List<Uri>>(emptyList())
    private var sharedUrl = mutableStateOf<String?>(null)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            startPayloadService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)
        requestPermissions()
        startPayloadService()

        nfcTapSender = NfcTapSender(this) { result ->
            lifecycleScope.launch {
                Toast.makeText(this@MainActivity, "Tapped: ${result.deviceName}", Toast.LENGTH_SHORT).show()
                val url = sharedUrl.value
                val uris = sharedUris.value

                if (!url.isNullOrBlank()) {
                    val inet = java.net.InetAddress.getByName(result.ip)
                    PayloadEngine.sendUrl(inet, result.port, url, result.nonce)
                } else if (uris.isNotEmpty()) {
                    val inet = java.net.InetAddress.getByName(result.ip)
                    PayloadEngine.sendFiles(this@MainActivity, inet, result.port, uris, result.nonce)
                }
            }
        }

        setContent {
            PayloadTheme(darkTheme = true) {
                MainScreen(
                    sharedUrl = sharedUrl.value,
                    sharedUris = sharedUris.value,
                    onClearShared = {
                        sharedUrl.value = null
                        sharedUris.value = emptyList()
                    },
                    onSelectFiles = { uris ->
                        sharedUris.value = uris
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        nfcTapSender?.startListening()
    }

    override fun onPause() {
        super.onPause()
        nfcTapSender?.stopListening()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (text != null) sharedUrl.value = text
                } else {
                    val uri = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_STREAM)
                    }
                    if (uri != null) sharedUris.value = listOf(uri)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (uris != null) sharedUris.value = uris
            }
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            permissions.add(android.Manifest.permission.BLUETOOTH_SCAN)
            permissions.add(android.Manifest.permission.BLUETOOTH_ADVERTISE)
            permissions.add(android.Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(android.Manifest.permission.POST_NOTIFICATIONS)
            permissions.add(android.Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        permissions.add(android.Manifest.permission.ACCESS_FINE_LOCATION)
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun startPayloadService() {
        try {
            startForegroundService(Intent(this, PayloadForegroundService::class.java))
        } catch (e: Exception) {
            // Ignore if service fails to start
        }
    }
}

@Composable
fun MainScreen(
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onSelectFiles: (List<Uri>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val peers by PayloadEngine.peers.collectAsState()
    val endpoint by PayloadEngine.endpoint.collectAsState()
    val transferProgress by PayloadEngine.transferProgress.collectAsState()
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onSelectFiles(uris)
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                text = { Text("Send files") },
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header Title matching the old app
            Text(
                text = "Payload",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Main Status Card matching old app design
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    ListItem(
                        headlineContent = { Text("Ready to receive") },
                        supportingContent = { Text("NFC tap & Wi-Fi transfer ready") },
                        leadingContent = {
                            Icon(Icons.Default.Share, contentDescription = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.Gray.copy(alpha = 0.2f))
                    ListItem(
                        headlineContent = { Text("Device name") },
                        supportingContent = { Text(PayloadEngine.deviceName) },
                        leadingContent = {
                            Icon(Icons.Default.Phone, contentDescription = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.Gray.copy(alpha = 0.2f))
                    ListItem(
                        headlineContent = { Text("Local address") },
                        supportingContent = { Text(endpoint ?: "Connecting...") },
                        leadingContent = {
                            Spacer(modifier = Modifier.width(24.dp))
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }

            // Shared Pending Items Banner
            AnimatedVisibility(visible = sharedUrl != null || sharedUris.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ready to share:", style = MaterialTheme.typography.labelLarge)
                            if (sharedUrl != null) {
                                Text(sharedUrl, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                            }
                            if (sharedUris.isNotEmpty()) {
                                Text("${sharedUris.size} files selected", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton(onClick = onClearShared) {
                            Text("Clear")
                        }
                    }
                }
            }

            // Ongoing Transfer Progress Indicator
            transferProgress?.let { progress ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (progress.isSending) "Sending ${progress.fileName}..." else "Receiving ${progress.fileName}...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        )
                        Text(
                            text = "${(progress.fraction * 100).toInt()}% (${progress.itemIndex}/${progress.totalItems})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Received Section
            if (receivedItems.isNotEmpty()) {
                Text(
                    text = "Received",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    receivedItems.forEach { item ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (item) {
                                        is ReceivedItem.Url -> {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                            context.startActivity(intent)
                                        }
                                        is ReceivedItem.File -> {
                                            item.uri?.let { uri ->
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, item.mimeType ?: "*/*")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(intent)
                                            }
                                        }
                                    }
                                }
                        ) {
                            ListItem(
                                headlineContent = {
                                    when (item) {
                                        is ReceivedItem.Url -> Text(item.url, maxLines = 1)
                                        is ReceivedItem.File -> Text(item.fileName, maxLines = 1)
                                    }
                                },
                                supportingContent = {
                                    when (item) {
                                        is ReceivedItem.Url -> Text("Tap to open link")
                                        is ReceivedItem.File -> Text("Downloads/Payload · Tap to open")
                                    }
                                },
                                leadingContent = {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                        }
                    }
                }
            }

            // Nearby Devices Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nearby devices",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (peers.isNotEmpty()) {
                    Text(
                        text = "${peers.size} found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            }

            // Nearby Devices List Cards
            if (peers.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Searching for devices via Wi-Fi and Bluetooth...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    peers.values.forEach { peer ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        if (sharedUrl != null) {
                                            PayloadEngine.sendUrlToPeer(peer, sharedUrl)
                                        } else if (sharedUris.isNotEmpty()) {
                                            PayloadEngine.sendFilesToPeer(context, peer, sharedUris)
                                        } else {
                                            Toast.makeText(context, "Select a file or URL to share first!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                        ) {
                            ListItem(
                                headlineContent = { Text(peer.serviceName) },
                                supportingContent = { Text(peer.subtitle) },
                                leadingContent = {
                                    Icon(Icons.Default.Phone, contentDescription = null)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}
