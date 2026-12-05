package com.uvindu.linroid.ui.components.sheets

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteInputSheet(
    onDismiss: () -> Unit,
    onMouseMove: (Float, Float) -> Unit,
    onMouseClick: (String) -> Unit,
    onMouseScroll: (Float) -> Unit,
    onSendText: (String) -> Unit,
    onSpecialKey: (Int) -> Unit
) {
    var keyText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Remote Input",
                style = MaterialTheme.typography.headlineSmall
            )

            // Touchpad surface
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onMouseMove(dragAmount.x * 1.4f, dragAmount.y * 1.4f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onMouseClick("singleclick") },
                            onDoubleTap = { onMouseClick("doubleclick") }
                        )
                    },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Drag to move • Tap to click",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mouse click & scroll buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onMouseClick("singleclick") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Left")
                }
                FilledTonalButton(
                    onClick = { onMouseClick("middleclick") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mid")
                }
                FilledTonalButton(
                    onClick = { onMouseClick("rightclick") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Right")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onMouseScroll(15f) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Scroll Up")
                }
                OutlinedButton(
                    onClick = { onMouseScroll(-15f) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Scroll Down")
                }
            }

            // Keyboard input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text("Type text") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = {
                        if (keyText.isNotEmpty()) {
                            onSendText(keyText)
                            keyText = ""
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send text")
                }
            }

            // Special keys
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSpecialKey(1) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Backspace")
                }
                OutlinedButton(
                    onClick = { onSpecialKey(12) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Enter")
                }
                OutlinedButton(
                    onClick = { onSpecialKey(20) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Esc")
                }
            }
        }
    }
}
