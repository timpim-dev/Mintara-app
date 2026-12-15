package app.mintara.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mintara.designsystem.theme.LocalReducedMotion
import app.mintara.designsystem.theme.MintaraSpacing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-branch Material 3 Expressive scalloped organic badge (default 12 branches).
 * Smoothly rotates when motion is enabled; freezes cleanly when Reduced Motion is active.
 */
@Composable
fun MintaraScallopBadge(
    primaryText: String,
    secondaryText: String,
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    strokeColor: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    lobes: Int = 12,
) {
    val reducedMotion = LocalReducedMotion.current
    val rotationState = if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "scallop_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scallop_angle",
        )
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val baseR = (minOf(cx, cy) - 5.dp.toPx()) * 0.88f
                    val cachedPath = buildScallopPath(Offset(cx, cy), baseR, lobes, 0.115f, steps = 120)
                    val stroke = Stroke(width = 3.5.dp.toPx())
                    onDrawBehind {
                        rotate(degrees = rotationState.value) {
                            drawPath(path = cachedPath, color = fillColor)
                            drawPath(path = cachedPath, color = strokeColor, style = stroke)
                        }
                    }
                },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = primaryText,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * Full-width, space-filling color-blocked bento metric tile with spring press bounce.
 */
@Composable
fun MintaraBentoTile(
    valueText: String,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    minHeight: Dp = 134.dp,
    onClick: (() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && onClick != null) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "bento_scale",
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(28.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(MintaraSpacing.sm))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Full-width Expressive pill segmented control (replaces scattered FilterChips).
 */
@Composable
fun MintaraExpressiveSegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = if (reducedMotion) tween(0) else spring(stiffness = Spring.StiffnessMediumLow),
                    label = "seg_bg_$idx",
                )
                val fg = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(bg)
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Full-width, tall 56dp expressive pill CTA button with tactile spring scale.
 */
@Composable
fun MintaraExpressiveCtaButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "cta_scale",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(percent = 50))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(percent = 50),
        color = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }
}

/**
 * Space-filling animated pill-bar chart spanning the full card width,
 * with a mini 12-branch scalloped star inside the tallest active bar.
 */
@Composable
fun MintaraExpressiveBarChart(
    labels: List<String>,
    fractions: List<Float>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    peakMarkerColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val reducedMotion = LocalReducedMotion.current
    val maxHeight = 120.dp
    val maxFraction = fractions.maxOrNull() ?: 0f
    val peakIndex = if (maxFraction > 0f) fractions.indices.maxByOrNull { fractions[it] } ?: -1 else -1

    Row(
        modifier = modifier.fillMaxWidth().padding(top = MintaraSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        labels.indices.forEach { idx ->
            val actual = fractions.getOrElse(idx) { 0f }.coerceIn(0f, 1f)
            val visual = if (actual <= 0f) 0.08f else actual.coerceIn(0.18f, 1f)
            val animated by animateFloatAsState(
                targetValue = visual,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                },
                label = "bar_$idx",
            )
            val isPeak = idx == peakIndex && actual > 0f
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxHeight * animated)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            when {
                                isPeak -> barColor
                                actual > 0f -> barColor.copy(alpha = 0.42f)
                                else -> barColor.copy(alpha = 0.14f)
                            },
                        ),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (isPeak) {
                        Spacer(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(18.dp)
                                .drawWithCache {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    val p = buildScallopPath(c, size.minDimension * 0.42f, 12, 0.16f, steps = 64)
                                    onDrawBehind { drawPath(p, color = peakMarkerColor) }
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = labels[idx],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
        GroupPosition.SINGLE -> RoundedCornerShape(26.dp)
        GroupPosition.TOP -> RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        GroupPosition.MIDDLE -> RoundedCornerShape(6.dp)
        GroupPosition.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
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
                .defaultMinSize(minHeight = 72.dp)
                .padding(horizontal = MintaraSpacing.lg, vertical = MintaraSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(MintaraSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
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

enum class AmbientShapeStyle(val label: String) {
    SCALLOPS("Scallops"),
    BLOBS("Soft Pill"),
    OFF("Off"),
}

/**
 * Discreet, ultra-subtle slowly rotating background shapes painted just a few percent
 * away from the actual surface background color so content remains effortlessly legible.
 */
@Composable
fun MintaraAmbientBackground(
    style: AmbientShapeStyle = AmbientShapeStyle.SCALLOPS,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val shapeTintA = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
    val shapeTintB = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.038f)

    Box(modifier = modifier.fillMaxSize()) {
        if (style != AmbientShapeStyle.OFF) {
            AmbientShapesLayer(
                style = style,
                reducedMotion = reducedMotion,
                shapeTintA = shapeTintA,
                shapeTintB = shapeTintB,
            )
        }
        content()
    }
}

/**
 * Isolated draw-only ambient layer: caches geometry in [drawWithCache] and reads animation
 * state exclusively inside [onDrawBehind] so parent content NEVER recomposes on animation ticks.
 */
@Composable
private fun AmbientShapesLayer(
    style: AmbientShapeStyle,
    reducedMotion: Boolean,
    shapeTintA: Color,
    shapeTintB: Color,
) {
    val angleSlowState = if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(18f) }
    } else {
        val transition = rememberInfiniteTransition(label = "ambient_bg_1")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 72_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle_slow",
        )
    }
    val angleReverseState = if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(-24f) }
    } else {
        val transition = rememberInfiniteTransition(label = "ambient_bg_2")
        transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 96_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle_rev",
        )
    }

    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val c1 = Offset(w * 0.88f, h * 0.14f)
                val c2 = Offset(w * 0.10f, h * 0.48f)
                val c3 = Offset(w * 0.84f, h * 0.82f)
                val c4 = Offset(w * 0.22f, h * 0.88f)
                val p1 = if (style == AmbientShapeStyle.SCALLOPS) buildScallopPath(c1, w * 0.42f, 12, 0.11f, 96) else null
                val p2 = if (style == AmbientShapeStyle.SCALLOPS) buildScallopPath(c2, w * 0.36f, 10, 0.11f, 96) else null
                val p3 = if (style == AmbientShapeStyle.SCALLOPS) buildScallopPath(c3, w * 0.46f, 14, 0.11f, 96) else null
                val p4 = if (style == AmbientShapeStyle.SCALLOPS) buildScallopPath(c4, w * 0.24f, 8, 0.11f, 72) else null

                onDrawBehind {
                    val slow = angleSlowState.value
                    val rev = angleReverseState.value
                    if (style == AmbientShapeStyle.SCALLOPS) {
                        p1?.let { rotate(degrees = slow, pivot = c1) { drawPath(it, color = shapeTintA) } }
                        p2?.let { rotate(degrees = rev, pivot = c2) { drawPath(it, color = shapeTintB) } }
                        p3?.let { rotate(degrees = slow * 0.7f, pivot = c3) { drawPath(it, color = shapeTintA) } }
                        p4?.let { rotate(degrees = rev * 1.2f, pivot = c4) { drawPath(it, color = shapeTintB) } }
                    } else {
                        rotate(degrees = slow, pivot = Offset(w * 0.85f, h * 0.18f)) {
                            drawRoundRect(
                                color = shapeTintA,
                                topLeft = Offset(w * 0.55f, h * 0.02f),
                                size = Size(w * 0.62f, w * 0.44f),
                                cornerRadius = CornerRadius(140f, 140f),
                            )
                        }
                        rotate(degrees = rev, pivot = Offset(w * 0.12f, h * 0.54f)) {
                            drawRoundRect(
                                color = shapeTintB,
                                topLeft = Offset(-w * 0.18f, h * 0.40f),
                                size = Size(w * 0.58f, w * 0.46f),
                                cornerRadius = CornerRadius(160f, 160f),
                            )
                        }
                        rotate(degrees = slow * 0.8f, pivot = Offset(w * 0.80f, h * 0.84f)) {
                            drawRoundRect(
                                color = shapeTintA,
                                topLeft = Offset(w * 0.48f, h * 0.70f),
                                size = Size(w * 0.65f, w * 0.48f),
                                cornerRadius = CornerRadius(180f, 180f),
                            )
                        }
                    }
                }
            },
    )
}

private fun buildScallopPath(
    center: Offset,
    radius: Float,
    lobes: Int,
    amplitudeRatio: Float,
    steps: Int,
): Path {
    val amp = radius * amplitudeRatio
    val path = Path()
    for (i in 0..steps) {
        val theta = (2.0 * PI * i) / steps
        val r = radius + amp * cos(lobes * theta).toFloat()
        val x = center.x + r * cos(theta).toFloat()
        val y = center.y + r * sin(theta).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
