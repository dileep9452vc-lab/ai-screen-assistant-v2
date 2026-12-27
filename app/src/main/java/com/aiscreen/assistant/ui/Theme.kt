package com.aiscreen.assistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val BgCharcoal = Color(0xFF080A0F)
val SurfaceGraphite = Color(0xFF11151E)
val SurfaceElevated = Color(0xFF191F2C)
val BorderHairline = Color(0xFF232B3B)
val AccentBlue = Color(0xFF38BDF8)
val AccentViolet = Color(0xFF8B5CF6)
val AccentEmerald = Color(0xFF22C55E)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF8E9AAF)

private val AssistantColors = darkColorScheme(
    primary = AccentBlue,
    secondary = AccentViolet,
    background = BgCharcoal,
    surface = SurfaceGraphite,
    surfaceVariant = SurfaceElevated,
    outline = BorderHairline,
    onPrimary = Color(0xFF071019),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted
)

@Composable
fun AssistantTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AssistantColors, content = content)
}

@Composable
fun BrandLogoMark(size: Dp = 36.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF131B2C), Color(0xFF0D111A)),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(w * 0.26f, h * 0.26f)
        )
        drawRoundRect(
            color = BorderHairline,
            cornerRadius = CornerRadius(w * 0.26f, h * 0.26f),
            style = Stroke(width = w * 0.03f)
        )

        val inset = w * 0.22f
        val arm = w * 0.16f
        val stroke = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val corners = Path().apply {
            moveTo(inset, inset + arm); lineTo(inset, inset); lineTo(inset + arm, inset)
            moveTo(w - inset - arm, inset); lineTo(w - inset, inset); lineTo(w - inset, inset + arm)
            moveTo(w - inset, h - inset - arm); lineTo(w - inset, h - inset); lineTo(w - inset - arm, h - inset)
            moveTo(inset + arm, h - inset); lineTo(inset, h - inset); lineTo(inset, h - inset - arm)
        }
        drawPath(corners, color = AccentBlue, style = stroke)

        val cx = w / 2f
        val cy = h / 2f
        val outer = w * 0.21f
        val inner = w * 0.07f
        val spark = Path().apply {
            moveTo(cx, cy - outer)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + outer, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + outer)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - outer, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(
            spark,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF0F9FF), AccentBlue, AccentViolet),
                center = Offset(cx, cy),
                radius = outer * 1.2f
            )
        )
    }
}