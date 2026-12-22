package com.patriziopezzilli.mypantry.ui.screens.insights

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.WeeklyRecap
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.StampView
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun WeeklyRecapCard(
    recap: WeeklyRecap,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors

    LabelCard(
        tint = colors.accentSoft,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.recap_open),
                        style = PantryTheme.Typography.sectionHeading,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = recap.periodText(),
                    style = PantryTheme.Typography.caption,
                    color = colors.textSecondary
                )
            }

            if (recap.isWasteFree) {
                StampView(
                    text = stringResource(R.string.recap_waste_free_stamp),
                    color = colors.fresh,
                    rotationDegrees = -4f
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted
            )
        }
    }
}
