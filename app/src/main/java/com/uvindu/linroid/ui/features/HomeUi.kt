package com.uvindu.linroid.ui.features

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.model.MprisState
import com.uvindu.linroid.model.RunCommand
import com.uvindu.linroid.ui.components.BottomBar
import com.uvindu.linroid.ui.components.DistroAsciiArt
import com.uvindu.linroid.ui.components.core.LinroidPill
import com.uvindu.linroid.ui.theme.LinroidTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeUi(
    device: Device,
    phoneName: String = "Android",
    phoneId: String = "—",
    tailscaleIp: String? = null,
    dynamicColorEnabled: Boolean = true,
    remoteClipboard: String? = null,
    mprisState: MprisState = MprisState(),
    runCommands: List<RunCommand> = emptyList(),
    onRefresh: () -> Unit = {},
    onPing: () -> Unit = {},
    onSendClipboard: (String) -> Unit = {},
    onSendTextOrUrl: (String) -> Unit = {},
    onSendFile: (Uri) -> Unit = {},
    onMouseMove: (Float, Float) -> Unit = { _, _ -> },
    onMouseClick: (String) -> Unit = {},
    onMouseScroll: (Float) -> Unit = {},
    onSendRemoteText: (String) -> Unit = {},
    onSendSpecialKey: (Int) -> Unit = {},
    onOpenMedia: () -> Unit = {},
    onSelectMprisPlayer: (String) -> Unit = {},
    onMprisAction: (String) -> Unit = {},
    onMprisVolumeChange: (Int) -> Unit = {},
    onOpenCommands: () -> Unit = {},
    onRunCommand: (RunCommand) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    onTailscaleIpChange: (String) -> Unit = {},
    onDistroChange: (DistroTypes) -> Unit = {},
    onUnpair: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(800)
            isRefreshing = false
        }
    }

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(device.id) {
        onRefresh()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when (pagerState.currentPage) {
                            1 -> "Quick Actions"
                            2 -> "Settings"
                            else -> "Linroid"
                        }
                    )
                },
            )
        },
        bottomBar = {
            BottomBar(
                selectedTab = pagerState.currentPage,
                onTabSelected = { page ->
                    coroutineScope.launch { pagerState.animateScrollToPage(page) }
                }
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { tab ->
            when (tab) {
                0 -> PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        isRefreshing = true
                        onRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    val distro = device.linuxDistro ?: DistroTypes.Omarchy
                    val deviceTypeLabel = device.deviceType.name.lowercase()
                        .replaceFirstChar { it.uppercase() }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .padding(bottom = 104.dp)
                            .offset { IntOffset(0, ((1f - entrance.value) * 24).toInt()) }
                            .graphicsLayer { alpha = entrance.value },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DistroAsciiArt(
                            distro = distro,
                            logoSize = 144.dp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        LinroidPill(
                            text = if (device.isReachable) "Connected" else "Offline",
                            containerColor = if (device.isReachable) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (device.isReachable) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Top spec card (rounded top, subtle bottom)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(
                                topStart = 24.dp,
                                topEnd = 24.dp,
                                bottomStart = 6.dp,
                                bottomEnd = 6.dp
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${distro.name} Linux",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "KDE Connect v7 • $deviceTypeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "IP: ${device.ipAddress}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        // Bottom split spec card (subtle top, rounded bottom)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                                bottomStart = 24.dp,
                                bottomEnd = 24.dp
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpecHalfBatteryItem(
                                    batteryLevel = device.batteryLevel,
                                    isCharging = device.isCharging,
                                    modifier = Modifier.weight(1f)
                                )
                                VerticalDivider(
                                    modifier = Modifier.height(36.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                SpecHalfItem(
                                    icon = Icons.Rounded.Refresh,
                                    label = "Network",
                                    value = if (device.isReachable) "Wi-Fi Online" else "Offline",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = onPing,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ping Laptop", style = MaterialTheme.typography.labelLarge)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        FilledTonalButton(
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Quick Actions", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                1 -> QuickActionUi(
                    remoteClipboard = remoteClipboard,
                    mprisState = mprisState,
                    runCommands = runCommands,
                    onPing = onPing,
                    onSendClipboard = onSendClipboard,
                    onSendTextOrUrl = onSendTextOrUrl,
                    onSendFile = onSendFile,
                    onMouseMove = onMouseMove,
                    onMouseClick = onMouseClick,
                    onMouseScroll = onMouseScroll,
                    onSendRemoteText = onSendRemoteText,
                    onSendSpecialKey = onSendSpecialKey,
                    onOpenMedia = onOpenMedia,
                    onSelectMprisPlayer = onSelectMprisPlayer,
                    onMprisAction = onMprisAction,
                    onMprisVolumeChange = onMprisVolumeChange,
                    onOpenCommands = onOpenCommands,
                    onRunCommand = onRunCommand
                )

                else -> SettingsUi(
                    device = device,
                    phoneName = phoneName,
                    phoneId = phoneId,
                    tailscaleIp = tailscaleIp,
                    dynamicColorEnabled = dynamicColorEnabled,
                    onDynamicColorChange = onDynamicColorChange,
                    onTailscaleIpChange = onTailscaleIpChange,
                    onDistroChange = onDistroChange,
                    onUnpair = onUnpair
                )
            }
        }
    }
}

@Composable
private fun SpecHalfBatteryItem(
    batteryLevel: Int?,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val boltColor = MaterialTheme.colorScheme.tertiary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "Battery",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = batteryLevel?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                AnimatedVisibility(visible = batteryLevel != null && isCharging) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Canvas(modifier = Modifier.size(14.dp)) {
                            val w = size.width
                            val h = size.height
                            val bolt = Path().apply {
                                moveTo(w * 0.58f, h * 0.05f)
                                lineTo(w * 0.18f, h * 0.56f)
                                lineTo(w * 0.48f, h * 0.56f)
                                lineTo(w * 0.38f, h * 0.95f)
                                lineTo(w * 0.84f, h * 0.42f)
                                lineTo(w * 0.54f, h * 0.42f)
                                close()
                            }
                            drawPath(path = bolt, color = boltColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecHalfItem(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeUiPreview() {
    LinroidTheme {
        HomeUi(
            device = Device(
                id = "omarchy-1",
                name = "HP Laptop 15",
                deviceType = DeviceType.LAPTOP,
                linuxDistro = DistroTypes.Omarchy,
                ipAddress = "192.168.1.42",
                isReachable = true,
                isPaired = true,
                batteryLevel = 84,
                isCharging = true
            )
        )
    }
}
