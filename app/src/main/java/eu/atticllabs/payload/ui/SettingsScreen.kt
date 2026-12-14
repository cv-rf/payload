package eu.atticllabs.payload.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.data.VisibilityMode
import eu.atticllabs.payload.ui.theme.OneUiCard
import eu.atticllabs.payload.ui.theme.OneUiGlassReflectionBrush
import eu.atticllabs.payload.ui.theme.OneUiPillShape
import eu.atticllabs.payload.ui.theme.OneUiTileBlue
import eu.atticllabs.payload.ui.theme.OneUiTileGreen
import eu.atticllabs.payload.ui.theme.OneUiTileIndigo
import eu.atticllabs.payload.ui.theme.OneUiTileOrange
import eu.atticllabs.payload.ui.theme.OneUiTilePurple
import eu.atticllabs.payload.ui.theme.OneUiTileShape
import eu.atticllabs.payload.ui.theme.OneUiTileTeal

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

    val isTempActive = UserSettings.isTemporaryVisibilityActive()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // One UI 6/7 Spacious Expanded Top Header Container with Glass Shine
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(
                    if (oneUiThemeEnabled) {
                        Modifier.background(OneUiGlassReflectionBrush)
                    } else Modifier
                )
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (oneUiThemeEnabled) 36.sp else 30.sp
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
        }

        // Section 1: Transfers & Links
        OneUiSectionGroup(categoryTitle = "TRANSFERS & LINKS") {
            OneUiCard(isOneUi = oneUiThemeEnabled) {
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Notifications,
                    tileColor = OneUiTileTeal,
                    title = "Enable Transfer Popups",
                    subtitle = "Show prompt dialog on incoming files/links",
                    checked = popupsEnabled,
                    onCheckedChange = { UserSettings.setPopupsEnabled(it) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 72.dp, end = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Share,
                    tileColor = OneUiTileIndigo,
                    title = "Directly Open Received Links",
                    subtitle = "Automatically open incoming URLs in browser",
                    checked = directOpenLinks,
                    onCheckedChange = { UserSettings.setDirectOpenLinks(it) }
                )
            }
        }

        // Section 2: Visibility / Allow From
        OneUiSectionGroup(categoryTitle = "ALLOW FROM (DEVICE VISIBILITY)") {
            OneUiCard(isOneUi = oneUiThemeEnabled) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(bottom = 14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(OneUiTileShape)
                                .background(OneUiTileOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Who can discover and share with your device:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    VisibilityMode.entries.forEach { mode ->
                        val isSelected = visibilityMode == mode && !isTempActive
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { UserSettings.setVisibilityMode(mode) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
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
                            Text(
                                text = "Allow for 10 minutes",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
        }

        // Section 3: Theme & Appearance
        OneUiSectionGroup(categoryTitle = "THEME & STYLING") {
            OneUiCard(isOneUi = oneUiThemeEnabled) {
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Create,
                    tileColor = OneUiTilePurple,
                    title = "Samsung One UI Theme",
                    subtitle = "Apply Samsung One UI 6/7 squircle tiles & glass shine",
                    checked = oneUiThemeEnabled,
                    onCheckedChange = { UserSettings.setOneUiThemeEnabled(it) }
                )
            }
        }

        // Section 4: Display Sections
        OneUiSectionGroup(categoryTitle = "MAIN SCREEN SECTIONS") {
            OneUiCard(isOneUi = oneUiThemeEnabled) {
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Info,
                    tileColor = OneUiTileBlue,
                    title = "Show Device Details",
                    subtitle = "Display status card with device name & local IP",
                    checked = showDeviceDetails,
                    onCheckedChange = { UserSettings.setShowDeviceDetails(it) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 72.dp, end = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Share,
                    tileColor = OneUiTileGreen,
                    title = "Show Nearby Devices",
                    subtitle = "Display list of nearby Wi-Fi & Bluetooth devices",
                    checked = showNearbyDevices,
                    onCheckedChange = { UserSettings.setShowNearbyDevices(it) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 72.dp, end = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                OneUiSquircleSwitchRow(
                    icon = Icons.Default.Lock,
                    tileColor = OneUiTileTeal,
                    title = "Show Recent Received Items",
                    subtitle = "Display recent transfers section on main screen",
                    checked = showRecents,
                    onCheckedChange = { UserSettings.setShowRecents(it) }
                )
            }
        }
    }
}

@Composable
private fun OneUiSectionGroup(
    categoryTitle: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = categoryTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)
        )
        content()
    }
}

@Composable
private fun OneUiSquircleSwitchRow(
    icon: ImageVector,
    tileColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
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
            // Samsung One UI Vibrant Squircle Icon Tile
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(OneUiTileShape)
                    .background(tileColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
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
