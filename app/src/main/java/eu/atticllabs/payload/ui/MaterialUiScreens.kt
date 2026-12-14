package eu.atticllabs.payload.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.atticllabs.payload.BuildConfig
import eu.atticllabs.payload.TAB_RECENTS
import eu.atticllabs.payload.TAB_SETTINGS
import eu.atticllabs.payload.TAB_SHARE
import eu.atticllabs.payload.UpdateChecker
import eu.atticllabs.payload.UpdateResult
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.data.VisibilityMode
import eu.atticllabs.payload.net.PayloadEngine
import eu.atticllabs.payload.net.PeerDevice
import eu.atticllabs.payload.net.ReceivedItem
import kotlinx.coroutines.launch

@Composable
fun MaterialMainAppScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onSelectFiles: (List<Uri>) -> Unit,
    onOpenReceivedItem: (Context, ReceivedItem) -> Unit,
) {
    var selectedPeerForPicker by remember { mutableStateOf<PeerDevice?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
            if (selectedTab == TAB_SHARE) {
                ExtendedFloatingActionButton(
                    onClick = {
                        selectedPeerForPicker = null
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    text = { Text("Send files") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
            ) {
                NavigationBarItem(
                    selected = selectedTab == TAB_SHARE,
                    onClick = { onSelectTab(TAB_SHARE) },
                    icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    label = { Text("Share") },
                )
                NavigationBarItem(
                    selected = selectedTab == TAB_RECENTS,
                    onClick = { onSelectTab(TAB_RECENTS) },
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("Recents") },
                )
                NavigationBarItem(
                    selected = selectedTab == TAB_SETTINGS,
                    onClick = { onSelectTab(TAB_SETTINGS) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings") },
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                TAB_SHARE -> MaterialShareTabScreen(
                    sharedUrl = sharedUrl,
                    sharedUris = sharedUris,
                    onClearShared = onClearShared,
                    onPeerClicked = { peer ->
                        if (sharedUrl != null) {
                            scope.launch {
                                Toast.makeText(context, "Sending link to ${peer.serviceName}...", Toast.LENGTH_SHORT).show()
                                val ok = PayloadEngine.sendUrlToPeer(peer, sharedUrl)
                                if (ok) {
                                    Toast.makeText(context, "Link sent to ${peer.serviceName}!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to send to ${peer.serviceName}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else if (sharedUris.isNotEmpty()) {
                            scope.launch {
                                Toast.makeText(context, "Sending files to ${peer.serviceName}...", Toast.LENGTH_SHORT).show()
                                val ok = PayloadEngine.sendFilesToPeer(context, peer, sharedUris)
                                if (ok) {
                                    Toast.makeText(context, "Files sent to ${peer.serviceName}!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to send to ${peer.serviceName}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            selectedPeerForPicker = peer
                            filePickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onOpenReceivedItem = onOpenReceivedItem,
                )
                TAB_RECENTS -> MaterialRecentsTabScreen(onOpenReceivedItem = onOpenReceivedItem)
                TAB_SETTINGS -> MaterialSettingsScreen()
            }
        }
    }
}

@Composable
private fun MaterialShareTabScreen(
    sharedUrl: String?,
    sharedUris: List<Uri>,
    onClearShared: () -> Unit,
    onPeerClicked: (PeerDevice) -> Unit,
    onOpenReceivedItem: (Context, ReceivedItem) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val peers by PayloadEngine.peers.collectAsState()
    val endpoint by PayloadEngine.endpoint.collectAsState()
    val transferProgress by PayloadEngine.transferProgress.collectAsState()
    val receivedItems by PayloadEngine.receivedItems.collectAsState()

    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateResult.Available?>(null) }

    val cardShape = RoundedCornerShape(16.dp)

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
                    },
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text("Later")
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(modifier = Modifier.padding(bottom = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Payload",
                    style = MaterialTheme.typography.headlineMedium,
                )
                IconButton(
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
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check for updates",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                text = "Fast local file & link transfer via Wi-Fi & NFC",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (showDeviceDetails) {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    ListItem(
                        headlineContent = { Text("Ready to receive", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            val visMode = UserSettings.getEffectiveVisibilityMode()
                            Text("NFC tap & Wi-Fi transfer ready · ${visMode.label}")
                        },
                        leadingContent = {
                            Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ListItem(
                        headlineContent = { Text("Device name", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(PayloadEngine.deviceName) },
                        leadingContent = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ListItem(
                        headlineContent = { Text("Local address", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(endpoint ?: "Connecting...") },
                        leadingContent = {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        }

        AnimatedVisibility(visible = sharedUrl != null || sharedUris.isNotEmpty()) {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Ready to share:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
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

        transferProgress?.let { progress ->
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (progress.isSending) "Sending ${progress.fileName}..." else "Receiving ${progress.fileName}...",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    )
                    Text(
                        text = "${(progress.fraction * 100).toInt()}% (${progress.itemIndex}/${progress.totalItems})",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        if (showRecents && receivedItems.isNotEmpty()) {
            Column {
                Text(
                    text = "Recent transfers",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                )
                Card(
                    shape = cardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        receivedItems.take(3).forEachIndexed { index, item ->
                            ListItem(
                                modifier = Modifier.clickable { onOpenReceivedItem(context, item) },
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
                                    Icon(
                                        imageVector = if (item is ReceivedItem.Url) Icons.Default.Share else Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                            if (index < minOf(3, receivedItems.size) - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }

        if (showNearbyDevices) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Nearby devices",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (peers.isNotEmpty()) {
                        Text(
                            text = "${peers.size} found",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (peers.isEmpty()) {
                    Card(
                        shape = cardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Searching for devices via Wi-Fi and Bluetooth...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Card(
                        shape = cardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            peers.values.forEachIndexed { index, peer ->
                                ListItem(
                                    modifier = Modifier.clickable { onPeerClicked(peer) },
                                    headlineContent = { Text(peer.serviceName, style = MaterialTheme.typography.titleMedium) },
                                    supportingContent = { Text(peer.subtitle) },
                                    leadingContent = {
                                        Icon(
                                            Icons.Default.Phone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                                if (index < peers.size - 1) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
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
private fun MaterialRecentsTabScreen(
    onOpenReceivedItem: (Context, ReceivedItem) -> Unit,
) {
    val context = LocalContext.current
    val receivedItems by PayloadEngine.receivedItems.collectAsState()
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Recents",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "All received files and web links",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (receivedItems.isNotEmpty()) {
                TextButton(onClick = { PayloadEngine.clearReceivedItems() }) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear")
                }
            }
        }

        if (receivedItems.isEmpty()) {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No recent transfers yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    receivedItems.forEachIndexed { index, item ->
                        ListItem(
                            modifier = Modifier.clickable { onOpenReceivedItem(context, item) },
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
                                Icon(
                                    imageVector = if (item is ReceivedItem.Url) Icons.Default.Share else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                        if (index < receivedItems.size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val popupsEnabled by UserSettings.popupsEnabled.collectAsState()
    val directOpenLinks by UserSettings.directOpenLinks.collectAsState()
    val visibilityMode by UserSettings.visibilityMode.collectAsState()
    val tempVisibilityEndTime by UserSettings.tempVisibilityEndTime.collectAsState()
    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()
    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()

    val cardShape = RoundedCornerShape(20.dp)
    val isTempActive = tempVisibilityEndTime > System.currentTimeMillis()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(modifier = Modifier.padding(bottom = 4.dp)) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Customize transfer popups, visibility, themes, and screen options",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsGroupCard(
            title = "Transfers & Links",
            shape = cardShape,
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Notifications,
                title = "Enable Transfer Popups",
                subtitle = "Show pop-up prompt on incoming transfers",
                checked = popupsEnabled,
                onCheckedChange = { UserSettings.setPopupsEnabled(it) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Share,
                title = "Directly Open Received Links",
                subtitle = "Automatically open incoming URLs in browser",
                checked = directOpenLinks,
                onCheckedChange = { UserSettings.setDirectOpenLinks(it) },
            )
        }

        SettingsGroupCard(
            title = "Allow From (Device Visibility)",
            shape = cardShape,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Who can discover and send files to your device:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )

                VisibilityMode.entries.forEach { mode ->
                    val isSelected = visibilityMode == mode && !isTempActive
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { UserSettings.setVisibilityMode(mode) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = mode.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = { UserSettings.setVisibilityMode(mode) },
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Allow for 10 minutes",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            text = if (isTempActive) "Active! Temporarily visible to Everyone" else "Temporarily open visibility to Everyone",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTempActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = { UserSettings.enableTemporaryVisibilityFor10Min() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTempActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(if (isTempActive) "Renew 10m" else "Enable")
                    }
                }
            }
        }

        SettingsGroupCard(
            title = "Appearance & Style",
            shape = cardShape,
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Create,
                title = "One UI Design",
                subtitle = "Use Samsung One UI 9.5 (SESL9) theme & floating navigation",
                checked = oneUiThemeEnabled,
                onCheckedChange = { UserSettings.setOneUiThemeEnabled(it) },
            )
        }

        SettingsGroupCard(
            title = "Main Screen Display Sections",
            shape = cardShape,
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Info,
                title = "Show Device Info & Status Card",
                subtitle = "Display device name and local IP address",
                checked = showDeviceDetails,
                onCheckedChange = { UserSettings.setShowDeviceDetails(it) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Share,
                title = "Show Nearby Devices",
                subtitle = "Display nearby Wi-Fi & Bluetooth devices list",
                checked = showNearbyDevices,
                onCheckedChange = { UserSettings.setShowNearbyDevices(it) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Lock,
                title = "Show Recent Transfers",
                subtitle = "Display received files & links list on main screen",
                checked = showRecents,
                onCheckedChange = { UserSettings.setShowRecents(it) },
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    shape: RoundedCornerShape,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
