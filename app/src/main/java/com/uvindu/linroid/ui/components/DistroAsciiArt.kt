package com.uvindu.linroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.ui.theme.LinroidTheme

// Unicode Braille 2x4 dot bitmasks mapped to (col, row) inside a character cell
private val BRAILLE_DOTS = arrayOf(
    0x01 to (0 to 0),
    0x02 to (0 to 1),
    0x04 to (0 to 2),
    0x08 to (1 to 0),
    0x10 to (1 to 1),
    0x20 to (1 to 2),
    0x40 to (0 to 3),
    0x80 to (1 to 3)
)

@Composable
fun DistroAsciiArt(
    distro: DistroTypes?,
    modifier: Modifier = Modifier,
    logoSize: Dp = 250.dp
) {
    val target = distro ?: DistroTypes.Omarchy
    val accent = Color(target.accentHex)
    val isPixelGrid = target.asciiArt.any { it == '█' || it in '\u2800'..'\u28FF' }

    Surface(
        modifier = modifier,
    ) {
        if (isPixelGrid) {
            val lines = target.asciiArt.lines()
            val rows = lines.size.coerceAtLeast(1)
            val cols = lines.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1

            Canvas(
                modifier = Modifier
                    .padding(12.dp)
                    .size(width = logoSize, height = logoSize * 0.88f)
            ) {
                val cellW = size.width / cols
                val cellH = size.height / rows
                lines.forEachIndexed { r, line ->
                    line.forEachIndexed { c, ch ->
                        when {
                            ch in '\u2800'..'\u28FF' -> {
                                val bits = ch.code - 0x2800
                                val dotW = cellW / 2f
                                val dotH = cellH / 4f
                                val radius = (minOf(dotW, dotH) * 0.45f).coerceAtLeast(0.8f)
                                for ((mask, pos) in BRAILLE_DOTS) {
                                    if ((bits and mask) != 0) {
                                        val cx = c * cellW + (pos.first + 0.5f) * dotW
                                        val cy = r * cellH + (pos.second + 0.5f) * dotH
                                        drawCircle(
                                            color = accent,
                                            radius = radius,
                                            center = Offset(cx, cy)
                                        )
                                    }
                                }
                            }
                            ch != ' ' -> {
                                drawRect(
                                    color = accent,
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .padding(12.dp)
                    .size(width = logoSize, height = logoSize * 0.88f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = target.asciiArt,
                    color = accent,
                    softWrap = false,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 6.5.sp,
                        lineHeight = 7.sp
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DistroAsciiArtPreview() {
    LinroidTheme {
        DistroAsciiArt(distro = DistroTypes.Ubuntu)
    }
}
