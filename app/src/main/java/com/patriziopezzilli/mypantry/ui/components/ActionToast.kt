package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.delay

data class ActionToast(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@Composable
fun ActionToastOverlay(
    toast: ActionToast?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(3800L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(PantryTheme.Animation.smooth()) { it / 2 } + fadeIn(PantryTheme.Animation.quick()),
        exit = slideOutVertically(PantryTheme.Animation.quick()) { it / 2 } + fadeOut(PantryTheme.Animation.quick()),
        modifier = modifier.navigationBarsPadding()
    ) {
        toast?.let { t ->
            ActionToastBar(
                message = t.message,
                action = {
                    if (t.actionLabel != null && t.onAction != null) {
                        TextButton(onClick = {
                            t.onAction.invoke()
                            onDismiss()
                        }) {
                            Text(
                                text = t.actionLabel,
                                color = PantryTheme.colors.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun ActionToastBar(
    message: String,
    icon: ImageVector = Icons.Default.CheckCircle,
    modifier: Modifier = Modifier,
    action: @Composable RowScope.() -> Unit = {}
) {
    val colors = PantryTheme.colors
    val shape = RoundedCornerShape(PantryTheme.Radius.medium)
    val shadowColor = colors.textPrimary.copy(alpha = 0.2f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PantryTheme.Spacing.md)
            .defaultMinSize(minHeight = 52.dp)
            .shadow(elevation = 10.dp, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(colors.cardBackground)
            .border(0.5.dp, colors.divider, shape)
            .padding(horizontal = PantryTheme.Spacing.md, vertical = PantryTheme.Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.freshText,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            style = PantryTheme.Typography.subheadline,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.size(4.dp))
        action()
    }
}
