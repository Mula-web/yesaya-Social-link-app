package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.YesayaCharcoal
import com.example.ui.theme.YesayaCreamIvory
import com.example.ui.theme.YesayaGoldenAmber
import com.example.ui.theme.YesayaSolarOrange
import com.example.ui.theme.yesayaActionBrush
import com.example.ui.theme.yesayaSpectrumBrush
import com.example.util.decodeBase64ImageBitmap

@Composable
fun UserAvatar(
    photoData: String?,
    displayName: String,
    size: Dp = 48.dp,
    isGroup: Boolean = false,
    ringColor: Color? = null,
    showSpectrumRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(photoData) { decodeBase64ImageBitmap(photoData) }
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "Y" }
    }

    val hasRing = showSpectrumRing || ringColor != null
    val outerModifier = when {
        showSpectrumRing -> Modifier
            .size(size)
            .border(2.5.dp, yesayaSpectrumBrush(), CircleShape)
            .padding(3.5.dp)
            .background(MaterialTheme.colorScheme.background, CircleShape)
            .padding(1.5.dp)
        ringColor != null -> Modifier
            .size(size)
            .border(2.5.dp, ringColor, CircleShape)
            .padding(3.5.dp)
            .background(MaterialTheme.colorScheme.background, CircleShape)
            .padding(1.5.dp)
        else -> Modifier.size(size)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(outerModifier)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(YesayaSolarOrange, YesayaGoldenAmber)
                )
            )
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else if (isGroup) {
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = "$displayName group avatar",
                tint = Color.White,
                modifier = Modifier.size(size * (if (hasRing) 0.42f else 0.48f))
            )
        } else {
            Text(
                text = initials,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontSize = (size.value * (if (hasRing) 0.31f else 0.36f)).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SkumoAiAvatar(
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .border(2.dp, yesayaSpectrumBrush(), CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_skumo_ai_avatar_1796676839599),
            contentDescription = "Skumo AI avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun InterestPill(
    label: String,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val container = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderMod = if (highlighted) {
        Modifier.border(1.dp, YesayaSolarOrange.copy(alpha = 0.30f), RoundedCornerShape(50))
    } else {
        Modifier
    }

    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        modifier = modifier
            .then(borderMod)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(
                start = 12.dp,
                end = if (onRemove != null) 8.dp else 12.dp,
                top = 6.dp,
                bottom = 6.dp
            )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
            )
            if (onRemove != null) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove $label",
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onRemove)
                )
            }
        }
    }
}

/**
 * Refined Yesaya Solar Smile-Link Logo Mark:
 * Left Solar Orange dot (#FF5C28) + Right Charcoal dot (#141414)
 * connected by a smooth Solar Orange -> Golden Amber (#FF5C28 -> #FFB800) smile arc.
 */
@Composable
fun YesayaLinkMark(
    size: Dp = 36.dp,
    leftDotColor: Color = YesayaSolarOrange,
    rightDotColor: Color = if (isSystemInDarkTheme()) YesayaCreamIvory else YesayaCharcoal,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Left & Right Mind Dots
        val dotRadius = w * 0.115f
        drawCircle(
            color = leftDotColor,
            radius = dotRadius,
            center = Offset(w * 0.34f, h * 0.33f)
        )
        drawCircle(
            color = rightDotColor,
            radius = dotRadius,
            center = Offset(w * 0.66f, h * 0.33f)
        )

        // Smooth Solar Orange -> Golden Amber sweeping connection/smile arc
        val arcLeft = w * 0.17f
        val arcTop = h * 0.25f
        val arcWidth = w * 0.66f
        val arcHeight = h * 0.56f
        drawArc(
            brush = Brush.horizontalGradient(
                colors = listOf(YesayaSolarOrange, YesayaGoldenAmber),
                startX = arcLeft,
                endX = arcLeft + arcWidth
            ),
            startAngle = 22f,
            sweepAngle = 136f,
            useCenter = false,
            topLeft = Offset(arcLeft, arcTop),
            size = Size(arcWidth, arcHeight),
            style = Stroke(
                width = w * 0.105f,
                cap = StrokeCap.Round
            )
        )
    }
}

@Composable
fun YesayaPrismBadge(
    size: Dp = 38.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val badgeBg = if (isDark) Color(0xFF1F1916) else YesayaCreamIvory

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(badgeBg)
            .border(1.5.dp, yesayaSpectrumBrush(), RoundedCornerShape(cornerRadius))
    ) {
        YesayaLinkMark(
            size = size * 0.78f,
            leftDotColor = YesayaSolarOrange,
            rightDotColor = if (isDark) YesayaCreamIvory else YesayaCharcoal
        )
    }
}

@Composable
fun YesayaWordmark(
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        YesayaPrismBadge(size = 38.dp, cornerRadius = 12.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "yesaya",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        brush = yesayaActionBrush(),
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

@Composable
fun YesayaGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(52.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (enabled) Modifier.background(yesayaActionBrush(), RoundedCornerShape(16.dp))
                    else Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                )
                .padding(horizontal = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

@Composable
fun FromSkumoFooter(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(vertical = 8.dp)
    ) {
        Text(
            text = "from",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Skumo",
            style = MaterialTheme.typography.titleMedium.copy(
                brush = yesayaActionBrush(),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        )
    }
}
