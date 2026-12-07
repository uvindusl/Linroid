package com.uvindu.linroid.ui.features

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.ui.components.GroupedListItem
import com.uvindu.linroid.ui.theme.LinroidTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsUi(
    device: Device,
    phoneName: String = "Android",
    phoneId: String = "—",
    tailscaleIp: String? = null,
    dynamicColorEnabled: Boolean = true,
    onDynamicColorChange: (Boolean) -> Unit = {},
    onTailscaleIpChange: (String) -> Unit = {},
    onDistroChange: (DistroTypes) -> Unit = {},
    onUnpair: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showDistroSheet by remember { mutableStateOf(false) }
    var showTailscaleDialog by remember { mutableStateOf(false) }
    var showUnpairDialog by remember { mutableStateOf(false) }
    var notificationMirrorEnabled by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationMirrorEnabled = NotificationManagerCompat
                    .getEnabledListenerPackages(context)
                    .contains(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Appearance & Notifications section
        item {
            SettingsSwitchRow(
                title = "Dynamic Color",
                subtitle = "Match Android wallpaper palette (Android 12+)",
                icon = Icons.Rounded.Star,
                badgeColor = Color(0xFFD5B8FF),
                iconTint = Color(0xFF3E1878),
                checked = dynamicColorEnabled,
                onCheckedChange = onDynamicColorChange,
                isFirst = true,
                isLast = false
            )
        }
        item {
            GroupedListItem(
                title = "Notification Mirroring",
                subtitle = if (notificationMirrorEnabled) {
                    "Enabled — forwarding notifications to Linux"
                } else {
                    "Tap to allow Notification Access in Settings"
                },
                icon = Icons.Rounded.Notifications,
                badgeColor = Color(0xFFFFD8A8),
                iconTint = Color(0xFF5D3200),
                isFirst = false,
                isLast = true,
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            )
        }

        // Connected laptop section
        item {
            androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
        }
        item {
            GroupedListItem(
                title = "Linux Distro",
                subtitle = "Current: ${(device.linuxDistro ?: DistroTypes.Omarchy).name}",
                icon = Icons.Rounded.Edit,
                badgeColor = Color(0xFFA7D8FF),
                iconTint = Color(0xFF003B64),
                isFirst = true,
                isLast = false,
                onClick = { showDistroSheet = true }
            )
        }
        item {
            GroupedListItem(
                title = "Tailscale IP",
                subtitle = tailscaleIp?.let { "Fallback: $it" } ?: "Tap to add 100.x.y.z for remote access",
                icon = Icons.Rounded.Info,
                badgeColor = Color(0xFFDAE9A6),
                iconTint = Color(0xFF334400),
                isFirst = false,
                isLast = false,
                onClick = { showTailscaleDialog = true }
            )
        }
        item {
            GroupedListItem(
                title = "Unpair & Reset Setup",
                subtitle = "Disconnect from ${device.name}",
                icon = Icons.Rounded.Close,
                badgeColor = Color(0xFFFFC8D8),
                iconTint = Color(0xFF66102F),
                isFirst = false,
                isLast = true,
                onClick = { showUnpairDialog = true }
            )
        }

        // This phone section
        item {
            androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
        }
        item {
            GroupedListItem(
                title = phoneName,
                subtitle = "ID: $phoneId",
                icon = Icons.Rounded.Info,
                badgeColor = Color(0xFFB5F0D2),
                iconTint = Color(0xFF00452B),
                isFirst = true,
                isLast = true,
                onClick = {}
            )
        }
    }

    if (showDistroSheet) {
        ModalBottomSheet(onDismissRequest = { showDistroSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Select Linux Distro",
                    style = MaterialTheme.typography.headlineSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DistroTypes.entries.forEach { distro ->
                        val selected = (device.linuxDistro ?: DistroTypes.Omarchy) == distro
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onDistroChange(distro)
                                showDistroSheet = false
                            },
                            label = { Text(distro.name) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null) }
                            } else null
                        )
                    }
                }
            }
        }
    }

    if (showTailscaleDialog) {
        var ipInput by remember { mutableStateOf(tailscaleIp.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showTailscaleDialog = false },
            title = { Text("Tailscale IP") },
            text = {
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text("Laptop Tailscale IP") },
                    placeholder = { Text("100.x.y.z") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTailscaleIpChange(ipInput)
                        showTailscaleDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTailscaleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showUnpairDialog) {
        AlertDialog(
            onDismissRequest = { showUnpairDialog = false },
            title = { Text("Unpair ${device.name}?") },
            text = {
                Text("This will remove the saved laptop from Linroid and return to the setup screen.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnpairDialog = false
                        onUnpair()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Unpair")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnpairDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeColor: Color,
    iconTint: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isFirst: Boolean,
    isLast: Boolean
) {
    val topRadius = if (isFirst) 24.dp else 6.dp
    val bottomRadius = if (isLast) 24.dp else 6.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )

    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = badgeColor
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsUiPreview() {
    LinroidTheme {
        SettingsUi(
            device = Device(
                id = "omarchy-1",
                name = "HP Laptop 15",
                deviceType = DeviceType.LAPTOP,
                linuxDistro = DistroTypes.Omarchy,
                ipAddress = "192.168.1.42",
                isReachable = true,
                isPaired = true
            )
        )
    }
}
