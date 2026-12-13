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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.net.PayloadEngine
import eu.atticllabs.payload.net.PeerDevice
import eu.atticllabs.payload.net.ReceivedItem
import eu.atticllabs.payload.nfc.NfcTapSender
import eu.atticllabs.payload.service.PayloadForegroundService
import eu.atticllabs.payload.ui.SettingsScreen
import eu.atticllabs.payload.ui.theme.OneUiCardShape
import eu.atticllabs.payload.ui.theme.OneUiPillShape
import eu.atticllabs.payload.ui.theme.PayloadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class ScreenTab(val label: String) {
    SHARE("Share"),
    RECENTS("Recents"),
    SETTINGS("Settings")
}

sealed interface UpdateResult {
    data class Available(val latestVersion: String, val downloadUrl: String) : UpdateResult
    object UpToDate : UpdateResult
    data class Error(val message: String) : UpdateResult
}

object UpdateChecker {
    private const val RELEASE_API_URL = "https://api.github.com/repos/cv-rf/payload/releases/latest"
    private const val TAGS_API_URL = "https://api.github.com/repos/cv-rf/payload/tags"

    suspend fun checkForUpdates(currentVersion: String = BuildConfig.VERSION_NAME): UpdateResult {
        return withContext(Dispatchers.IO) {
            try {
                val releaseUrl = URL(RELEASE_API_URL)
                val conn = releaseUrl.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", "Payload-Android-App")
                conn.connectTimeout = 5000
                conn.readTimeout = 5000

                if (conn.responseCode == 200) {
                    val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonStr)
                    val tagName = json.optString("tag_name", "").removePrefix("v").trim()
                    val htmlUrl = json.optString("html_url", "https://github.com/cv-rf/payload/releases")

                    if (isNewerVersion(tagName, currentVersion)) {
                        return@withContext UpdateResult.Available(latestVersion = tagName, downloadUrl = htmlUrl)
                    } else {
                        return@withContext UpdateResult.UpToDate
                    }
                }

                val tagsUrl = URL(TAGS_API_URL)
                val tagsConn = tagsUrl.openConnection() as HttpURLConnection
                tagsConn.requestMethod = "GET"
                tagsConn.setRequestProperty("User-Agent", "Payload-Android-App")
                tagsConn.connectTimeout = 5000
                tagsConn.readTimeout = 5000

                if (tagsConn.responseCode == 200) {
                    val jsonStr = tagsConn.inputStream.bufferedReader().use { it.readText() }
                    val tagsArray = JSONArray(jsonStr)
                    if (tagsArray.length() > 0) {
                        val firstTag = tagsArray.getJSONObject(0)
                        val tagName = firstTag.optString("name", "").removePrefix("v").trim()
                        if (isNewerVersion(tagName, currentVersion)) {
                            return@withContext UpdateResult.Available(
                                latestVersion = tagName,
                                downloadUrl = "https://github.com/cv-rf/payload/releases"
                            )
                        }
                    }
                }

                UpdateResult.UpToDate
            } catch (e: Exception) {
                UpdateResult.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    private fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        if (remoteVersion.isEmpty()) return false
        val remoteParts = remoteVersion.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = currentVersion.split(".").mapNotNull { it.toIntOrNull() }

        val maxLength = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLength) {
            val remote = remoteParts.getOrElse(i) { 0 }
            val current = currentParts.getOrElse(i) { 0 }
            if (remote > current) return true
            if (remote < current) return false
        }
        return false
    }
}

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

        UserSettings.init(this)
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
            val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()
            PayloadTheme(darkTheme = true, oneUiTheme = oneUiThemeEnabled) {
                MainAppScreen(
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
fun MainAppScreen(
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onSelectFiles: (List<Uri>) -> Unit
) {
    var selectedTab by remember { mutableStateOf(ScreenTab.SHARE) }
    var selectedPeerForPicker by remember { mutableStateOf<PeerDevice?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val peer = selectedPeerForPicker
            if (peer != null) {
                scope.launch {
                    Toast.makeText(context, "Sending files to ${peer.serviceName}...", Toast.LENGTH_SHORT).show()
                    val ok = PayloadEngine.sendFilesToPeer(context, peer, uris)
                    if (ok) {
                        Toast.makeText(context, "Files sent to ${peer.serviceName}!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Failed to send to ${peer.serviceName}", Toast.LENGTH_SHORT).show()
                    }
                    selectedPeerForPicker = null
                }
            } else {
                onSelectFiles(uris)
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == ScreenTab.SHARE) {
                ExtendedFloatingActionButton(
                    onClick = {
                        selectedPeerForPicker = null
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    text = { Text("Send files") },
                    shape = if (oneUiThemeEnabled) OneUiPillShape else RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                NavigationBarItem(
                    selected = selectedTab == ScreenTab.SHARE,
                    onClick = { selectedTab = ScreenTab.SHARE },
                    icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    label = { Text("Share") }
                )
                NavigationBarItem(
                    selected = selectedTab == ScreenTab.RECENTS,
                    onClick = { selectedTab = ScreenTab.RECENTS },
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("Recents") }
                )
                NavigationBarItem(
                    selected = selectedTab == ScreenTab.SETTINGS,
                    onClick = { selectedTab = ScreenTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                ScreenTab.SHARE -> ShareTabScreen(
                    sharedUrl = sharedUrl,
                    sharedUris = sharedUris,
                    onClearShared = onClearShared,
                    onPickFilesForPeer = { peer ->
                        selectedPeerForPicker = peer
                        filePickerLauncher.launch(arrayOf("*/*"))
                    }
                )
                ScreenTab.RECENTS -> RecentsTabScreen()
                ScreenTab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

@Composable
fun ShareTabScreen(
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onPickFilesForPeer: (PeerDevice) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val peers by PayloadEngine.peers.collectAsState()
    val endpoint by PayloadEngine.endpoint.collectAsState()
    val transferProgress by PayloadEngine.transferProgress.collectAsState()
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()
    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateResult.Available?>(null) }

    val cardShape = if (oneUiThemeEnabled) OneUiCardShape else RoundedCornerShape(16.dp)

    // Update Available Dialog
    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Update Available") },
            text = { Text("A new version (v${update.latestVersion}) of Payload is available on GitHub.") },
            confirmButton = {
                Button(
                    onClick = {
                        availableUpdate = null
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                        context.startActivity(intent)
                    }
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text("Later")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // One UI Spacious Top Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payload",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (oneUiThemeEnabled) 34.sp else 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            isCheckingUpdate = true
                            when (val res = UpdateChecker.checkForUpdates()) {
                                is UpdateResult.Available -> {
                                    availableUpdate = res
                                }
                                is UpdateResult.UpToDate -> {
                                    Toast.makeText(context, "You're on the latest version (v${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
                                }
                                is UpdateResult.Error -> {
                                    Toast.makeText(context, "Update check failed: ${res.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                            isCheckingUpdate = false
                        }
                    }
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check for updates",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Text(
                text = "Fast local file & link transfer via Wi-Fi & NFC",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Main Status Card
        if (showDeviceDetails) {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (oneUiThemeEnabled) {
                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), cardShape)
                        } else Modifier
                    )
            ) {
                Column {
                    ListItem(
                        headlineContent = { Text("Ready to receive", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            val visMode = UserSettings.getEffectiveVisibilityMode()
                            Text("NFC tap & Wi-Fi transfer ready · ${visMode.label}")
                        },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ListItem(
                        headlineContent = { Text("Device name", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(PayloadEngine.deviceName) },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ListItem(
                        headlineContent = { Text("Local address", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(endpoint ?: "Connecting...") },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
        }

        // Shared Pending Items Banner
        AnimatedVisibility(visible = sharedUrl != null || sharedUris.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = cardShape,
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
                        Text("Ready to share:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        if (sharedUrl != null) {
                            Text(sharedUrl, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        if (sharedUris.isNotEmpty()) {
                            Text("${sharedUris.size} files selected", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    TextButton(onClick = onClearShared) {
                        Text("Clear", color = MaterialTheme.colorScheme.onPrimaryContainer)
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
                shape = cardShape,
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

        // Received Section (Preview on Main Screen)
        if (showRecents && receivedItems.isNotEmpty()) {
            Column {
                Text(
                    text = "RECENT TRANSFERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                )
                Card(
                    shape = cardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        receivedItems.take(3).forEachIndexed { index, item ->
                            ListItem(
                                modifier = Modifier.clickable { openReceivedItem(context, item) },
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
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item is ReceivedItem.Url) Icons.Default.Share else Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            if (index < minOf(3, receivedItems.size) - 1) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }

        // Nearby Devices Section
        if (showNearbyDevices) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEARBY DEVICES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (peers.isNotEmpty()) {
                        Text(
                            text = "${peers.size} found",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (peers.isEmpty()) {
                    Card(
                        shape = cardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Searching for devices via Wi-Fi and Bluetooth...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Card(
                        shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            peers.values.forEachIndexed { index, peer ->
                                ListItem(
                                    modifier = Modifier.clickable {
                                        scope.launch {
                                            if (sharedUrl != null) {
                                                PayloadEngine.sendUrlToPeer(peer, sharedUrl)
                                            } else if (sharedUris.isNotEmpty()) {
                                                PayloadEngine.sendFilesToPeer(context, peer, sharedUris)
                                            } else {
                                                onPickFilesForPeer(peer)
                                            }
                                        }
                                    },
                                    headlineContent = { Text(peer.serviceName, style = MaterialTheme.typography.titleMedium) },
                                    supportingContent = { Text(peer.subtitle) },
                                    leadingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                                if (index < peers.size - 1) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentsTabScreen() {
    val context = LocalContext.current
    val receivedItems by PayloadEngine.receivedItems.collectAsState()
    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()

    val cardShape = if (oneUiThemeEnabled) OneUiCardShape else RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recents",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (oneUiThemeEnabled) 34.sp else 30.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (receivedItems.isNotEmpty()) {
                    TextButton(
                        onClick = { PayloadEngine.clearReceivedItems() },
                        shape = if (oneUiThemeEnabled) OneUiPillShape else RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "All received files and web links",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (receivedItems.isEmpty()) {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No recent transfers yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    receivedItems.forEachIndexed { index, item ->
                        ListItem(
                            modifier = Modifier.clickable { openReceivedItem(context, item) },
                            headlineContent = {
                                when (item) {
                                    is ReceivedItem.Url -> Text(item.url, maxLines = 1)
                                    is ReceivedItem.File -> Text(item.fileName, maxLines = 1)
                                }
                            },
                            supportingContent = {
                                when (item) {
                                    is ReceivedItem.Url -> Text("Web Link · Tap to open")
                                    is ReceivedItem.File -> Text("File in Downloads/Payload · Tap to open")
                                }
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (item is ReceivedItem.Url) Icons.Default.Share else Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                        if (index < receivedItems.size - 1) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

private fun openReceivedItem(context: android.content.Context, item: ReceivedItem) {
    try {
        when (item) {
            is ReceivedItem.Url -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            is ReceivedItem.File -> {
                item.uri?.let { uri ->
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, item.mimeType ?: "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open item: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}
