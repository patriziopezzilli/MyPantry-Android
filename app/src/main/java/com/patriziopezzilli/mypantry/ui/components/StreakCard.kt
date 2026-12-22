package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.data.db.FamilyStreakEntity
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun streakMessageFor(currentStreak: Int): String = when {
    currentStreak == 0 -> stringResource(R.string.streak_start_today)
    currentStreak == 1 -> stringResource(R.string.streak_one_day)
    currentStreak < 7 -> stringResource(R.string.streak_days_message, currentStreak)
    currentStreak < 14 -> stringResource(R.string.streak_week_plus, currentStreak)
    currentStreak < 30 -> stringResource(R.string.streak_incredible, currentStreak)
    else -> stringResource(R.string.streak_legend, currentStreak)
}

fun streakEmojiFor(currentStreak: Int): String = when (currentStreak) {
    0 -> "🌱"
    in 1..2 -> "🔥"
    in 3..6 -> "⭐️"
    in 7..13 -> "🌟"
    in 14..29 -> "🏆"
    else -> "👑"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreakCard(
    streak: FamilyStreakEntity,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val message = streakMessageFor(streak.currentStreak)
    val emoji = streakEmojiFor(streak.currentStreak)
    val a11y = stringResource(
        R.string.a11y_streak_card,
        message,
        streak.totalProductsConsumed,
        streak.longestStreak
    )

    LabelCard(
        radius = PantryTheme.Radius.large,
        contentPadding = PantryTheme.Spacing.md,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = a11y }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(colors.secondaryBackground)
                    .drawBehind {
                        val inset = 3.dp.toPx()
                        drawCircle(
                            color = colors.textPrimary.copy(alpha = 0.25f),
                            radius = (size.minDimension / 2f) - inset,
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f)
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 26.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
            ) {
                Text(
                    text = message,
                    style = PantryTheme.Typography.headline,
                    color = colors.textPrimary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.streak_consumed_label, streak.totalProductsConsumed),
                            style = PantryTheme.Typography.caption,
                            color = colors.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.streak_record_label, streak.longestStreak),
                            style = PantryTheme.Typography.caption,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            if (streak.currentStreak > 0) {
                Text(
                    text = "${streak.currentStreak}",
                    style = PantryTheme.Typography.hero,
                    color = colors.streak
                )
            }
        }
    }
}
