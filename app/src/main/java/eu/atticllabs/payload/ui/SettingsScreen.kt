package eu.atticllabs.payload.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.oneuiproject.oneui.compose.components.OneUiCard
import dev.oneuiproject.oneui.compose.components.OneUiContainedButton
import dev.oneuiproject.oneui.compose.components.OneUiDivider
import dev.oneuiproject.oneui.compose.components.OneUiListRow
import dev.oneuiproject.oneui.compose.components.OneUiNeutralButton
import dev.oneuiproject.oneui.compose.components.OneUiRadioButton
import dev.oneuiproject.oneui.compose.components.OneUiSeparator
import dev.oneuiproject.oneui.compose.components.OneUiSwitch
import dev.oneuiproject.oneui.compose.theme.LocalOneUiPalette
import dev.oneuiproject.oneui.compose.theme.OneUiTypography
import eu.atticllabs.payload.data.UserSettings
import eu.atticllabs.payload.data.VisibilityMode

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
) {
    val palette = LocalOneUiPalette.current
    val popupsEnabled by UserSettings.popupsEnabled.collectAsState()
    val directOpenLinks by UserSettings.directOpenLinks.collectAsState()
    val visibilityMode by UserSettings.visibilityMode.collectAsState()
    val showRecents by UserSettings.showRecents.collectAsState()
    val showNearbyDevices by UserSettings.showNearbyDevices.collectAsState()
    val showDeviceDetails by UserSettings.showDeviceDetails.collectAsState()
    val tempVisibilityEndTime by UserSettings.tempVisibilityEndTime.collectAsState()
    val oneUiThemeEnabled by UserSettings.oneUiThemeEnabled.collectAsState()

    val isTempActive = tempVisibilityEndTime > System.currentTimeMillis()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OneUiSeparator("Transfers & Links")
        OneUiCard {
            OneUiListRow(
                title = "Enable transfer popups",
                subtitle = "Show prompt dialog on incoming files and links",
                showBottomDivider = true,
                onClick = { UserSettings.setPopupsEnabled(!popupsEnabled) },
                trailing = {
                    OneUiSwitch(
                        checked = popupsEnabled,
                        onCheckedChange = { UserSettings.setPopupsEnabled(it) },
                        contentDescription = "Enable transfer popups",
                    )
                },
            )
            OneUiListRow(
                title = "Directly open received links",
                subtitle = "Automatically open incoming URLs in browser",
                onClick = { UserSettings.setDirectOpenLinks(!directOpenLinks) },
                trailing = {
                    OneUiSwitch(
                        checked = directOpenLinks,
                        onCheckedChange = { UserSettings.setDirectOpenLinks(it) },
                        contentDescription = "Directly open received links",
                    )
                },
            )
        }

        OneUiSeparator("Device Visibility")
        OneUiCard {
            Text(
                text = "Who can discover and share with your device",
                style = OneUiTypography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )

            VisibilityMode.entries.forEachIndexed { index, mode ->
                val isSelected = visibilityMode == mode && !isTempActive
                OneUiListRow(
                    title = mode.label,
                    subtitle = mode.description,
                    showBottomDivider = index < VisibilityMode.entries.lastIndex,
                    onClick = { UserSettings.setVisibilityMode(mode) },
                    trailing = {
                        OneUiRadioButton(
                            selected = isSelected,
                            onClick = { UserSettings.setVisibilityMode(mode) },
                            contentDescription = mode.label,
                        )
                    },
                )
            }

            OneUiDivider(modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Allow for 10 minutes",
                        style = OneUiTypography.titleMedium,
                        color = palette.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isTempActive) {
                            "Active · Visible to Everyone for 10 min"
                        } else {
                            "Temporarily open visibility to Everyone"
                        },
                        style = OneUiTypography.bodySmall,
                        color = if (isTempActive) palette.accent else palette.textSecondary,
                    )
                }

                if (isTempActive) {
                    OneUiNeutralButton(
                        onClick = { UserSettings.enableTemporaryVisibilityFor10Min() },
                    ) {
                        Text("Renew 10m")
                    }
                } else {
                    OneUiContainedButton(
                        onClick = { UserSettings.enableTemporaryVisibilityFor10Min() },
                    ) {
                        Text("Enable")
                    }
                }
            }
        }

        OneUiSeparator("Appearance")
        OneUiCard {
            OneUiListRow(
                title = "One UI Design",
                subtitle = "Use Samsung One UI 9.5 (SESL9) theme & floating navigation",
                onClick = { UserSettings.setOneUiThemeEnabled(!oneUiThemeEnabled) },
                trailing = {
                    OneUiSwitch(
                        checked = oneUiThemeEnabled,
                        onCheckedChange = { UserSettings.setOneUiThemeEnabled(it) },
                        contentDescription = "One UI Design",
                    )
                },
            )
        }

        OneUiSeparator("Main Screen Sections")
        OneUiCard {
            OneUiListRow(
                title = "Show device details",
                subtitle = "Display status card with device name & local IP",
                showBottomDivider = true,
                onClick = { UserSettings.setShowDeviceDetails(!showDeviceDetails) },
                trailing = {
                    OneUiSwitch(
                        checked = showDeviceDetails,
                        onCheckedChange = { UserSettings.setShowDeviceDetails(it) },
                        contentDescription = "Show device details",
                    )
                },
            )
            OneUiListRow(
                title = "Show nearby devices",
                subtitle = "Display list of nearby Wi-Fi & Bluetooth devices",
                showBottomDivider = true,
                onClick = { UserSettings.setShowNearbyDevices(!showNearbyDevices) },
                trailing = {
                    OneUiSwitch(
                        checked = showNearbyDevices,
                        onCheckedChange = { UserSettings.setShowNearbyDevices(it) },
                        contentDescription = "Show nearby devices",
                    )
                },
            )
            OneUiListRow(
                title = "Show recent received items",
                subtitle = "Display recent transfers section on Share tab",
                onClick = { UserSettings.setShowRecents(!showRecents) },
                trailing = {
                    OneUiSwitch(
                        checked = showRecents,
                        onCheckedChange = { UserSettings.setShowRecents(it) },
                        contentDescription = "Show recent received items",
                    )
                },
            )
        }
    }
}
