package com.uvindu.linroid.ui.features

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.ui.components.GroupedListItem
import com.uvindu.linroid.ui.components.core.LinroidCard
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
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionUi(
    remoteClipboard: String? = null,
    onPing: () -> Unit = {},
    onSendClipboard: (String) -> Unit = {},
    onSendTextOrUrl: (String) -> Unit = {},
    onFeatureClick: (String) -> Unit = {}
) {
    var showClipboardSheet by remember { mutableStateOf(false) }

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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClipboardSyncSheet(
    remoteClipboard: String?,
    onDismiss: () -> Unit,
    onSendClipboard: (String) -> Unit,
    onSendTextOrUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    var inputText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Clipboard & Text",
                style = MaterialTheme.typography.headlineSmall
            )

            FilledTonalButton(
                onClick = {
                    val clip = clipboardManager.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (!clip.isNullOrBlank()) {
                        onSendClipboard(clip)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Send Phone Clipboard to Linux")
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Text or https:// URL") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onSendClipboard(inputText) },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Set Clipboard")
                }
                Button(
                    onClick = { onSendTextOrUrl(inputText) },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Share / Open")
                }
            }

            if (!remoteClipboard.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                LinroidCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Latest from Linux",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = remoteClipboard,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3
                        )
                        FilledTonalButton(
                            onClick = {
                                clipboardManager.setPrimaryClip(
                                    ClipData.newPlainText("Linroid", remoteClipboard)
                                )
                                onDismiss()
                            }
                        ) {
                            Text("Copy to Phone")
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun QuickActionUiPreview() {
    LinroidTheme {
        QuickActionUi()
    }
}
