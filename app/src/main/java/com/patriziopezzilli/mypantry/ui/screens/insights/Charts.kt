package com.patriziopezzilli.mypantry.ui.screens.insights

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.CategoryInsight
import com.patriziopezzilli.mypantry.core.InsightBucket
import com.patriziopezzilli.mypantry.core.UpcomingDay
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ConsumedVsWastedChartCard(
    buckets: List<InsightBucket>,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) return
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    var showTable by remember { mutableStateOf(false) }
    var targetScale by remember(buckets) { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(buckets) { targetScale = 1f }
    val animFraction by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "barChartAnim"
    )

    LabelCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            ChartCardHeader(
                title = stringResource(R.string.chart_consumed_vs_wasted),
                showTable = showTable,
                onToggleTable = { showTable = !showTable }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)) {
                LegendDot(color = colors.fresh, label = stringResource(R.string.series_consumed))
                LegendDot(color = colors.expired, label = stringResource(R.string.series_wasted))
            }

            if (showTable) {
                buckets.forEach { bucket ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatBucketDate(bucket.start), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                        Text(
                            text = "${bucket.consumed} · ${bucket.wasted}",
                            style = PantryTheme.Typography.caption,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                val maxVal = max(1, buckets.maxOf { it.consumed + it.wasted })
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .padding(top = 6.dp)
                ) {
                    val slotW = size.width / buckets.size.coerceAtLeast(1)
                    val barW = (slotW * 0.56f).coerceIn(6.dp.toPx(), 24.dp.toPx())
                    buckets.forEachIndexed { i, bucket ->
                        val centerX = slotW * i + slotW / 2f
                        val left = centerX - barW / 2f
                        val consumedH = (bucket.consumed.toFloat() / maxVal) * size.height * animFraction
                        val wastedH = (bucket.wasted.toFloat() / maxVal) * size.height * animFraction
                        if (consumedH > 0f) {
                            drawRoundRect(
                                color = colors.fresh,
                                topLeft = Offset(left, size.height - consumedH),
                                size = Size(barW, consumedH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                        if (wastedH > 0f) {
                            drawRoundRect(
                                color = colors.expired,
                                topLeft = Offset(left, size.height - consumedH - wastedH),
                                size = Size(barW, wastedH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WasteRateChartCard(
    buckets: List<InsightBucket>,
    modifier: Modifier = Modifier
) {
    val points = remember(buckets) { buckets.mapNotNull { b -> b.wasteRate?.let { b.start to it } } }
    if (points.size < 2) return
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    var showTable by remember { mutableStateOf(false) }
    var targetScale by remember(points) { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(points) { targetScale = 1f }
    val animFraction by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "lineChartAnim"
    )

    LabelCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            ChartCardHeader(
                title = stringResource(R.string.chart_waste_rate),
                showTable = showTable,
                onToggleTable = { showTable = !showTable }
            )
            if (showTable) {
                points.forEach { (date, rate) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatBucketDate(date), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                        Text("${(rate * 100).roundToInt()}%", style = PantryTheme.Typography.caption, color = colors.expired)
                    }
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .padding(vertical = 8.dp)
                ) {
                    val path = Path()
                    val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                    points.forEachIndexed { idx, (_, rate) ->
                        val x = idx * stepX
                        val y = size.height * (1f - (rate.toFloat().coerceIn(0f, 1f) * animFraction))
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        drawCircle(colors.expired, radius = 4.dp.toPx(), center = Offset(x, y))
                    }
                    drawPath(path, color = colors.expired, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
fun CategoryBreakdownChartCard(
    categories: List<CategoryInsight>,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val maxTotal = max(1, categories.maxOf { it.consumed + it.wasted })
    var showTable by remember { mutableStateOf(false) }
    var targetScale by remember(categories) { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(categories) { targetScale = 1f }
    val animFraction by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "catChartAnim"
    )

    LabelCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            ChartCardHeader(
                title = stringResource(R.string.chart_by_category),
                showTable = showTable,
                onToggleTable = { showTable = !showTable }
            )
            if (showTable) {
                categories.take(6).forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(cat.name, style = PantryTheme.Typography.caption, color = colors.textPrimary)
                        Text("${cat.consumed} / ${cat.wasted}", style = PantryTheme.Typography.caption, color = colors.textSecondary)
                    }
                }
            } else {
                categories.take(6).forEach { cat ->
                    val total = cat.consumed + cat.wasted
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.name,
                                style = PantryTheme.Typography.caption,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${cat.consumed} / ${cat.wasted}",
                                style = PantryTheme.Typography.caption,
                                color = colors.textSecondary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.bgSurface)
                        ) {
                            if (total > 0) {
                                val consumedFraction = (cat.consumed.toFloat() / maxTotal) * animFraction
                                val wastedFraction = (cat.wasted.toFloat() / maxTotal) * animFraction
                                if (consumedFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(consumedFraction)
                                            .height(8.dp)
                                            .background(colors.fresh)
                                    )
                                }
                                if (wastedFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(wastedFraction)
                                            .height(8.dp)
                                            .background(colors.expired)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpcomingExpirationsChartCard(
    upcoming: List<UpcomingDay>,
    modifier: Modifier = Modifier
) {
    if (upcoming.isEmpty() || upcoming.all { it.count == 0 }) return
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val maxCount = max(1, upcoming.maxOf { it.count })
    var showTable by remember { mutableStateOf(false) }
    var targetScale by remember(upcoming) { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(upcoming) { targetScale = 1f }
    val animFraction by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
        label = "upcomingAnim"
    )

    LabelCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            ChartCardHeader(
                title = stringResource(R.string.chart_upcoming),
                showTable = showTable,
                onToggleTable = { showTable = !showTable }
            )
            if (showTable) {
                upcoming.filter { it.count > 0 }.forEach { day ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatBucketDate(day.date), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                        Text("${day.count}", style = PantryTheme.Typography.caption, color = colors.expiring)
                    }
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .padding(top = 6.dp)
                ) {
                    val slotW = size.width / upcoming.size.coerceAtLeast(1)
                    val barW = (slotW * 0.6f).coerceIn(4.dp.toPx(), 18.dp.toPx())
                    upcoming.forEachIndexed { idx, day ->
                        val h = (day.count.toFloat() / maxCount) * size.height * animFraction
                        if (h > 0f) {
                            val barColor = if (idx <= 3) colors.expiring else colors.accent
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(slotW * idx + (slotW - barW) / 2f, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCardHeader(
    title: String,
    showTable: Boolean,
    onToggleTable: () -> Unit
) {
    val colors = PantryTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = PantryTheme.Typography.sectionHeading,
            color = colors.textPrimary
        )
        IconButton(onClick = onToggleTable, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = if (showTable) Icons.Rounded.BarChart else Icons.Rounded.TableRows,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = PantryTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(text = label, style = PantryTheme.Typography.caption, color = colors.textSecondary)
    }
}

private fun formatBucketDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(date)
}
