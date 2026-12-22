package com.patriziopezzilli.mypantry.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.patriziopezzilli.mypantry.MainActivity
import com.patriziopezzilli.mypantry.MyPantryApplication
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.DeepLink
import com.patriziopezzilli.mypantry.services.WidgetSnapshot

private object WidgetPalette {
    val paper = Color(0xFFF4EEE2)
    val ink = Color(0xFF26211C)
    val inkSoft = Color(0xFF5F564C)
    val tomato = Color(0xFFB23A27)
    val tomatoSoft = Color(0x1FB23A27)
}

class ExpiringWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpiringGlanceWidget()
}

class ConsumeProductAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val productId = parameters[PRODUCT_ID_KEY] ?: return
        val deps = (context.applicationContext as? MyPantryApplication)?.dependencies ?: return
        deps.liveActivities.consumeProduct(productId, "widget")
        deps.widgets.refresh()
    }

    companion object {
        val PRODUCT_ID_KEY = ActionParameters.Key<String>("productId")
    }
}

class ExpiringGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 120.dp),
            DpSize(250.dp, 120.dp),
            DpSize(250.dp, 240.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetSnapshot.load(context)
        provideContent {
            val size = androidx.glance.LocalSize.current
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = Uri.parse(DeepLink.Expiring.urlString("widget"))
            }
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetPalette.paper)
                    .padding(14.dp)
                    .clickable(actionStartActivity(openIntent))
            ) {
                if (size.width < 200.dp) {
                    SmallWidgetContent(context, snapshot)
                } else {
                    val limit = if (size.height >= 210.dp) 6 else 3
                    ListWidgetContent(context, snapshot, limit)
                }
            }
        }
    }

    @Composable
    private fun SmallWidgetContent(context: Context, snapshot: WidgetSnapshot) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Text(
                text = context.getString(R.string.widget_expiring_name),
                style = TextStyle(color = ColorProvider(WidgetPalette.ink), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${snapshot.expiringCount}",
                style = TextStyle(
                    color = ColorProvider(if (snapshot.expiringCount > 0) WidgetPalette.tomato else WidgetPalette.ink),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            val first = snapshot.items.firstOrNull()
            if (first != null) {
                Text(
                    text = "${first.emoji} ${first.name}",
                    style = TextStyle(color = ColorProvider(WidgetPalette.ink), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Text(
                    text = daysText(context, first.daysLeft()),
                    style = TextStyle(color = ColorProvider(WidgetPalette.tomato), fontSize = 11.sp)
                )
            } else {
                Text(
                    text = context.getString(R.string.widget_nothing_expiring),
                    style = TextStyle(color = ColorProvider(WidgetPalette.inkSoft), fontSize = 12.sp)
                )
            }
        }
    }

    @Composable
    private fun ListWidgetContent(context: Context, snapshot: WidgetSnapshot, limit: Int) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = context.getString(R.string.widget_expiring_name),
                    style = TextStyle(color = ColorProvider(WidgetPalette.ink), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (snapshot.atRisk != null) {
                    Text(
                        text = context.getString(R.string.widget_at_risk, snapshot.atRisk),
                        style = TextStyle(color = ColorProvider(WidgetPalette.tomato), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    )
                }
            }
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (snapshot.items.isEmpty()) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "✓ ${context.getString(R.string.widget_nothing_expiring)}",
                    style = TextStyle(color = ColorProvider(WidgetPalette.ink), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
            } else {
                snapshot.items.take(limit).forEach { item ->
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = item.emoji, style = TextStyle(fontSize = 16.sp))
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = item.name,
                                style = TextStyle(color = ColorProvider(WidgetPalette.ink), fontSize = 13.sp),
                                maxLines = 1
                            )
                            Text(
                                text = daysText(context, item.daysLeft()),
                                style = TextStyle(
                                    color = ColorProvider(if (item.daysLeft() <= 1) WidgetPalette.tomato else WidgetPalette.inkSoft),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                        Box(
                            modifier = GlanceModifier
                                .size(28.dp)
                                .cornerRadius(14.dp)
                                .background(WidgetPalette.tomatoSoft)
                                .clickable(
                                    actionRunCallback<ConsumeProductAction>(
                                        actionParametersOf(ConsumeProductAction.PRODUCT_ID_KEY to item.id)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                style = TextStyle(color = ColorProvider(WidgetPalette.tomato), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
                val hidden = snapshot.expiringCount - minOf(limit, snapshot.items.size)
                if (hidden > 0) {
                    Text(
                        text = context.getString(R.string.widget_more_items, hidden),
                        style = TextStyle(color = ColorProvider(WidgetPalette.inkSoft), fontSize = 11.sp)
                    )
                }
            }
        }
    }

    private fun daysText(context: Context, days: Int): String = when {
        days < 0 -> context.getString(R.string.badge_expired)
        days == 0 -> context.getString(R.string.badge_today)
        days == 1 -> context.getString(R.string.badge_tomorrow)
        else -> context.getString(R.string.badge_in_days, days)
    }
}
