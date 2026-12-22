package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Deterministic PRNG (SplitMix64) so the paper fibre grain never shimmers across recompositions.
 */
private class SeededGenerator(private var state: Long) {
    fun nextLong(): Long {
        state += -7046029254386353131L // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -7723592293110705685L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    fun nextDouble(min: Double, max: Double): Double {
        val u = ((nextLong() ushr 11).toDouble()) / (1L shl 53).toDouble()
        return min + u * (max - min)
    }
}

/**
 * Cream paper with a faint deterministic fibre grain.
 */
@Composable
fun PaperBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val colors = PantryTheme.colors
    val ink = if (colors.isDark) Color.White else colors.textPrimary

    Box(
        modifier = modifier
            .background(colors.background)
            .drawBehind {
                val generator = SeededGenerator(7L)
                val count = ((size.width * size.height) / 900f).toInt().coerceAtMost(2400)
                for (i in 0 until count) {
                    val x = generator.nextDouble(0.0, size.width.toDouble()).toFloat()
                    val y = generator.nextDouble(0.0, size.height.toDouble()).toFloat()
                    val length = generator.nextDouble(1.2, 4.4).toFloat()
                    val alpha = generator.nextDouble(0.02, 0.06).toFloat()
                    drawOval(
                        color = ink.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(length, length * 0.6f)
                    )
                }
            },
        content = content
    )
}

/**
 * Jar-label card: label paper, small continuous-style corners, stitched inner border,
 * hairline outer border, and a warm low shadow.
 */
@Composable
fun LabelCard(
    modifier: Modifier = Modifier,
    radius: Dp = PantryTheme.Radius.medium,
    stitched: Boolean = true,
    contentPadding: Dp = PantryTheme.Spacing.md,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PantryTheme.colors
    val shape = RoundedCornerShape(radius)
    val shadowColor = colors.textPrimary.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(tint ?: colors.cardBackground)
            .border(0.5.dp, colors.divider.copy(alpha = 0.7f), shape)
            .drawBehind {
                if (stitched) {
                    val inset = 4.dp.toPx()
                    val strokeWidth = 1.dp.toPx()
                    val dash = 3.dp.toPx()
                    val innerRadius = (radius - 3.dp).coerceAtLeast(2.dp).toPx()
                    drawRoundRect(
                        color = colors.divider,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(innerRadius, innerRadius),
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f)
                        )
                    )
                }
            }
            .padding(contentPadding),
        content = content
    )
}

/**
 * Double rule under a masthead (1.5dp + 2dp gap + 0.5dp).
 */
@Composable
fun DoubleRule(
    modifier: Modifier = Modifier,
    color: Color = PantryTheme.colors.textPrimary
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(color)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(color)
        )
    }
}

/**
 * Dotted leader between a name and its stamp/value.
 */
@Composable
fun DottedLeader(modifier: Modifier = Modifier) {
    val dividerColor = PantryTheme.colors.divider
    Canvas(modifier = modifier.height(1.dp)) {
        val dotGap = 4.dp.toPx()
        drawLine(
            color = dividerColor,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.2.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.5f, dotGap), 0f)
        )
    }
}

/**
 * Section heading in uppercase tracked label lettering with a hairline.
 */
@Composable
fun LabelHeading(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
    ) {
        Text(
            text = title.uppercase(),
            style = PantryTheme.Typography.label,
            color = colors.textSecondary
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(colors.divider)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = PantryTheme.Typography.caption.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary
            )
        }
    }
}

/**
 * A rubber stamp: bordered serif capitals, slightly rotated, inked in the status color.
 * Presses onto the paper with a spring bounce when it appears or its text changes.
 */
@Composable
fun StampView(
    text: String,
    color: Color = PantryTheme.colors.primary,
    icon: ImageVector? = null,
    rotation: Float = -4f,
    rotationDegrees: Float? = null,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val effectiveRotation = rotationDegrees ?: rotation
    val reduceMotion = PantryTheme.reduceMotion
    val shouldAnimate = animated && !reduceMotion
    val scale = remember { Animatable(if (shouldAnimate) 1.6f else 1f) }
    val alpha = remember { Animatable(if (shouldAnimate) 0f else 1f) }

    LaunchedEffect(text, shouldAnimate) {
        if (shouldAnimate) {
            scale.snapTo(1.6f)
            alpha.snapTo(0f)
            delay(50)
            launch { scale.animateTo(1f, PantryTheme.Animation.stamp()) }
            launch { alpha.animateTo(1f, PantryTheme.Animation.quick()) }
        } else {
            scale.snapTo(1f)
            alpha.snapTo(1f)
        }
    }

    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = effectiveRotation
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .clip(shape)
            .background(color.copy(alpha = 0.08f))
            .border(1.5.dp, color, shape)
            .padding(2.5.dp)
            .border(0.6.dp, color.copy(alpha = 0.5f), RoundedCornerShape(1.5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = text.uppercase(),
                style = PantryTheme.Typography.stamp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Quiet inline information pill: small icon and text on a faint tint. No rotation, no animation.
 */
@Composable
fun InfoTag(
    text: String,
    color: Color = PantryTheme.colors.textSecondary,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = PantryTheme.Typography.caption,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Thin ruled progress bar, like a level drawn on the label.
 */
@Composable
fun PantryProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = PantryTheme.colors.primary
) {
    PantryProgressBar(value = progress, color = color, modifier = modifier)
}

@Composable
fun PantryProgressBar(
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val clamped = value.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "pantryProgress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(colors.secondaryBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}
