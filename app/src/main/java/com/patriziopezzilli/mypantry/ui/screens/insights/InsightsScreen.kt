package com.patriziopezzilli.mypantry.ui.screens.insights

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.CO2Estimate
import com.patriziopezzilli.mypantry.core.InsightEvent
import com.patriziopezzilli.mypantry.core.InsightsCalculator
import com.patriziopezzilli.mypantry.core.InsightsPeriod
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.MoneyAtRisk
import com.patriziopezzilli.mypantry.core.WeeklyRecap
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.ReviewPolicy
import com.patriziopezzilli.mypantry.ui.components.DottedLeader
import com.patriziopezzilli.mypantry.ui.components.DoubleRule
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.screens.settings.LeaderboardOptInSheet
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    dependencies: AppDependencies,
    onOpenSettings: () -> Unit,
    onOpenRecap: (WeeklyRecap) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val events by dependencies.store.eventsFlow.collectAsState()
    val patterns by dependencies.store.patternsFlow.collectAsState()
    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val streak by dependencies.store.streakFlow.collectAsState(initial = null)
    val currencyCode by dependencies.currency.chosenCodeFlow.collectAsState()
    val effectiveCurrency = currencyCode ?: Money.regionCode

    var period by remember { mutableStateOf(InsightsPeriod.MONTH) }
    var selectedSection by remember { mutableIntStateOf(0) } // 0: My stats, 1: Leaderboard
    var showLeaderboardOptIn by remember { mutableStateOf(false) }
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 840
    val now = dependencies.clock.now()

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.INSIGHTS)
    }
    LaunchedEffect(selectedSection) {
        if (selectedSection == 1 && !isWideScreen) {
            dependencies.analytics.trackScreen(AnalyticsService.Screen.LEADERBOARD)
        }
    }

    val allProducts = remember(categories) { categories.flatMap { it.activeProducts } }
    val insightEvents = remember(events) { events.map { InsightEvent(it) } }
    val categoryNames = remember(categories) { categories.associate { it.id to it.name } }
    val activeExpirations = remember(allProducts) {
        allProducts.filter { !it.isFrozen }.map { it.expirationDate }
    }
    val patternPairs = remember(patterns) {
        patterns.filter { it.consumptionCount >= 2 }.map { it.productName to it.averageDays }
    }
    val listPairs = remember(shoppingLists) { shoppingLists.map { it.isPurchased to it.items.size } }
    val atRiskTotal = remember(allProducts, now) {
        MoneyAtRisk.total(
            products = allProducts.filter { !it.isFrozen }.map { it.entity },
            now = now
        )
    }
    val atRiskThisWeek = remember(allProducts, now) {
        MoneyAtRisk.today(
            products = allProducts.filter { !it.isFrozen }.map { it.entity },
            now = now
        )
    }

    val insights = remember(period, insightEvents, activeExpirations, categoryNames, patternPairs, listPairs, streak, atRiskTotal, now) {
        InsightsCalculator.compute(
            period = period,
            events = insightEvents,
            activeExpirations = activeExpirations,
            categoryNames = categoryNames,
            consumptionPatterns = patternPairs,
            shoppingLists = listPairs,
            streak = (streak?.currentStreak ?: 0) to (streak?.longestStreak ?: 0),
            atRisk = atRiskTotal,
            now = now
        )
    }

    val weeklyRecap = remember(insightEvents, activeExpirations, categoryNames, patternPairs, listPairs, streak, atRiskTotal, now) {
        val weekInsights = InsightsCalculator.compute(
            period = InsightsPeriod.WEEK,
            events = insightEvents,
            activeExpirations = activeExpirations,
            categoryNames = categoryNames,
            consumptionPatterns = patternPairs,
            shoppingLists = listPairs,
            streak = (streak?.currentStreak ?: 0) to (streak?.longestStreak ?: 0),
            atRisk = atRiskTotal,
            now = now
        )
        WeeklyRecap.from(weekInsights, now)
    }
    LaunchedEffect(weeklyRecap.isWasteFree) {
        if (weeklyRecap.isWasteFree) {
            dependencies.review.recordHappyMoment(ReviewPolicy.HappyMoment.WASTE_FREE_WEEK)
        }
    }

    BackHandler(enabled = showLeaderboardOptIn) { showLeaderboardOptIn = false }

    Box(modifier = Modifier.fillMaxSize()) {
    PaperBackground(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = PantryTheme.Spacing.md,
                end = PantryTheme.Spacing.md,
                top = PantryTheme.Spacing.md,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                    Text(
                        text = stringResource(R.string.insights_tab),
                        style = PantryTheme.Typography.largeDisplay,
                        color = colors.textPrimary
                    )
                    DoubleRule()

                    if (!isWideScreen) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                .background(colors.bgSurface)
                                .padding(4.dp)
                        ) {
                            listOf(
                                0 to stringResource(R.string.my_stats),
                                1 to stringResource(R.string.leaderboard_title)
                            ).forEach { (idx, label) ->
                                val active = selectedSection == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                        .background(if (active) colors.bgElevated else Color.Transparent)
                                        .pressScaleClickable(scaleDown = 0.97f) {
                                            Haptics.perform(view, Haptics.SELECT)
                                            selectedSection = idx
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = PantryTheme.Typography.caption,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (active) colors.textPrimary else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (isWideScreen || selectedSection == 0) {
                    // Period Selector with animated pill transitions
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        InsightsPeriod.entries.forEach { candidate ->
                            val active = period == candidate
                            val pillBg by animateColorAsState(
                                targetValue = if (active) colors.accent else colors.bgElevated,
                                animationSpec = PantryTheme.Animation.quick(),
                                label = "periodBg"
                            )
                            val pillBorder by animateColorAsState(
                                targetValue = if (active) colors.accent else colors.border,
                                animationSpec = PantryTheme.Animation.quick(),
                                label = "periodBorder"
                            )
                            val pillFg by animateColorAsState(
                                targetValue = if (active) Color.White else colors.textPrimary,
                                animationSpec = PantryTheme.Animation.quick(),
                                label = "periodFg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                    .background(pillBg)
                                    .border(1.dp, pillBorder, RoundedCornerShape(PantryTheme.Radius.chip))
                                    .pressScaleClickable(scaleDown = 0.95f) {
                                        Haptics.perform(view, Haptics.SELECT)
                                        period = candidate
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(candidate.titleRes),
                                    style = PantryTheme.Typography.caption,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillFg
                                )
                            }
                        }
                    }
                    }
                }
            }

            if (isWideScreen || selectedSection == 0) {
            item {
                if (weeklyRecap.hasActivity) {
                    WeeklyRecapCard(
                        recap = weeklyRecap,
                        onClick = {
                            dependencies.analytics.trackRecapOpened("insights")
                            onOpenRecap(weeklyRecap)
                        }
                    )
                } else {
                    LabelCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScaleClickable(scaleDown = 0.98f) {
                                Haptics.perform(view, Haptics.TAP)
                                dependencies.analytics.trackRecapOpened("insights")
                                onOpenRecap(weeklyRecap)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.recap_open),
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.textPrimary
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted)
                        }
                    }
                }
            }

            if (!insights.hasActivity && atRiskTotal <= 0.0) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.BarChart,
                            title = stringResource(R.string.insights_empty_title),
                            subtitle = stringResource(R.string.insights_empty_subtitle)
                        )
                    }
                }
            } else {
                // KPI Grid (2x2)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            KpiCard(
                                label = stringResource(R.string.kpi_saved),
                                value = insights.saved.toString(),
                                accent = colors.fresh,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = stringResource(R.string.kpi_wasted),
                                value = insights.wasted.toString(),
                                accent = colors.expired,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            KpiCard(
                                label = stringResource(R.string.kpi_waste_rate),
                                value = insights.wasteRate?.let { "${(it * 100).roundToInt()}%" } ?: "–",
                                accent = colors.expiring,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = stringResource(R.string.kpi_streak),
                                value = stringResource(R.string.streak_short_days, insights.currentStreak),
                                accent = colors.accent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // CO2 Card
                if (insights.co2Saved > 0.05) {
                    item {
                        LabelCard(tint = colors.freshSoft) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                                ) {
                                    Icon(Icons.Rounded.Eco, contentDescription = null, tint = colors.fresh, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = stringResource(R.string.co2_saved, CO2Estimate.text(insights.co2Saved)),
                                        style = PantryTheme.Typography.bodySemibold,
                                        color = colors.fresh
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.co2_source),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Money / Wallet Card
                item {
                    LabelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Wallet, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.money_title),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                            }
                            if (!insights.money.hasData) {
                                Text(
                                    text = stringResource(R.string.money_empty),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MoneyStat(stringResource(R.string.money_saved), Money.format(insights.money.saved, effectiveCurrency), colors.fresh)
                                    MoneyStat(stringResource(R.string.money_spent), Money.format(insights.money.spent, effectiveCurrency), colors.textPrimary)
                                    MoneyStat(stringResource(R.string.money_at_risk), Money.format(insights.money.atRisk, effectiveCurrency), colors.expiring)
                                }
                                if (insights.money.wasted > 0.0) {
                                    Text(
                                        text = "${Money.format(insights.money.wasted, effectiveCurrency)} ${stringResource(R.string.money_wasted_label)}",
                                        style = PantryTheme.Typography.caption,
                                        color = colors.expired
                                    )
                                }
                                val diff = insights.money.wastedChange
                                if (diff != 0.0) {
                                    Text(
                                        text = if (diff < 0.0) {
                                            stringResource(R.string.money_less_than_before, Money.format(abs(diff), effectiveCurrency))
                                        } else {
                                            stringResource(R.string.money_more_than_before, Money.format(abs(diff), effectiveCurrency))
                                        },
                                        style = PantryTheme.Typography.caption,
                                        color = if (diff < 0.0) colors.fresh else colors.expired
                                    )
                                }
                                if (atRiskThisWeek > 0.0) {
                                    Text(
                                        text = stringResource(R.string.money_at_risk_this_week, Money.format(atRiskThisWeek, effectiveCurrency)),
                                        style = PantryTheme.Typography.caption,
                                        color = colors.expiring
                                    )
                                }
                            }
                        }
                    }
                }

                // Charts
                item { ConsumedVsWastedChartCard(insights.buckets) }
                item { WasteRateChartCard(insights.buckets) }
                item { CategoryBreakdownChartCard(insights.categories) }
                item { UpcomingExpirationsChartCard(insights.upcoming) }

                // Top Consumed & Wasted & Fastest
                if (insights.topConsumed.isNotEmpty()) {
                    item {
                        LabelCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.top_consumed),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                                insights.topConsumed.forEach { itemCount ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(itemCount.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                                        DottedLeader(modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                        Text(itemCount.count.toString(), style = PantryTheme.Typography.bodySemibold, color = colors.fresh)
                                    }
                                }
                            }
                        }
                    }
                }
                if (insights.topWasted.isNotEmpty()) {
                    item {
                        LabelCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.top_wasted),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                                insights.topWasted.forEach { itemCount ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(itemCount.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                                        DottedLeader(modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                        Text(itemCount.count.toString(), style = PantryTheme.Typography.bodySemibold, color = colors.expired)
                                    }
                                }
                            }
                        }
                    }
                }
                if (insights.fastestProducts.isNotEmpty() || insights.averageDaysToConsume != null) {
                    item {
                        LabelCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.fastest_products),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                                insights.averageDaysToConsume?.let { avg ->
                                    Text(
                                        text = stringResource(R.string.average_days_to_consume, avg),
                                        style = PantryTheme.Typography.caption,
                                        color = colors.textSecondary
                                    )
                                }
                                insights.fastestProducts.forEach { itemCount ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(itemCount.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                                        DottedLeader(modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                        Text(
                                            text = stringResource(R.string.streak_short_days, itemCount.count),
                                            style = PantryTheme.Typography.bodySemibold,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (insights.shopping.total > 0) {
                    item {
                        LabelCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.shopping_stats),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.shopping_completed, insights.shopping.completed, insights.shopping.total),
                                    style = PantryTheme.Typography.body,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = stringResource(R.string.shopping_average_items, insights.shopping.averageItems),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
            }

            if (isWideScreen || selectedSection == 1) {
                item {
                    LeaderboardView(
                        service = dependencies.leaderboard,
                        onJoin = { showLeaderboardOptIn = true }
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showLeaderboardOptIn,
        enter = slideInVertically(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick()),
        exit = slideOutVertically(PantryTheme.Animation.quick()) { it } + fadeOut(PantryTheme.Animation.quick())
    ) {
        LeaderboardOptInSheet(
            service = dependencies.leaderboard,
            onDismiss = { showLeaderboardOptIn = false }
        )
    }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    LabelCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label.uppercase(),
                style = PantryTheme.Typography.labelCaps,
                color = colors.textMuted
            )
            Text(
                text = value,
                style = PantryTheme.Typography.kpiNumber,
                color = accent
            )
        }
    }
}

@Composable
private fun MoneyStat(label: String, value: String, color: Color) {
    val colors = PantryTheme.colors
    Column {
        Text(text = label, style = PantryTheme.Typography.caption, color = colors.textMuted)
        Text(text = value, style = PantryTheme.Typography.bodySemibold, color = color)
    }
}
