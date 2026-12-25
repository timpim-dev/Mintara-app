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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
                .graphicsLayer {
                    rotationZ = rotationState.value
                }
                .drawWithCache {
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val baseR = (minOf(cx, cy) - 5.dp.toPx()) * 0.88f
                    val cachedPath = buildScallopPath(Offset(cx, cy), baseR, lobes, 0.088f, steps = 160)
                    val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawPath(path = cachedPath, color = fillColor)
                        drawPath(path = cachedPath, color = strokeColor, style = stroke)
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
 * Expressive pill dropdown selector for languages, currencies, and long option lists.
 */
@Composable
fun MintaraExpressiveDropdown(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = options.getOrElse(selectedIndex) { "" }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = if (compact) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .then(if (compact) Modifier else Modifier.fillMaxWidth())
                .defaultMinSize(minHeight = if (compact) 38.dp else 48.dp)
                .clip(RoundedCornerShape(percent = 50))
                .clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (compact) 14.dp else 16.dp,
                    vertical = if (compact) 8.dp else 12.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (compact) Modifier else Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { idx, option ->
                val isSelected = idx == selectedIndex
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(idx)
                    },
                )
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
 * Hardware-accelerated ambient layer: each shape is rasterized ONCE into its own static
 * graphics layer and rotated purely via GPU `rotationZ` transform (zero SW Path Mask
 * re-rasterization, zero allocations, zero parent recompositions).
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

    Box(modifier = Modifier.fillMaxSize()) {
        RotatingAmbientShapeNode(
            style = style,
            lobes = 12,
            color = shapeTintA,
            rotationProvider = { angleSlowState.value },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = (-50).dp)
                .size(280.dp),
        )
        RotatingAmbientShapeNode(
            style = style,
            lobes = 10,
            color = shapeTintB,
            rotationProvider = { angleReverseState.value },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-95).dp, y = (-10).dp)
                .size(250.dp),
        )
        RotatingAmbientShapeNode(
            style = style,
            lobes = 14,
            color = shapeTintA,
            rotationProvider = { angleSlowState.value * 0.7f },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 80.dp, y = 70.dp)
                .size(300.dp),
        )
    }
}

@Composable
private fun RotatingAmbientShapeNode(
    style: AmbientShapeStyle,
    lobes: Int,
    color: Color,
    rotationProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotationProvider()
            }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.44f
                val scallopPath = if (style == AmbientShapeStyle.SCALLOPS) {
                    buildScallopPath(center, radius, lobes, 0.082f, steps = 144)
                } else {
                    null
                }
                onDrawBehind {
                    if (scallopPath != null) {
                        drawPath(scallopPath, color = color)
                    } else {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(size.width * 0.08f, size.height * 0.2f),
                            size = Size(size.width * 0.84f, size.height * 0.6f),
                            cornerRadius = CornerRadius(120f, 120f),
                        )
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
    val pts = ArrayList<Offset>(steps)
    for (i in 0 until steps) {
        val theta = (2.0 * PI * i) / steps
        val r = radius + amp * cos(lobes * theta).toFloat()
        pts.add(Offset(center.x + r * cos(theta).toFloat(), center.y + r * sin(theta).toFloat()))
    }
    val path = Path()
    val firstMid = Offset((pts[0].x + pts[1].x) / 2f, (pts[0].y + pts[1].y) / 2f)
    path.moveTo(firstMid.x, firstMid.y)
    for (i in 1..steps) {
        val curr = pts[i % steps]
        val next = pts[(i + 1) % steps]
        val mid = Offset((curr.x + next.x) / 2f, (curr.y + next.y) / 2f)
        path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
    }
    path.close()
    return path
}

/**
 * Material 3 Expressive curvy/wavy linear progress indicator:
 * - Animates a smooth sinusoidal wave for partial usage (< 100%) with rounded remainder track & end dot.
 * - Flattens automatically into a static thick straight bar when full (>= 100%).
 */
@Composable
fun MintaraWavyLinearIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 6.dp,
    waveAmplitude: Dp = 4.5.dp,
    wavelength: Dp = 28.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val isFull = clamped >= 0.995f
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) tween(0) else spring(stiffness = Spring.StiffnessLow),
        label = "wavy_linear_progress",
    )
    val phaseState = if (reducedMotion || isFull || clamped <= 0.005f) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "wavy_linear_phase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_phase_rad",
        )
    }

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .drawWithCache {
                val strokePx = strokeWidth.toPx()
                val ampPx = waveAmplitude.toPx()
                val wavePx = wavelength.toPx().coerceAtLeast(12f)
                val activeStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                val pad = strokePx
                val startX = pad
                val endX = (size.width - pad).coerceAtLeast(startX + 1f)
                val span = endX - startX
                val cy = size.height / 2f
                val wavePath = Path()

                onDrawBehind {
                    val p = animatedProgress.coerceIn(0f, 1f)
                    if (p >= 0.995f) {
                        drawLine(
                            color = activeColor,
                            start = Offset(startX, cy),
                            end = Offset(endX, cy),
                            strokeWidth = strokePx * 1.08f,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        val activeEndX = startX + span * p
                        if (p > 0.01f) {
                            wavePath.reset()
                            val steps = ((activeEndX - startX) / 2.5f).toInt().coerceAtLeast(8)
                            val phase = phaseState.value
                            for (i in 0..steps) {
                                val x = startX + (activeEndX - startX) * (i.toFloat() / steps.toFloat())
                                val angle = ((x - startX) / wavePx) * (2.0 * PI).toFloat() - phase
                                val y = cy + ampPx * sin(angle)
                                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                            }
                            drawPath(path = wavePath, color = activeColor, style = activeStroke)
                        }
                        val gapPx = if (p > 0.01f) strokePx * 2.1f else 0f
                        val trackStartX = (activeEndX + gapPx).coerceAtMost(endX)
                        if (endX - trackStartX > strokePx) {
                            drawLine(
                                color = trackColor,
                                start = Offset(trackStartX, cy),
                                end = Offset(endX - strokePx * 1.4f, cy),
                                strokeWidth = strokePx * 0.92f,
                                cap = StrokeCap.Round,
                            )
                        }
                        drawCircle(
                            color = activeColor,
                            radius = strokePx * 0.56f,
                            center = Offset(endX, cy),
                        )
                    }
                }
            },
    )
}

/**
 * Material 3 Expressive curvy/wavy circular progress ring:
 * - Sinusoidal wavy active arc for < 100%, static smooth ring when full (100%).
 */
@Composable
fun MintaraWavyCircularIndicator(
    progress: Float,
    primaryLabel: String,
    secondaryLabel: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 6.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val isFull = clamped >= 0.995f
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) tween(0) else spring(stiffness = Spring.StiffnessLow),
        label = "wavy_circ_progress",
    )
    val phaseState = if (reducedMotion || isFull || clamped <= 0.005f) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "wavy_circ_phase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "circ_wave_phase",
        )
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val strokePx = strokeWidth.toPx()
                    val ampPx = if (isFull) 0f else 3.2.dp.toPx()
                    val activeStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val trackStroke = Stroke(width = strokePx * 0.9f, cap = StrokeCap.Round)
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val baseR = (minOf(cx, cy) - strokePx - 4.dp.toPx()).coerceAtLeast(10f)
                    val wavePath = Path()

                    onDrawBehind {
                        val p = animatedProgress.coerceIn(0f, 1f)
                        if (p >= 0.995f) {
                            drawCircle(
                                color = activeColor,
                                radius = baseR,
                                center = Offset(cx, cy),
                                style = Stroke(width = strokePx * 1.08f),
                            )
                        } else {
                            val startRad = (-PI / 2.0).toFloat()
                            val sweepRad = (2.0 * PI * p).toFloat()
                            if (p > 0.02f) {
                                wavePath.reset()
                                val steps = (96 * p).toInt().coerceAtLeast(16)
                                for (i in 0..steps) {
                                    val frac = i.toFloat() / steps.toFloat()
                                    val theta = startRad + sweepRad * frac
                                    val r = baseR + ampPx * sin(10f * theta - phaseState.value)
                                    val x = cx + r * cos(theta)
                                    val y = cy + r * sin(theta)
                                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                                }
                                drawPath(path = wavePath, color = activeColor, style = activeStroke)
                            }
                            val gapDeg = if (p > 0.02f) 14f else 0f
                            val trackStartDeg = -90f + p * 360f + gapDeg
                            val trackSweepDeg = (360f - p * 360f - gapDeg * 2f).coerceAtLeast(0f)
                            if (trackSweepDeg > 4f) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = trackStartDeg,
                                    sweepAngle = trackSweepDeg,
                                    useCenter = false,
                                    topLeft = Offset(cx - baseR, cy - baseR),
                                    size = Size(baseR * 2f, baseR * 2f),
                                    style = trackStroke,
                                )
                            }
                        }
                    }
                },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
            )
            if (secondaryLabel != null) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Uniform single-line 46dp pill button so multi-button action rows never wrap onto 2 lines
 * or render inconsistent button heights.
 */
@Composable
fun MintaraUniformPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        filled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        filled -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(percent = 50),
        color = bg,
        contentColor = fg,
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Uniform M3 Expressive pill action row for AlertDialogs (replaces unstyled TextButtons).
 */
@Composable
fun MintaraDialogActionRow(
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    confirmEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MintaraUniformPillButton(
            label = dismissLabel,
            onClick = onDismiss,
        )
        MintaraUniformPillButton(
            label = confirmLabel,
            filled = true,
            enabled = confirmEnabled,
            onClick = onConfirm,
        )
    }
}
