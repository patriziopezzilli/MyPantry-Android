package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun HeaderStreakView(
    streak: Int,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val a11y = stringResource(R.string.a11y_streak, streak)
    val tint = if (streak > 0) colors.streak else colors.textTertiary

    Row(
        modifier = modifier
            .then(
                if (streak > 0) {
                    Modifier
                        .clip(CircleShape)
                        .background(colors.critical.copy(alpha = 0.15f))
                } else {
                    Modifier
                }
            )
            .padding(horizontal = PantryTheme.Spacing.xs, vertical = PantryTheme.Spacing.xxs)
            .semantics(mergeDescendants = true) { contentDescription = a11y },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xxs)
    ) {
        Icon(
            imageVector = Icons.Default.LocalFireDepartment,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        if (streak > 0) {
            Text(
                text = "$streak",
                style = PantryTheme.Typography.caption2,
                color = tint
            )
        }
    }
}
