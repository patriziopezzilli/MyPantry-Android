package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppRouter
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun NotificationPermissionBanner(
    isDenied: Boolean,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val shape = RoundedCornerShape(PantryTheme.Radius.large)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.critical.copy(alpha = 0.15f))
            .padding(PantryTheme.Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.NotificationsActive,
            contentDescription = null,
            tint = colors.criticalText,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
        ) {
            Text(
                text = stringResource(R.string.permission_banner_title),
                style = PantryTheme.Typography.headline,
                color = colors.textPrimary
            )
            Text(
                text = stringResource(
                    if (isDenied) R.string.permission_banner_denied else R.string.permission_banner_ask
                ),
                style = PantryTheme.Typography.subheadline,
                color = colors.textSecondary
            )
            Text(
                text = stringResource(if (isDenied) R.string.open_settings else R.string.enable_action),
                style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primary,
                modifier = Modifier
                    .clickable(onClick = onEnable)
                    .padding(vertical = PantryTheme.Spacing.xs)
            )
        }
    }
}

data class TabDestination(
    val tab: AppRouter.Tab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Floating pill bottom navigation bar matching the translucent frosted capsule in iOS screenshots.
 */
@Composable
fun FloatingPillTabBar(
    selectedTab: AppRouter.Tab,
    destinations: List<TabDestination>,
    onSelect: (AppRouter.Tab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val shadowColor = colors.textPrimary.copy(alpha = 0.18f)

    Row(
        modifier = modifier
            .shadow(elevation = 14.dp, shape = CircleShape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(CircleShape)
            .background(colors.cardBackground.copy(alpha = 0.94f))
            .border(0.6.dp, colors.divider.copy(alpha = 0.85f), CircleShape)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        destinations.forEach { dest ->
            val selected = dest.tab == selectedTab
            val reduceMotion = PantryTheme.reduceMotion
            val bgColor by animateColorAsState(
                targetValue = if (selected) colors.secondaryBackground.copy(alpha = 0.9f) else Color.Transparent,
                animationSpec = PantryTheme.Animation.quick(),
                label = "tabBg"
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) colors.primary else colors.textPrimary,
                animationSpec = PantryTheme.Animation.quick(),
                label = "tabFg"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (selected && !reduceMotion) 1.08f else 1f,
                animationSpec = PantryTheme.Animation.stamp(),
                label = "tabIconScale"
            )
            Column(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bgColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        Haptics.select()
                        onSelect(dest.tab)
                    }
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                    tint = contentColor,
                    modifier = Modifier
                        .size(21.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
                Text(
                    text = dest.label,
                    style = PantryTheme.Typography.caption2,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
