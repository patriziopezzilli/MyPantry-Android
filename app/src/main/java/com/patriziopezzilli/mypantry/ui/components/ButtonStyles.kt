package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

/**
 * Press feedback modifier that shrinks slightly on press; disabled with Reduce Motion.
 */
@Composable
fun Modifier.pressScaleClickable(
    scaleDown: Float = 0.96f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val reduceMotion = PantryTheme.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) scaleDown else 1f,
        animationSpec = PantryTheme.Animation.bouncy(),
        label = "pressScale"
    )
    val alpha = if (isPressed && reduceMotion) 0.7f else 1f

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Round wax-seal style floating action button with stitched inner circle and tilt-on-press.
 */
@Composable
fun SealFloatingActionButton(
    icon: ImageVector,
    label: String,
    prominent: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.92f else 1f,
        animationSpec = PantryTheme.Animation.stamp(),
        label = "sealScale"
    )
    val rotation by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) -6f else 0f,
        animationSpec = PantryTheme.Animation.stamp(),
        label = "sealRotation"
    )

    val bg = containerColor ?: if (prominent) colors.primary else colors.cardBackground
    val fg = contentColor ?: if (prominent) colors.onPrimary else colors.primary
    val stitchColor = if (prominent) colors.onPrimary.copy(alpha = 0.45f) else colors.primary.copy(alpha = 0.5f)
    val shadowColor = colors.textPrimary.copy(alpha = 0.24f)

    Box(
        modifier = modifier
            .size(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
            }
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(CircleShape)
            .background(bg)
            .then(
                if (!prominent) {
                    Modifier.border(0.5.dp, colors.textPrimary.copy(alpha = 0.12f), CircleShape)
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val inset = 5.dp.toPx()
                val dash = 2.dp.toPx()
                val gap = 2.5.dp.toPx()
                drawCircle(
                    color = stitchColor,
                    radius = (size.minDimension / 2f) - inset,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
                    )
                )
            }
            .semantics { contentDescription = label }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(24.dp)
        )
    }
}
