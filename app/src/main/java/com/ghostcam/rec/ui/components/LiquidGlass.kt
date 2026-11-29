package com.ghostcam.rec.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ghostcam.rec.R
import com.ghostcam.rec.ui.theme.LocalGlassTokens

@Composable
fun AuroraLiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (glass.isDark) {
            Image(
                painter = painterResource(id = R.drawable.img_liquid_glass_bg_1795846245018),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(28.dp) else Modifier)
            )
        }

        // Ambient liquid light orbs behind glass surfaces
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(56.dp) else Modifier)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = if (glass.isDark) 0.22f else 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.18f, size.height * 0.14f),
                            radius = size.width * 0.65f
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.18f, size.height * 0.14f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondary.copy(alpha = if (glass.isDark) 0.20f else 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.72f),
                            radius = size.width * 0.7f
                        ),
                        radius = size.width * 0.7f,
                        center = Offset(size.width * 0.85f, size.height * 0.72f)
                    )
                }
        )

        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tintColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassTokens.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fillBrush = if (tintColor != null) {
        Brush.linearGradient(
            colors = listOf(
                tintColor.copy(alpha = if (glass.isDark) 0.26f else 0.20f),
                glass.glassFillBottom
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(glass.glassFillTop, glass.glassFillBottom)
        )
    }
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.glassBorderStart, glass.glassBorderEnd)
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = true),
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (glass.isDark) 12.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = glass.pillGlow.copy(alpha = 0.18f)
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod),
        content = content
    )
}

@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val glass = LocalGlassTokens.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor.copy(alpha = if (glass.isDark) 0.28f else 0.18f)
        } else {
            if (glass.isDark) Color(0x28FFFFFF) else Color(0x80FFFFFF)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor.copy(alpha = 0.8f)
        } else {
            glass.glassBorderStart.copy(alpha = 0.45f)
        },
        label = "chipBorder"
    )
    val contentColor = if (selected) {
        if (glass.isDark) Color.White else accentColor
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor
        )
    }
}

data class FloatingNavTab(
    val routeKey: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun FloatingGlassNavBar(
    tabs: List<FloatingNavTab>,
    selectedRouteKey: String,
    onSelectTab: (FloatingNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(30.dp)
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            if (glass.isDark) Color(0xCC11192B) else Color(0xEBFFFFFF),
            if (glass.isDark) Color(0xB80A0F1D) else Color(0xD9EEF4FC)
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.glassBorderStart, glass.glassBorderEnd)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = glass.pillGlow.copy(alpha = 0.25f)
                )
                .clip(shape)
                .background(fillBrush)
                .border(1.dp, borderBrush, shape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab.routeKey == selectedRouteKey
                val pillAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "pillAlpha"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 0.96f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                    label = "iconScale"
                )
                val tintColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (glass.isDark) Color.White else MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "tabTint"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .testTag(tab.testTag)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (pillAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(pillAlpha)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            glass.pillGlow.copy(alpha = if (glass.isDark) 0.34f else 0.20f),
                                            MaterialTheme.colorScheme.secondary.copy(
                                                alpha = if (glass.isDark) 0.22f else 0.14f
                                            )
                                        )
                                    ),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = glass.pillGlow.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(24.dp)
                                )
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = tintColor,
                            modifier = Modifier.size((20 * iconScale).dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = tintColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PulsingRecordButton(
    isRecording: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = LocalGlassTokens.current.liveCrimson,
    idleColor: Color = MaterialTheme.colorScheme.primary
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recordPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 28.dp else 56.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "innerSize"
    )
    val innerRadius by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "innerRadius"
    )
    val ringColor by animateColorAsState(
        targetValue = if (isRecording) activeColor else idleColor,
        label = "ringColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(98.dp)
    ) {
        if (isRecording) {
            Box(
                modifier = Modifier
                    .size((78f * pulseScale).dp)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = pulseAlpha))
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(78.dp)
                .shadow(16.dp, CircleShape, spotColor = ringColor)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x55FFFFFF),
                            Color(0x18FFFFFF)
                        )
                    )
                )
                .border(2.dp, ringColor.copy(alpha = 0.9f), CircleShape)
                .clickable(enabled = !isBusy, onClick = onClick)
        ) {
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .clip(RoundedCornerShape(innerRadius))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                ringColor,
                                ringColor.copy(alpha = 0.82f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun GlassEqualizerVisualizer(
    bars: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val emerald = LocalGlassTokens.current.emeraldLive

    val animatedBars = bars.mapIndexed { idx, value ->
        val animated by animateFloatAsState(
            targetValue = if (isActive) value.coerceIn(0.08f, 1f) else 0.08f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
            label = "bar_$idx"
        )
        animated
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        val count = animatedBars.size.coerceAtLeast(1)
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
        val maxH = size.height

        animatedBars.forEachIndexed { index, level ->
            val barH = (maxH * level).coerceAtLeast(10.dp.toPx())
            val x = index * (barWidth + gap)
            val y = (maxH - barH) / 2f

            val barBrush = if (isActive) {
                Brush.verticalGradient(
                    colors = listOf(emerald, primary, secondary),
                    startY = y,
                    endY = y + barH
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.25f),
                        secondary.copy(alpha = 0.15f)
                    )
                )
            }

            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
