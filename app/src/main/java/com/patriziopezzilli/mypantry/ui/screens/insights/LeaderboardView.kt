package com.patriziopezzilli.mypantry.ui.screens.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.LeaderboardPeriod
import com.patriziopezzilli.mypantry.core.LeaderboardRow
import com.patriziopezzilli.mypantry.services.LeaderboardService
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@Composable
fun LeaderboardView(
    service: LeaderboardService,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val team by service.teamFlow.collectAsState()
    val rows by service.rows.collectAsState()
    val ownRow by service.ownRow.collectAsState()
    val ownRank by service.ownRank.collectAsState()
    val state by service.state.collectAsState()
    var period by remember { mutableStateOf(LeaderboardPeriod.WEEKLY) }

    LaunchedEffect(period) {
        service.load(period)
    }

    LabelCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(R.string.leaderboard_title),
                        style = PantryTheme.Typography.sectionHeading,
                        color = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = { scope.launch { service.load(period) } },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            // Period pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LeaderboardPeriod.entries.forEach { candidate ->
                    val active = period == candidate
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                            .background(if (active) colors.accent else colors.bgSurface)
                            .border(
                                1.dp,
                                if (active) colors.accent else colors.border,
                                RoundedCornerShape(PantryTheme.Radius.chip)
                            )
                            .clickable {
                                Haptics.perform(view, Haptics.SELECT)
                                period = candidate
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(candidate.titleRes),
                            style = PantryTheme.Typography.caption,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) Color.White else colors.textPrimary
                        )
                    }
                }
            }

            if (!team.optedIn) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.leaderboard_join_prompt),
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary
                    )
                    PastelButton(
                        title = stringResource(R.string.join_leaderboard),
                        kind = PastelButtonKind.SECONDARY,
                        onClick = onJoin
                    )
                }
            }

            when (state) {
                LeaderboardService.LoadState.IDLE, LeaderboardService.LoadState.LOADING -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
                LeaderboardService.LoadState.UNAVAILABLE -> {
                    Text(
                        text = stringResource(R.string.leaderboard_unavailable),
                        style = PantryTheme.Typography.caption,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    )
                }
                LeaderboardService.LoadState.FAILED -> {
                    Text(
                        text = stringResource(R.string.leaderboard_failed),
                        style = PantryTheme.Typography.caption,
                        color = colors.expired,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    )
                }
                LeaderboardService.LoadState.LOADED -> {
                    if (rows.isEmpty()) {
                        Text(
                            text = stringResource(R.string.leaderboard_empty),
                            style = PantryTheme.Typography.caption,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        )
                    } else {
                        rows.forEachIndexed { idx, row ->
                            LeaderboardRowItem(
                                rank = idx + 1,
                                row = row,
                                isOwn = row.teamId == team.teamId
                            )
                        }
                        if (ownRow != null && rows.none { it.teamId == team.teamId }) {
                            ownRow?.let { own ->
                                LeaderboardRowItem(
                                    rank = ownRank ?: 0,
                                    row = own,
                                    isOwn = true
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.score_explanation),
                style = PantryTheme.Typography.caption,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun LeaderboardRowItem(
    rank: Int,
    row: LeaderboardRow,
    isOwn: Boolean
) {
    val colors = PantryTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PantryTheme.Radius.chip))
            .background(if (isOwn) colors.accentSoft else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (rank <= 3) colors.accent else colors.bgSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (rank > 0) rank.toString() else "–",
                style = PantryTheme.Typography.caption,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) Color.White else colors.textSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.nickname,
                style = PantryTheme.Typography.bodySemibold,
                color = if (isOwn) colors.accent else colors.textPrimary
            )
            Text(
                text = stringResource(R.string.leaderboard_row_detail, row.saved, row.wasted),
                style = PantryTheme.Typography.caption,
                color = colors.textMuted
            )
        }
        Text(
            text = "${row.score}",
            style = PantryTheme.Typography.bodySemibold,
            color = colors.textPrimary
        )
    }
}
