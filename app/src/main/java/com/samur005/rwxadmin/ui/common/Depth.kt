package com.samur005.rwxadmin.ui.common

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.samur005.rwxadmin.ui.theme.Mantine

/** Depth design system: layered navy backdrop, glass cards, gradient accents, glow. */
object Depth {
    val cardShape = RoundedCornerShape(22.dp)
    val tileShape = RoundedCornerShape(20.dp)
    val accent = Brush.linearGradient(listOf(Mantine.mintLight, Mantine.mint, Color(0xFF0FA5B8)))
    val accentColors = listOf(Mantine.mintLight, Mantine.mint, Color(0xFF0FA5B8))

    @Composable fun isDark() = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
}

/** Full-screen background: vertical navy gradient with soft mint / indigo light blobs. */
@Composable
fun AppBackdrop(content: @Composable BoxScope.() -> Unit) {
    val dark = Depth.isDark()
    val base = if (dark) listOf(Color(0xFF0B1324), Color(0xFF060B18), Mantine.navy) else listOf(Color(0xFFF4FBFA), Color(0xFFEAF2F7), Color(0xFFE3ECF4))
    val glowA = if (dark) Mantine.mint.copy(alpha = 0.16f) else Mantine.mint.copy(alpha = 0.18f)
    val glowB = if (dark) Color(0xFF4F46E5).copy(alpha = 0.14f) else Color(0xFF6366F1).copy(alpha = 0.10f)
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(base))
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(glowA, Color.Transparent), center = Offset(size.width * 0.92f, size.height * 0.04f), radius = size.width * 0.85f),
                    radius = size.width * 0.85f, center = Offset(size.width * 0.92f, size.height * 0.04f))
                drawCircle(Brush.radialGradient(listOf(glowB, Color.Transparent), center = Offset(size.width * 0.05f, size.height * 0.78f), radius = size.width * 0.9f),
                    radius = size.width * 0.9f, center = Offset(size.width * 0.05f, size.height * 0.78f))
            },
        content = content,
    )
}

/** Glass surface: translucent fill with top highlight (inner glow), hairline gradient border and a soft colored shadow. */
fun Modifier.glass(shape: Shape = Depth.cardShape, elevation: Dp = 10.dp, glow: Color = Mantine.mint, tint: Color? = null): Modifier = composed {
    val dark = Depth.isDark()
    val fill = if (dark) listOf((tint ?: Color(0xFF16233A)).copy(alpha = 0.92f), Color(0xFF0D1626).copy(alpha = 0.94f))
    else listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF5FAFB).copy(alpha = 0.96f))
    val border = if (dark) Brush.linearGradient(listOf(glow.copy(alpha = 0.40f), Color.White.copy(alpha = 0.06f), glow.copy(alpha = 0.12f)))
    else Brush.linearGradient(listOf(glow.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.05f)))
    this
        .shadow(elevation, shape, clip = false, ambientColor = glow.copy(alpha = if (dark) 0.30f else 0.20f), spotColor = glow.copy(alpha = if (dark) 0.40f else 0.25f))
        .clip(shape)
        .background(Brush.verticalGradient(fill))
        .drawBehind {
            // inner glow along the top edge
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.5f), Color.Transparent), endY = size.height * 0.45f))
        }
        .border(BorderStroke(1.dp, border), shape)
}

/** Scale-down press feedback. */
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "press")
    scale(s)
}

/** Clickable with press scale + ripple. */
fun Modifier.pressClick(onClick: () -> Unit): Modifier = composed {
    val i = remember { MutableInteractionSource() }
    pressScale(i).clickable(interactionSource = i, indication = androidx.compose.material3.ripple(), onClick = onClick)
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, shape: Shape = Depth.cardShape, glow: Color = Mantine.mint, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val i = remember { MutableInteractionSource() }
    var m = modifier
    if (onClick != null) m = m.pressScale(i)
    m = m.glass(shape, glow = glow)
    if (onClick != null) m = m.clickable(interactionSource = i, indication = androidx.compose.material3.ripple(), onClick = onClick)
    Column(m, content = content)
}

/** Icon inside a gradient circle with glow. */
@Composable
fun IconBadge(icon: ImageVector, color: Color = Mantine.mint, size: Dp = 40.dp) {
    Box(
        Modifier.size(size)
            .shadow(8.dp, CircleShape, ambientColor = color.copy(alpha = 0.6f), spotColor = color.copy(alpha = 0.7f))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.55f))), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color(0xFF04111A), modifier = Modifier.size(size * 0.5f)) }
}

/** Status dot with a soft halo; optional pulse (use sparingly). */
@Composable
fun GlowDot(color: Color, size: Dp = 10.dp, pulse: Boolean = false) {
    val a = if (pulse) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "a").value
    } else 0.38f
    Canvas(Modifier.size(size * 2.2f)) {
        val r = size.toPx() / 2
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = a), Color.Transparent), center = center, radius = r * 2.2f), radius = r * 2.2f)
        drawCircle(color, radius = r)
        drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.38f, center = Offset(center.x - r * 0.3f, center.y - r * 0.3f))
    }
}

/** Gradient progress ring. */
@Composable
fun GradientRing(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 10.dp, colors: List<Color> = Depth.accentColors, content: @Composable BoxScope.() -> Unit = {}) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "ring")
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val d = size.minDimension - w
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(w))
            drawArc(Brush.sweepGradient(colors + colors.first()), -90f, 360f * p, false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Gradient linear progress bar with glow. */
@Composable
fun GradientBar(progress: () -> Float, modifier: Modifier = Modifier, colors: List<Color>? = null) {
    val p by animateFloatAsState(progress().coerceIn(0f, 1f), tween(700), label = "bar")
    val cs = colors ?: if (p > 0.9f) listOf(Mantine.orange, Mantine.red) else Depth.accentColors
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(modifier.height(8.dp).clip(RoundedCornerShape(50)).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(cs)))
    }
}

/** Primary action button with mint gradient, glow and press effect. Same call shape as Material Button. */
@Composable
fun GradientButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val i = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier
            .pressScale(i)
            .defaultMinSize(minHeight = 48.dp)
            .shadow(if (enabled) 10.dp else 0.dp, shape, ambientColor = Mantine.mint.copy(alpha = 0.5f), spotColor = Mantine.mint.copy(alpha = 0.6f))
            .clip(shape)
            .background(Brush.horizontalGradient(Depth.accentColors.map { it.copy(alpha = alpha) }))
            .clickable(interactionSource = i, indication = androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color(0xFF02121A), LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)) { content() }
    }
}

/** ListItem placed on its own rounded glass card. Same parameters as Material ListItem. */
@Composable
fun GlassListItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    colors: ListItemColors? = null,
) {
    Box(Modifier.padding(horizontal = 12.dp, vertical = 5.dp).glass(Depth.tileShape, elevation = 6.dp)) {
        ListItem(
            headlineContent = headlineContent, overlineContent = overlineContent, supportingContent = supportingContent,
            leadingContent = leadingContent, trailingContent = trailingContent, modifier = modifier,
            colors = colors ?: ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

/** Section label with gradient accent bar. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 18.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(50)).background(Depth.accent))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = MaterialTheme.typography.labelMedium.letterSpacing * 1.6f), color = MaterialTheme.colorScheme.primary)
    }
}
