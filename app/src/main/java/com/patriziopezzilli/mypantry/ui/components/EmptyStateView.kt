package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionTitle: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    Column(
        modifier = modifier.padding(PantryTheme.Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(colors.cardBackground)
                .drawBehind {
                    val inset = 5.dp.toPx()
                    drawCircle(
                        color = colors.textPrimary.copy(alpha = 0.25f),
                        radius = (size.minDimension / 2f) - inset,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(PantryTheme.Spacing.md))

        Text(
            text = title,
            style = PantryTheme.Typography.title3,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(PantryTheme.Spacing.xs))

        Text(
            text = subtitle,
            style = PantryTheme.Typography.aside,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        if (actionTitle != null && onAction != null) {
            Spacer(modifier = Modifier.height(PantryTheme.Spacing.md))
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                    .clip(CircleShape)
                    .background(colors.cardBackground)
                    .border(1.2.dp, colors.primary, CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = PantryTheme.Spacing.lg, vertical = PantryTheme.Spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionTitle,
                    style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.Medium),
                    color = colors.primary
                )
            }
        }
    }
}
