package com.uvindu.linroid.ui.features

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.MprisState
import com.uvindu.linroid.model.RunCommand
import com.uvindu.linroid.ui.components.GroupedListItem
import com.uvindu.linroid.ui.components.sheets.ClipboardSyncSheet
import com.uvindu.linroid.ui.components.sheets.MediaControlSheet
import com.uvindu.linroid.ui.components.sheets.RemoteInputSheet
import com.uvindu.linroid.ui.components.sheets.RunCommandsSheet
import com.uvindu.linroid.ui.components.sheets.ShareFilesSheet
import com.uvindu.linroid.ui.components.sheets.SystemMenuSheet
import com.uvindu.linroid.ui.theme.LinroidTheme

private data class QuickActionEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badgeColor: Color,
    val iconTint: Color
)

private val quickActions = listOf(
    QuickActionEntry(
        id = "ping",
        title = "Ping Laptop",
        subtitle = "Send an instant desktop notification",
        icon = Icons.Rounded.Notifications,
        badgeColor = Color(0xFFD5B8FF),
        iconTint = Color(0xFF3E1878)
    ),
    QuickActionEntry(
        id = "clipboard",
        title = "Clipboard Sync",
        subtitle = "Send or receive copied text & URLs",
        icon = Icons.AutoMirrored.Rounded.Send,
        badgeColor = Color(0xFFA7D8FF),
        iconTint = Color(0xFF003B64)
    ),
    QuickActionEntry(
        id = "share",
        title = "Share Files & Links",
        subtitle = "Send files, photos, or URLs to Linux",
        icon = Icons.Rounded.Share,
        badgeColor = Color(0xFFDAE9A6),
        iconTint = Color(0xFF334400)
    ),
    QuickActionEntry(
        id = "remote",
        title = "Remote Input",
        subtitle = "Control mouse cursor and keyboard",
        icon = Icons.Rounded.Edit,
        badgeColor = Color(0xFFFFD8A8),
        iconTint = Color(0xFF5D3200)
    ),
    QuickActionEntry(
        id = "media",
        title = "Media Controls",
        subtitle = "Play, pause, and adjust volume (MPRIS)",
        icon = Icons.Rounded.PlayArrow,
        badgeColor = Color(0xFFB5F0D2),
        iconTint = Color(0xFF00452B)
    ),
    QuickActionEntry(
        id = "commands",
        title = "Run Commands",
        subtitle = "Trigger custom Linux shell commands",
        icon = Icons.Rounded.Settings,
        badgeColor = Color(0xFFFFC8D8),
        iconTint = Color(0xFF66102F)
    ),
    QuickActionEntry(
        id = "system",
        title = "System Power",
        subtitle = "Lock, suspend, hibernate, reboot, shutdown",
        icon = Icons.Rounded.Lock,
        badgeColor = Color(0xFFD5B8FF),
        iconTint = Color(0xFF3E1878)
    )
)

@Composable
fun QuickActionUi(
    remoteClipboard: String? = null,
    mprisState: MprisState = MprisState(),
    runCommands: List<RunCommand> = emptyList(),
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
    onFeatureClick: (String) -> Unit = {}
) {
    var showClipboardSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showRemoteSheet by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }
    var showCommandsSheet by remember { mutableStateOf(false) }
    var showSystemSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        itemsIndexed(quickActions, key = { _, item -> item.id }) { index, item ->
            GroupedListItem(
                title = item.title,
                subtitle = item.subtitle,
                icon = item.icon,
                badgeColor = item.badgeColor,
                iconTint = item.iconTint,
                isFirst = index == 0,
                isLast = index == quickActions.lastIndex,
                onClick = {
                    when (item.id) {
                        "ping" -> onPing()
                        "clipboard" -> showClipboardSheet = true
                        "share" -> showShareSheet = true
                        "remote" -> showRemoteSheet = true
                        "media" -> {
                            onOpenMedia()
                            showMediaSheet = true
                        }
                        "commands" -> {
                            onOpenCommands()
                            showCommandsSheet = true
                        }
                        "system" -> {
                            onOpenCommands()
                            showSystemSheet = true
                        }
                        else -> onFeatureClick(item.title)
                    }
                }
            )
        }
    }

    if (showClipboardSheet) {
        ClipboardSyncSheet(
            remoteClipboard = remoteClipboard,
            onDismiss = { showClipboardSheet = false },
            onSendClipboard = {
                onSendClipboard(it)
                showClipboardSheet = false
            },
            onSendTextOrUrl = {
                onSendTextOrUrl(it)
                showClipboardSheet = false
            }
        )
    }

    if (showShareSheet) {
        ShareFilesSheet(
            onDismiss = { showShareSheet = false },
            onPickFile = { uri ->
                onSendFile(uri)
                showShareSheet = false
            },
            onSendUrl = { url ->
                onSendTextOrUrl(url)
                showShareSheet = false
            }
        )
    }

    if (showRemoteSheet) {
        RemoteInputSheet(
            onDismiss = { showRemoteSheet = false },
            onMouseMove = onMouseMove,
            onMouseClick = onMouseClick,
            onMouseScroll = onMouseScroll,
            onSendText = onSendRemoteText,
            onSpecialKey = onSendSpecialKey
        )
    }

    if (showMediaSheet) {
        MediaControlSheet(
            mprisState = mprisState,
            onDismiss = { showMediaSheet = false },
            onRefreshPlayers = onOpenMedia,
            onSelectPlayer = onSelectMprisPlayer,
            onAction = onMprisAction,
            onVolumeChange = onMprisVolumeChange
        )
    }

    if (showCommandsSheet) {
        RunCommandsSheet(
            commands = runCommands,
            onDismiss = { showCommandsSheet = false },
            onRefresh = onOpenCommands,
            onRunCommand = onRunCommand
        )
    }

    if (showSystemSheet) {
        SystemMenuSheet(
            commands = runCommands,
            onDismiss = { showSystemSheet = false },
            onRefresh = onOpenCommands,
            onRunCommand = onRunCommand
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QuickActionUiPreview() {
    LinroidTheme {
        QuickActionUi()
    }
}
