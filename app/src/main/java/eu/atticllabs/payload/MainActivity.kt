package eu.atticllabs.payload

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import dev.oneuiproject.oneui.R as OneUiIconR
import dev.oneuiproject.oneui.compose.R as OneUiComposeR
import dev.oneuiproject.oneui.compose.components.OneUiAlertDialog
import dev.oneuiproject.oneui.compose.components.OneUiBlurRevealText
import dev.oneuiproject.oneui.compose.components.OneUiCard
import dev.oneuiproject.oneui.compose.components.OneUiCircularProgress
import dev.oneuiproject.oneui.compose.components.OneUiContainedButton
import dev.oneuiproject.oneui.compose.components.OneUiIcon
import dev.oneuiproject.oneui.compose.components.OneUiIconButton
import dev.oneuiproject.oneui.compose.components.OneUiLinearProgress
import dev.oneuiproject.oneui.compose.components.OneUiListRow
import dev.oneuiproject.oneui.compose.components.OneUiNavItem
import dev.oneuiproject.oneui.compose.components.OneUiNeutralButton
import dev.oneuiproject.oneui.compose.components.OneUiSeparator
import dev.oneuiproject.oneui.compose.components.OneUiTextButton
import dev.oneuiproject.oneui.compose.components.OneUiTopAppBar
import dev.oneuiproject.oneui.compose.theme.LocalOneUiPalette
import dev.oneuiproject.oneui.compose.theme.OneUiTheme
import dev.oneuiproject.oneui.compose.theme.OneUiTypography
import dev.oneuiproject.oneui.layout.compat.Sesl9ToolbarCompatibility
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.net.PayloadEngine
import eu.atticllabs.payload.net.PeerDevice
import eu.atticllabs.payload.net.ReceivedItem
import eu.atticllabs.payload.nfc.NfcTapSender
import eu.atticllabs.payload.service.PayloadForegroundService
import eu.atticllabs.payload.ui.MaterialMainAppScreen
import eu.atticllabs.payload.ui.SettingsScreen
import eu.atticllabs.payload.ui.theme.PayloadMaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val TAB_SHARE = 1
const val TAB_RECENTS = 2
const val TAB_SETTINGS = 3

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
                                downloadUrl = "https://github.com/cv-rf/payload/releases",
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

class MainActivity : AppCompatActivity() {

    private var nfcTapSender: NfcTapSender? = null
    private var sharedUris = mutableStateOf<List<Uri>>(emptyList())
    private var sharedUrl = mutableStateOf<String?>(null)
    private val selectedTab = mutableIntStateOf(TAB_SHARE)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            startPayloadService()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED_TAB, selectedTab.intValue)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            selectedTab.intValue = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_SHARE)
        }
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

        val navItems = listOf(
            OneUiNavItem(TAB_SHARE, "Share", OneUiIconR.drawable.ic_oui_share_outline),
            OneUiNavItem(TAB_RECENTS, "Recents", OneUiIconR.drawable.ic_oui_download),
            OneUiNavItem(TAB_SETTINGS, "Settings", OneUiIconR.drawable.ic_oui_settings_outline),
        )

        val coordinator = CoordinatorLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        val bottomNav = LayoutInflater.from(this)
            .inflate(OneUiComposeR.layout.oneui_compose_floating_bottom_nav, coordinator, false) as BottomNavigationView
        navItems.forEachIndexed { idx, item ->
            bottomNav.menu.add(Menu.NONE, item.id, idx, item.title)
                .setIcon(item.iconRes)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        bottomNav.selectedItemId = selectedTab.intValue
        bottomNav.setOnItemSelectedListener { menuItem ->
            selectedTab.intValue = menuItem.itemId
            true
        }

        val composeView = ComposeView(this).apply {
            layoutParams = CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val oneUiEnabled by UserSettings.oneUiThemeEnabled.collectAsState()
                val activeId = selectedTab.intValue
                LaunchedEffect(activeId) {
                    if (bottomNav.selectedItemId != activeId) {
                        bottomNav.selectedItemId = activeId
                    }
                }
                LaunchedEffect(oneUiEnabled) {
                    val floatingHost = (bottomNav.parent as? View) ?: bottomNav
                    floatingHost.visibility = if (oneUiEnabled) View.VISIBLE else View.GONE
                }

                if (oneUiEnabled) {
                    OneUiTheme(darkTheme = isSystemInDarkTheme()) {
                        MainAppScreen(
                            selectedTab = activeId,
                            sharedUrl = sharedUrl.value,
                            sharedUris = sharedUris.value,
                            onClearShared = {
                                sharedUrl.value = null
                                sharedUris.value = emptyList()
                            },
                            onSelectFiles = { uris ->
                                sharedUris.value = uris
                            },
                        )
                    }
                } else {
                    PayloadMaterialTheme(darkTheme = isSystemInDarkTheme()) {
                        MaterialMainAppScreen(
                            selectedTab = activeId,
                            onSelectTab = { selectedTab.intValue = it },
                            sharedUrl = sharedUrl.value,
                            sharedUris = sharedUris.value,
                            onClearShared = {
                                sharedUrl.value = null
                                sharedUris.value = emptyList()
                            },
                            onSelectFiles = { uris ->
                                sharedUris.value = uris
                            },
                            onOpenReceivedItem = ::openReceivedItem,
                        )
                    }
                }
            }
        }
        coordinator.addView(composeView)
        Sesl9ToolbarCompatibility.installFloatingBottomBar(
            coordinator = coordinator,
            bottomBar = bottomNav,
            applyNavigationBarInsets = true,
        )
        val initialFloatingHost = (bottomNav.parent as? View) ?: bottomNav
        initialFloatingHost.visibility = if (UserSettings.oneUiThemeEnabled.value) View.VISIBLE else View.GONE
        setContentView(coordinator)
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
        } catch (_: Exception) {
            // Ignore if service fails to start
        }
    }

    private companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
    }
}

@Composable
fun MainAppScreen(
    selectedTab: Int,
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onSelectFiles: (List<Uri>) -> Unit,
) {
    val palette = LocalOneUiPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPeerForPicker by remember { mutableStateOf<PeerDevice?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateResult.Available?>(null) }
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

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

    availableUpdate?.let { update ->
        OneUiAlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = "Update Available",
            message = "A new version (v${update.latestVersion}) of Payload is available on GitHub.",
            confirmLabel = "Download",
            onConfirm = {
                availableUpdate = null
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                context.startActivity(intent)
            },
            dismissLabel = "Later",
            onDismiss = { availableUpdate = null },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val (topTitle, topSubtitle) = when (selectedTab) {
                TAB_RECENTS -> "Recents" to "All received files and web links"
                TAB_SETTINGS -> "Settings" to "Transfers, visibility & layout"
                else -> "Payload" to "Fast local file & link transfer via Wi-Fi & NFC"
            }

            OneUiTopAppBar(
                title = topTitle,
                subtitle = topSubtitle,
                actions = {
                    if (selectedTab == TAB_SHARE) {
                        if (isCheckingUpdate) {
                            OneUiCircularProgress(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(28.dp),
                            )
                        } else {
                            OneUiIconButton(
                                onClick = {
                                    scope.launch {
                                        isCheckingUpdate = true
                                        when (val res = UpdateChecker.checkForUpdates()) {
                                            is UpdateResult.Available -> availableUpdate = res
                                            is UpdateResult.UpToDate -> {
                                                Toast.makeText(
                                                    context,
                                                    "You're on the latest version (v${BuildConfig.VERSION_NAME})",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                            is UpdateResult.Error -> {
                                                Toast.makeText(
                                                    context,
                                                    "Update check failed: ${res.message}",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                        isCheckingUpdate = false
                                    }
                                },
                            ) {
                                OneUiIcon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Check for updates",
                                    tint = palette.textPrimary,
                                )
                            }
                        }
                    } else if (selectedTab == TAB_RECENTS && receivedItems.isNotEmpty()) {
                        OneUiIconButton(
                            onClick = { PayloadEngine.clearReceivedItems() },
                        ) {
                            OneUiIcon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear recents",
                                tint = palette.textPrimary,
                            )
                        }
                    }
                },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    TAB_SHARE -> ShareTabScreen(
                        sharedUrl = sharedUrl,
                        sharedUris = sharedUris,
                        onClearShared = onClearShared,
                        onPickFiles = {
                            selectedPeerForPicker = null
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                        onPickFilesForPeer = { peer ->
                            selectedPeerForPicker = peer
                            filePickerLauncher.launch(arrayOf("*/*"))
                        },
                    )
                    TAB_RECENTS -> RecentsTabScreen()
                    TAB_SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}

@Composable
fun ShareTabScreen(
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFilesForPeer: (PeerDevice) -> Unit,
) {
    val palette = LocalOneUiPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val peers by PayloadEngine.peers.collectAsState()
    val endpoint by PayloadEngine.endpoint.collectAsState()
    val transferProgress by PayloadEngine.transferProgress.collectAsState()
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OneUiBlurRevealText(
            text = "Ready to Share",
            style = OneUiTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
        )

        OneUiContainedButton(
            onClick = onPickFiles,
            modifier = Modifier.fillMaxWidth(),
        ) {
            OneUiIcon(Icons.Rounded.Share, contentDescription = null)
            Text("Send files")
        }

        if (showDeviceDetails) {
            OneUiSeparator("Device Status")
            OneUiCard {
                val visMode = UserSettings.getEffectiveVisibilityMode()
                OneUiListRow(
                    title = "Ready to receive",
                    subtitle = "NFC tap & Wi-Fi transfer ready · ${visMode.label}",
                    showBottomDivider = true,
                )
                OneUiListRow(
                    title = "Device name",
                    subtitle = PayloadEngine.deviceName,
                    showBottomDivider = true,
                )
                OneUiListRow(
                    title = "Local address",
                    subtitle = endpoint ?: "Connecting...",
                )
            }
        }

        AnimatedVisibility(visible = sharedUrl != null || sharedUris.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OneUiSeparator("Queued to Share")
                OneUiCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Ready to share",
                                style = OneUiTypography.titleMedium,
                                color = palette.accent,
                            )
                            if (sharedUrl != null) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = sharedUrl,
                                    maxLines = 1,
                                    style = OneUiTypography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                            if (sharedUris.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${sharedUris.size} files selected",
                                    style = OneUiTypography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        OneUiTextButton(onClick = onClearShared) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        transferProgress?.let { progress ->
            OneUiSeparator("Transfer in Progress")
            OneUiCard {
                Text(
                    text = if (progress.isSending) {
                        "Sending ${progress.fileName}..."
                    } else {
                        "Receiving ${progress.fileName}..."
                    },
                    style = OneUiTypography.titleMedium,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(10.dp))
                OneUiLinearProgress(progress = { progress.fraction })
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${(progress.fraction * 100).toInt()}% (${progress.itemIndex}/${progress.totalItems})",
                    style = OneUiTypography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        if (showRecents && receivedItems.isNotEmpty()) {
            OneUiSeparator("Recent Transfers")
            OneUiCard {
                val preview = receivedItems.take(3)
                preview.forEachIndexed { index, item ->
                    OneUiListRow(
                        title = when (item) {
                            is ReceivedItem.Url -> item.url
                            is ReceivedItem.File -> item.fileName
                        },
                        subtitle = when (item) {
                            is ReceivedItem.Url -> "Web Link · Tap to open"
                            is ReceivedItem.File -> "Downloads/Payload · Tap to open"
                        },
                        showBottomDivider = index < preview.lastIndex,
                        onClick = { openReceivedItem(context, item) },
                    )
                }
            }
        }

        if (showNearbyDevices) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OneUiSeparator(
                    title = "Nearby Devices",
                    modifier = Modifier.weight(1f),
                )
                if (peers.isNotEmpty()) {
                    Text(
                        text = "${peers.size} found",
                        style = OneUiTypography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
            }

            if (peers.isEmpty()) {
                OneUiCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        OneUiCircularProgress(modifier = Modifier.size(32.dp))
                        Text(
                            text = "Searching for devices via Wi-Fi and Bluetooth...",
                            style = OneUiTypography.bodyMedium,
                            color = palette.textSecondary,
                        )
                    }
                }
            } else {
                OneUiCard {
                    val peerList = peers.values.toList()
                    peerList.forEachIndexed { index, peer ->
                        OneUiListRow(
                            title = peer.serviceName,
                            subtitle = peer.subtitle,
                            showBottomDivider = index < peerList.lastIndex,
                            onClick = {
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
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecentsTabScreen() {
    val palette = LocalOneUiPalette.current
    val context = LocalContext.current
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (receivedItems.isEmpty()) {
            OneUiCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No recent transfers yet",
                        style = OneUiTypography.bodyLarge,
                        color = palette.textSecondary,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OneUiSeparator(
                    title = "Received Items (${receivedItems.size})",
                    modifier = Modifier.weight(1f),
                )
                OneUiNeutralButton(
                    onClick = { PayloadEngine.clearReceivedItems() },
                ) {
                    Text("Clear all")
                }
            }

            OneUiCard {
                receivedItems.forEachIndexed { index, item ->
                    OneUiListRow(
                        title = when (item) {
                            is ReceivedItem.Url -> item.url
                            is ReceivedItem.File -> item.fileName
                        },
                        subtitle = when (item) {
                            is ReceivedItem.Url -> "Web Link · Tap to open"
                            is ReceivedItem.File -> "File in Downloads/Payload · Tap to open"
                        },
                        showBottomDivider = index < receivedItems.lastIndex,
                        onClick = { openReceivedItem(context, item) },
                    )
                }
            }
        }
    }
}

private fun openReceivedItem(context: Context, item: ReceivedItem) {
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
