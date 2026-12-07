package com.uvindu.linroid.ui.features

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import com.uvindu.linroid.ui.components.core.LinroidCard
import com.uvindu.linroid.ui.components.core.LinroidPill
import com.uvindu.linroid.ui.components.core.LinroidPrimaryButton
import com.uvindu.linroid.ui.theme.LinroidTheme

@Composable
fun ConnectionUI(
    devices: List<Device> = emptyList(),
    onRefresh: () -> Unit = {},
    onProbeIp: (String) -> Unit = {},
    onPairDevice: (Device) -> Unit = {},
    onContinue: (Device) -> Unit = {}
) {
    var showIpDialog by remember { mutableStateOf(false) }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    val pairedDevice = devices.firstOrNull { it.isPaired }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .offset { IntOffset(0, ((1f - entrance.value) * 24).toInt()) }
                    .graphicsLayer { alpha = entrance.value },
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinroidPill(
                        text = "Step 2 of 3",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(onClick = { showIpDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Tailscale or manual IP")
                        }
                        FilledTonalIconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan for devices")
                        }
                    }
                }

                Text(
                    text = "Connect Laptop",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "Make sure KDE Connect is running on your Linux PC on the same Wi-Fi, then tap Pair and accept on Linux.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AnimatedContent(
                    targetState = devices.isEmpty(),
                    transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                    label = "devices_list_state"
                ) { isEmpty ->
                    if (isEmpty) {
                        LinroidCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Scanning Wi-Fi…",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Tap the refresh button if your laptop doesn't appear.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(devices, key = { it.id }) { device ->
                                DeviceConnectionCard(
                                    device = device,
                                    onPair = { onPairDevice(device) }
                                )
                            }
                        }
                    }
                }
            }

            LinroidPrimaryButton(
                text = if (pairedDevice != null) "Continue" else "Pair a Laptop to Continue",
                enabled = pairedDevice != null,
                onClick = { pairedDevice?.let(onContinue) }
            )
        }
    }

    if (showIpDialog) {
        var ipInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showIpDialog = false },
            title = { Text("Connect by IP / Tailscale") },
            text = {
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    label = { Text("Tailscale or LAN IP") },
                    placeholder = { Text("100.x.y.z") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onProbeIp(ipInput)
                        showIpDialog = false
                    }
                ) {
                    Text("Scan IP")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIpDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DeviceConnectionCard(
    device: Device,
    onPair: () -> Unit
) {
    val cardColor by animateColorAsState(
        targetValue = if (device.isPaired) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(350),
        label = "device_pair_card_color"
    )

    LinroidCard(containerColor = cardColor) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${device.deviceType.name.lowercase().replaceFirstChar { it.uppercase() }} • ${device.ipAddress}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedContent(
                targetState = device.isPaired,
                transitionSpec = {
                    (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut())
                },
                label = "pair_button_state"
            ) { paired ->
                if (paired) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Paired",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Paired",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onPair,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Pair")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ConnectionUIPreview() {
    LinroidTheme {
        ConnectionUI(
            devices = listOf(
                Device("1", "Arch Laptop", DeviceType.LAPTOP, ipAddress = "192.168.1.42", isPaired = false),
                Device("2", "Workstation", DeviceType.DESKTOP, ipAddress = "192.168.1.88", isPaired = true)
            )
        )
    }
}
