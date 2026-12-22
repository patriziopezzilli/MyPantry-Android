package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

enum class PastelButtonKind {
    PRIMARY,
    SECONDARY,
    DESTRUCTIVE
}

/**
 * Primary/secondary/destructive action button matching iOS PastelButton with stitched primary border.
 */
@Composable
fun PastelButton(
    title: String,
    icon: ImageVector? = null,
    kind: PastelButtonKind = PastelButtonKind.PRIMARY,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    fillWidth: Boolean = (kind == PastelButtonKind.PRIMARY),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val fg = when (kind) {
        PastelButtonKind.PRIMARY -> colors.onPrimary
        PastelButtonKind.SECONDARY -> colors.primary
        PastelButtonKind.DESTRUCTIVE -> colors.destructive
    }
    val bg = when (kind) {
        PastelButtonKind.PRIMARY -> colors.primary
        PastelButtonKind.SECONDARY, PastelButtonKind.DESTRUCTIVE -> colors.cardBackground
    }
    val shape = RoundedCornerShape(PantryTheme.Radius.small)
    val clickableEnabled = enabled && !isLoading
    val reduceMotion = PantryTheme.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && clickableEnabled && !reduceMotion) 0.96f else 1f,
        animationSpec = PantryTheme.Animation.bouncy(),
        label = "pastelButtonScale"
    )
    val pressAlpha = if (!clickableEnabled) 0.5f else if (isPressed && reduceMotion) 0.7f else 1f

    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = PantryTheme.minTapTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = pressAlpha
            }
            .clip(shape)
            .background(bg)
            .then(
                if (kind == PastelButtonKind.PRIMARY) {
                    Modifier.drawBehind {
                        val inset = 3.dp.toPx()
                        val dash = 3.dp.toPx()
                        val r = (PantryTheme.Radius.small - 2.dp).toPx()
                        drawRoundRect(
                            color = colors.onPrimary.copy(alpha = 0.35f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f)
                            )
                        )
                    }
                } else {
                    Modifier.border(1.dp, fg.copy(alpha = 0.45f), shape)
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = clickableEnabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = PantryTheme.Spacing.lg, vertical = PantryTheme.Spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = fg,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = PantryTheme.Typography.headline,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
