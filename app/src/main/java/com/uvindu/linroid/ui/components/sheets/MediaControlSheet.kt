package com.uvindu.linroid.ui.components.sheets

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.MprisState
import com.uvindu.linroid.ui.components.core.LinroidCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaControlSheet(
    mprisState: MprisState,
    onDismiss: () -> Unit,
    onRefreshPlayers: () -> Unit,
    onSelectPlayer: (String) -> Unit,
    onAction: (String) -> Unit,
    onVolumeChange: (Int) -> Unit
) {
    val activeVolume = if (mprisState.systemSinkName != null) mprisState.systemVolume else mprisState.volume
    var sliderVol by remember(activeVolume) { mutableFloatStateOf(activeVolume.toFloat()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Media Controls",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onRefreshPlayers) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh players")
                }
            }

            if (mprisState.players.isEmpty()) {
                LinroidCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("No Active Players", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Start playing music or video on your Linux PC (Spotify, VLC, browser), then tap refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mprisState.players.forEach { player ->
                        FilterChip(
                            selected = player == mprisState.selectedPlayer,
                            onClick = { onSelectPlayer(player) },
                            label = { Text(player) }
                        )
                    }
                }

                val albumBitmap = remember(mprisState.albumArtBytes) {
                    mprisState.albumArtBytes?.let { bytes ->
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }

                LinroidCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (albumBitmap != null) {
                            Image(
                                bitmap = albumBitmap,
                                contentDescription = "Album art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = mprisState.title.ifBlank { "Nothing Playing" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (mprisState.artist.isNotBlank()) {
                                Text(
                                    text = mprisState.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { onAction("Previous") },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous")
                    }

                    Button(
                        onClick = { onAction("PlayPause") },
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .weight(1f)
                    ) {
                        if (mprisState.isPlaying) {
                            PauseIcon(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (mprisState.isPlaying) "Pause" else "Play")
                    }

                    FilledTonalIconButton(
                        onClick = { onAction("Next") },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next")
                    }
                }
            }

            if (mprisState.players.isNotEmpty() || mprisState.systemSinkName != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (mprisState.systemSinkName != null) {
                                "System Volume"
                            } else {
                                "Player Volume"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "${sliderVol.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = sliderVol,
                        onValueChange = { sliderVol = it },
                        onValueChangeFinished = { onVolumeChange(sliderVol.toInt()) },
                        valueRange = 0f..100f
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseIcon(modifier: Modifier = Modifier) {
    val tint = LocalContentColor.current
    Canvas(modifier = modifier) {
        val barW = size.width * 0.26f
        val barH = size.height * 0.72f
        val top = (size.height - barH) / 2f
        val radius = CornerRadius(barW / 2f, barW / 2f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.2f, top),
            size = Size(barW, barH),
            cornerRadius = radius
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.54f, top),
            size = Size(barW, barH),
            cornerRadius = radius
        )
    }
}
