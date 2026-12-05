package com.uvindu.linroid.ui.components.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.ui.theme.LinroidTheme

private val OMARCHY_ASCII = """
██████████████████████████████████████████████████████
██████████████████████████████████████████████████████
████                     ████                     ████
████                     ████                     ████
████    █████████████████████         ████████    ████
████    █████████████████████         ████████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████████████                              ████    ████
████████████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ████                              ████    ████
████    ██████████████████████████████████████    ████
████    ██████████████████████████████████████    ████
████                     ████                     ████
████                     ████                     ████
█████████████████████████████     ████████████████████
█████████████████████████████     ████████████████████
""".trimIndent()

@Composable
fun DistroAsciiArt(
    distro: DistroTypes?,
    modifier: Modifier = Modifier,
    logoSize: Dp = 300.dp
) {
    val (art, accent) = when (distro) {
        DistroTypes.Omarchy, null -> OMARCHY_ASCII to Color(0xFF66D3FF)
        DistroTypes.Arch -> OMARCHY_ASCII to Color(0xFF1793D1)
        DistroTypes.Ubuntu -> OMARCHY_ASCII to Color(0xFFE95420)
        DistroTypes.Debian -> OMARCHY_ASCII to Color(0xFFD70A53)
        DistroTypes.Fedora -> OMARCHY_ASCII to Color(0xFF51A2DA)
    }

    val lines = art.lines()
    val rows = lines.size.coerceAtLeast(1)
    val cols = lines.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1

    Surface(
        modifier = modifier,
    ) {
        Canvas(
            modifier = Modifier
                .padding(12.dp)
                .size(width = logoSize, height = logoSize * 0.88f)
        ) {
            val cellW = size.width / cols
            val cellH = size.height / rows
            lines.forEachIndexed { r, line ->
                line.forEachIndexed { c, ch ->
                    if (ch != ' ') {
                        drawRect(
                            color = accent,
                            topLeft = Offset(c * cellW, r * cellH),
                            // +0.5f overlap prevents subpixel seams between adjacent blocks
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DistroAsciiArtPreview() {
    LinroidTheme {
        DistroAsciiArt(distro = DistroTypes.Omarchy)
    }
}
