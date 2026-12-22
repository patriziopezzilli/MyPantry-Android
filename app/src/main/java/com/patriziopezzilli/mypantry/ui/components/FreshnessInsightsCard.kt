package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.ExpirationStatus
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlin.math.min
import kotlin.math.roundToInt

fun computeFreshnessScore(total: Int, expiring: Int): Int {
    if (total <= 0) return 100
    return ((total - min(expiring, total)).toDouble() / total.toDouble() * 100.0).roundToInt()
}

@Composable
fun FreshnessInsightsCard(
    totalProducts: Int,
    expiringProducts: Int,
    streak: Int,
    moneyAtRisk: Double = 0.0,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val targetScore = computeFreshnessScore(totalProducts, expiringProducts)

    var animationTarget by remember { mutableIntStateOf(if (reduceMotion) targetScore else 0) }
    LaunchedEffect(targetScore) {
        animationTarget = targetScore
    }

    val shownScore by animateIntAsState(
        targetValue = animationTarget,
        animationSpec = if (reduceMotion) tween(0) else tween(800),
        label = "freshnessScore"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = targetScore / 100f,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "freshnessBar"
    )

    val status = when {
        targetScore >= 80 -> ExpirationStatus.FRESH
        targetScore >= 50 -> ExpirationStatus.WARNING
        else -> ExpirationStatus.CRITICAL
    }

    val statusMessage = when {
        targetScore >= 90 -> stringResource(R.string.all_fresh_status)
        targetScore >= 70 -> stringResource(R.string.great_job_status)
        targetScore >= 40 -> stringResource(R.string.waste_warning)
        else -> stringResource(R.string.urgent_cooking_status)
    }

    val statusIcon: ImageVector = when (status) {
        ExpirationStatus.FRESH -> Icons.Default.Eco
        ExpirationStatus.WARNING -> Icons.Default.ErrorOutline
        else -> Icons.Default.Warning
    }

    val productsText = if (totalProducts == 1) {
        stringResource(R.string.products_label_one)
    } else {
        stringResource(R.string.products_label, totalProducts)
    }

    val summaryA11y = stringResource(
        R.string.a11y_freshness_summary,
        targetScore,
        totalProducts,
        expiringProducts,
        streak
    )

    LabelCard(
        radius = PantryTheme.Radius.large,
        contentPadding = PantryTheme.Spacing.md,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = summaryA11y }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = PantryTheme.Spacing.xxs),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bulletin_title).uppercase(),
                    style = PantryTheme.Typography.label,
                    color = colors.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xxs)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (streak > 0) colors.streak else colors.textTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.streak_short_days, streak),
                        style = PantryTheme.Typography.caption.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (streak > 0) colors.streak else colors.textTertiary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
            ) {
                Text(
                    text = "$shownScore",
                    style = PantryTheme.Typography.heroScore,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "%",
                    style = PantryTheme.Typography.title,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = stringResource(R.string.freshness_label),
                    style = PantryTheme.Typography.aside,
                    color = colors.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 9.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = colors.textColorFor(status),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = statusMessage,
                    style = PantryTheme.Typography.aside,
                    color = colors.textColorFor(status),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            PantryProgressBar(
                value = animatedProgress,
                color = colors.colorFor(status)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = productsText,
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val expColor = if (expiringProducts > 0) colors.warningText else colors.freshText
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = expColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.in_expiring_count, expiringProducts),
                        style = PantryTheme.Typography.caption,
                        color = expColor,
                        maxLines = 1
                    )
                }
            }

            if (moneyAtRisk > 0) {
                InfoTag(
                    text = stringResource(R.string.money_at_risk_this_week, Money.format(moneyAtRisk)),
                    color = colors.warningText,
                    icon = Icons.Default.Payments
                )
            }
        }
    }
}
