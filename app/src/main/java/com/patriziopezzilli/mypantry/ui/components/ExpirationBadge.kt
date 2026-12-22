package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.ExpirationStatus
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun ExpirationBadge(
    expirationMillis: Long,
    modifier: Modifier = Modifier
) {
    val days = ExpirationPolicy.daysUntil(expirationMillis)
    val status = ExpirationPolicy.status(days)
    ExpirationBadge(status = status, daysRemaining = days, modifier = modifier)
}

@Composable
fun ExpirationBadge(
    status: ExpirationStatus,
    daysRemaining: Int,
    modifier: Modifier = Modifier
) {
    val label = expirationBadgeText(daysRemaining)
    val a11y = expirationAccessibilityText(daysRemaining)
    val icon = expirationStatusIcon(status)
    val color = PantryTheme.colors.textColorFor(status)

    InfoTag(
        text = label,
        color = color,
        icon = icon,
        modifier = modifier.semantics { contentDescription = a11y }
    )
}

fun expirationStatusIcon(status: ExpirationStatus): ImageVector = when (status) {
    ExpirationStatus.EXPIRED -> Icons.Default.Cancel
    ExpirationStatus.CRITICAL -> Icons.Default.Warning
    ExpirationStatus.WARNING -> Icons.Default.Schedule
    ExpirationStatus.FRESH -> Icons.Default.Eco
}

@Composable
fun expirationBadgeText(daysRemaining: Int): String = when {
    daysRemaining < 0 -> stringResource(R.string.badge_expired)
    daysRemaining == 0 -> stringResource(R.string.badge_today)
    daysRemaining == 1 -> stringResource(R.string.badge_tomorrow)
    else -> stringResource(R.string.badge_in_days, daysRemaining)
}

@Composable
fun expirationAccessibilityText(daysRemaining: Int): String = when {
    daysRemaining < 0 -> stringResource(R.string.a11y_expired_days_ago, -daysRemaining)
    daysRemaining == 0 -> stringResource(R.string.a11y_expires_today)
    daysRemaining == 1 -> stringResource(R.string.a11y_expires_tomorrow)
    else -> stringResource(R.string.a11y_expires_in_days, daysRemaining)
}
