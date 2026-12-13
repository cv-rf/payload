package eu.atticllabs.payload.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.data.VisibilityMode
import eu.atticllabs.payload.ui.theme.OneUiCardShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier
) {
    val popupsEnabled by UserSettings.popupsEnabled.collectAsState()
    val directOpenLinks by UserSettings.directOpenLinks.collectAsState()
    val visibilityMode by UserSettings.visibilityMode.collectAsState()
    val tempVisibilityEndTime by UserSettings.tempVisibilityEndTime.collectAsState()
    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()
    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()

    val cardShape = if (oneUiThemeEnabled) OneUiCardShape else RoundedCornerShape(20.dp)
    val isTempActive = UserSettings.isTemporaryVisibilityActive()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Header
        Column(modifier = Modifier.padding(bottom = 4.dp)) {
            Text(
                text = "Settings",
                style = if (oneUiThemeEnabled) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Customize transfer popups, visibility, themes, and screen options",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Transfer & Link Settings
        SettingsGroupCard(
            title = "Transfers & Links",
            shape = cardShape
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Notifications,
                title = "Enable Transfer Popups",
                subtitle = "Show pop-up prompt on incoming transfers",
                checked = popupsEnabled,
                onCheckedChange = { UserSettings.setPopupsEnabled(it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Share,
                title = "Directly Open Received Links",
                subtitle = "Automatically open incoming URLs in browser",
                checked = directOpenLinks,
                onCheckedChange = { UserSettings.setDirectOpenLinks(it) }
            )
        }

        // 2. Visibility / Allow From Settings
        SettingsGroupCard(
            title = "Allow From (Device Visibility)",
            shape = cardShape
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Who can discover and send files to your device:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                VisibilityMode.entries.forEach { mode ->
                    val isSelected = visibilityMode == mode && !isTempActive
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { UserSettings.setVisibilityMode(mode) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = { UserSettings.setVisibilityMode(mode) }
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                // 10-Minute Temporary Everyone Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Allow for 10 minutes",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = if (isTempActive) "Active! Temporarily visible to Everyone" else "Temporarily open visibility to Everyone",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTempActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { UserSettings.enableTemporaryVisibilityFor10Min() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTempActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(if (isTempActive) "Renew 10m" else "Enable")
                    }
                }
            }
        }

        // 3. Theme & Appearance
        SettingsGroupCard(
            title = "Appearance & Style",
            shape = cardShape
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Create,
                title = "One UI Theme",
                subtitle = "Apply Samsung One UI rounder squircle theme style",
                checked = oneUiThemeEnabled,
                onCheckedChange = { UserSettings.setOneUiThemeEnabled(it) }
            )
        }

        // 4. Show / Hide Options
        SettingsGroupCard(
            title = "Main Screen Display Sections",
            shape = cardShape
        ) {
            SettingsSwitchRow(
                icon = Icons.Default.Info,
                title = "Show Device Info & Status Card",
                subtitle = "Display device name and local IP address",
                checked = showDeviceDetails,
                onCheckedChange = { UserSettings.setShowDeviceDetails(it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Share,
                title = "Show Nearby Devices",
                subtitle = "Display nearby Wi-Fi & Bluetooth devices list",
                checked = showNearbyDevices,
                onCheckedChange = { UserSettings.setShowNearbyDevices(it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SettingsSwitchRow(
                icon = Icons.Default.Lock,
                title = "Show Recent Transfers",
                subtitle = "Display received files & links list on main screen",
                checked = showRecents,
                onCheckedChange = { UserSettings.setShowRecents(it) }
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    shape: RoundedCornerShape,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
