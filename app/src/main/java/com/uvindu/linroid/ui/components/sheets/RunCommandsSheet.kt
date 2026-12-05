package com.uvindu.linroid.ui.components.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.RunCommand
import com.uvindu.linroid.ui.components.GroupedListItem
import com.uvindu.linroid.ui.components.core.LinroidCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunCommandsSheet(
    commands: List<RunCommand>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onRunCommand: (RunCommand) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Run Commands",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh commands")
                }
            }

            if (commands.isEmpty()) {
                LinroidCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No Commands Configured", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Add commands in KDE Connect Settings -> Run Commands on your Linux PC, then tap refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(commands, key = { _, cmd -> cmd.key }) { index, cmd ->
                        GroupedListItem(
                            title = cmd.name,
                            subtitle = cmd.command,
                            icon = Icons.Rounded.PlayArrow,
                            badgeColor = Color(0xFFFFC8D8),
                            iconTint = Color(0xFF66102F),
                            isFirst = index == 0,
                            isLast = index == commands.lastIndex,
                            onClick = { onRunCommand(cmd) }
                        )
                    }
                }
            }
        }
    }
}
