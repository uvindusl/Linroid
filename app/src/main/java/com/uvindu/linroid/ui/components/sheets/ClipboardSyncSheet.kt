package com.uvindu.linroid.ui.components.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.ui.components.core.LinroidCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipboardSyncSheet(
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
                    } else {
                        inputText = "Phone clipboard is empty"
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
