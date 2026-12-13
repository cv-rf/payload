package eu.atticllabs.payload.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.data.VisibilityMode
import eu.atticllabs.payload.ui.theme.OneUiCardShape
import eu.atticllabs.payload.ui.theme.OneUiPillShape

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
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // One UI Spacious Expanded Top Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (oneUiThemeEnabled) 34.sp else 30.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Preferences, visibility & layout customization",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Section 1: Transfers & Links
        OneUiSettingsSection(
            categoryTitle = "TRANSFERS & LINKS",
            shape = cardShape,
            isOneUi = oneUiThemeEnabled
        ) {
            OneUiSwitchRow(
                icon = Icons.Default.Notifications,
                title = "Enable Transfer Popups",
                subtitle = "Show prompt dialog on incoming files/links",
                checked = popupsEnabled,
                onCheckedChange = { UserSettings.setPopupsEnabled(it) },
                isOneUi = oneUiThemeEnabled
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            OneUiSwitchRow(
                icon = Icons.Default.Share,
                title = "Directly Open Received Links",
                subtitle = "Automatically open incoming URLs in browser",
                checked = directOpenLinks,
                onCheckedChange = { UserSettings.setDirectOpenLinks(it) },
                isOneUi = oneUiThemeEnabled
            )
        }

        // Section 2: Visibility / Allow From
        OneUiSettingsSection(
            categoryTitle = "ALLOW FROM (DEVICE VISIBILITY)",
            shape = cardShape,
            isOneUi = oneUiThemeEnabled
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Who can discover and share files with your device:",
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
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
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
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                // 10-Minute Temporary Everyone Mode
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
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isTempActive) "Active! Visible to Everyone for 10 min" else "Temporarily open visibility to Everyone",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTempActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { UserSettings.enableTemporaryVisibilityFor10Min() },
                        shape = if (oneUiThemeEnabled) OneUiPillShape else RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTempActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
                            contentColor = if (isTempActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(if (isTempActive) "Renew 10m" else "Enable")
                    }
                }
            }
        }

        // Section 3: Theme & Appearance
        OneUiSettingsSection(
            categoryTitle = "THEME & STYLING",
            shape = cardShape,
            isOneUi = oneUiThemeEnabled
        ) {
            OneUiSwitchRow(
                icon = Icons.Default.Create,
                title = "Samsung One UI Theme",
                subtitle = "Apply authentic Samsung One UI squircle card design",
                checked = oneUiThemeEnabled,
                onCheckedChange = { UserSettings.setOneUiThemeEnabled(it) },
                isOneUi = oneUiThemeEnabled
            )
        }

        // Section 4: Display Sections
        OneUiSettingsSection(
            categoryTitle = "MAIN SCREEN SECTIONS",
            shape = cardShape,
            isOneUi = oneUiThemeEnabled
        ) {
            OneUiSwitchRow(
                icon = Icons.Default.Info,
                title = "Show Device Details",
                subtitle = "Display status card with device name & local IP",
                checked = showDeviceDetails,
                onCheckedChange = { UserSettings.setShowDeviceDetails(it) },
                isOneUi = oneUiThemeEnabled
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            OneUiSwitchRow(
                icon = Icons.Default.Share,
                title = "Show Nearby Devices",
                subtitle = "Display list of nearby Wi-Fi & Bluetooth devices",
                checked = showNearbyDevices,
                onCheckedChange = { UserSettings.setShowNearbyDevices(it) },
                isOneUi = oneUiThemeEnabled
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            OneUiSwitchRow(
                icon = Icons.Default.Lock,
                title = "Show Recent Received Items",
                subtitle = "Display recent transfers section on main screen",
                checked = showRecents,
                onCheckedChange = { UserSettings.setShowRecents(it) },
                isOneUi = oneUiThemeEnabled
            )
        }
    }
}

@Composable
private fun OneUiSettingsSection(
    categoryTitle: String,
    shape: RoundedCornerShape,
    isOneUi: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = categoryTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
        )
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isOneUi) {
                        Modifier.border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = shape
                        )
                    } else Modifier
                )
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun OneUiSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isOneUi: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Circular Icon Badge for One UI
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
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
