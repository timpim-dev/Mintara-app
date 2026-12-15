package app.mintara.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mintara.designsystem.theme.LocalReducedMotion
import app.mintara.designsystem.theme.MintaraSpacing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature Material 3 Expressive scalloped organic badge (inspired by Minus & PixelPlayer).
 * Gently rotates when motion is enabled; freezes cleanly when Reduced Motion is active.
 */
@Composable
fun MintaraScallopBadge(
    primaryText: String,
    secondaryText: String,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeColor: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    lobes: Int = 8,
) {
    val reducedMotion = LocalReducedMotion.current
    val rotation = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "scallop_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scallop_angle",
        )
        angle
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val baseR = (minOf(cx, cy) - 6.dp.toPx()) * 0.90f
            val amp = baseR * 0.085f
            val path = Path()
            val steps = 120
            for (i in 0..steps) {
                val theta = (2.0 * PI * i) / steps
                val r = baseR + amp * cos(lobes * theta).toFloat()
                val x = cx + r * cos(theta).toFloat()
                val y = cy + r * sin(theta).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            rotate(degrees = rotation) {
                drawPath(path = path, color = fillColor)
                drawPath(path = path, color = strokeColor, style = Stroke(width = 3.5.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = primaryText,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Bold, space-filling color-blocked bento metric tile (deep cobalt, warm rust, olive, or cream).
 */
@Composable
fun MintaraBentoTile(
    valueText: String,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(26.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 112.dp)
                .padding(MintaraSpacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(MintaraSpacing.sm))
            Column {
                Text(text = label, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.80f),
                    )
                }
            }
        }
    }
}

/**
 * Expressive animated pill-bar chart with spring bounce (inspired by PixelPlayer stats).
 */
@Composable
fun MintaraExpressiveBarChart(
    labels: List<String>,
    fractions: List<Float>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val reducedMotion = LocalReducedMotion.current
    val maxHeight = 96.dp
    Row(
        modifier = modifier.fillMaxWidth().padding(top = MintaraSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        labels.indices.forEach { idx ->
            val raw = fractions.getOrElse(idx) { 0f }.coerceIn(0.08f, 1f)
            val animated by animateFloatAsState(
                targetValue = raw,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                },
                label = "bar_$idx",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(maxHeight * animated)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (raw > 0.12f) barColor else barColor.copy(alpha = 0.25f)),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = labels[idx],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

enum class GroupPosition { SINGLE, TOP, MIDDLE, BOTTOM }

/**
 * Signature M3 Expressive grouped list card item with circular tinted icon badge.
 */
@Composable
fun MintaraGroupedCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    position: GroupPosition = GroupPosition.SINGLE,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = when (position) {
        GroupPosition.SINGLE -> RoundedCornerShape(24.dp)
        GroupPosition.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        GroupPosition.MIDDLE -> RoundedCornerShape(6.dp)
        GroupPosition.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .padding(horizontal = MintaraSpacing.lg, vertical = MintaraSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(MintaraSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(MintaraSpacing.sm))
                trailing()
            }
        }
    }
}
