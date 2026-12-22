package com.patriziopezzilli.mypantry.ui.screens.insights

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.CO2Estimate
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.WeeklyRecap
import com.patriziopezzilli.mypantry.ui.components.DoubleRule
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.StampView
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyRecapScreen(
    recap: WeeklyRecap,
    currencyCode: String,
    onShareTracked: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.recap_title),
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.done), tint = colors.textPrimary)
                        }
                    }
                )
            },
            bottomBar = {
                if (recap.hasActivity) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(PantryTheme.Spacing.md)
                    ) {
                        PastelButton(
                            title = stringResource(R.string.recap_share),
                            kind = PastelButtonKind.PRIMARY,
                            icon = Icons.Rounded.Share,
                            onClick = {
                                Haptics.perform(view, Haptics.TAP)
                                onShareTracked()
                                shareRecapImage(context, recap, currencyCode)
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (!recap.hasActivity) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Share,
                        title = stringResource(R.string.recap_empty_title),
                        subtitle = stringResource(R.string.recap_empty_subtitle)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(PantryTheme.Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                ) {
                    LabelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.recap_title).uppercase(),
                                style = PantryTheme.Typography.labelCaps,
                                color = colors.accent
                            )
                            Text(
                                text = recap.periodText(),
                                style = PantryTheme.Typography.heroDisplay,
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            DoubleRule()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                RecapMetric(
                                    value = recap.saved.toString(),
                                    label = stringResource(R.string.recap_saved_label)
                                )
                                RecapMetric(
                                    value = recap.streak.toString(),
                                    label = stringResource(R.string.recap_streak_label)
                                )
                                if (recap.moneySaved > 0) {
                                    RecapMetric(
                                        value = Money.format(recap.moneySaved, currencyCode),
                                        label = stringResource(R.string.recap_money_label)
                                    )
                                }
                            }

                            if (recap.isWasteFree) {
                                StampView(
                                    text = stringResource(R.string.recap_waste_free_stamp),
                                    color = colors.fresh
                                )
                            } else if (recap.wasted > 0) {
                                Text(
                                    text = if (recap.wasted == 1) {
                                        stringResource(R.string.recap_wasted_one)
                                    } else {
                                        stringResource(R.string.recap_wasted, recap.wasted)
                                    },
                                    style = PantryTheme.Typography.caption,
                                    color = colors.expired
                                )
                            }

                            if (recap.co2Saved > 0.05) {
                                Text(
                                    text = stringResource(R.string.co2_saved, CO2Estimate.text(recap.co2Saved)),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.fresh,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (recap.topConsumed.isNotEmpty()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.recap_top_label),
                                        style = PantryTheme.Typography.labelCaps,
                                        color = colors.textMuted
                                    )
                                    Text(
                                        text = recap.topConsumed.joinToString(" · "),
                                        style = PantryTheme.Typography.bodySemibold,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            if (recap.frozen > 0) {
                                Text(
                                    text = if (recap.frozen == 1) {
                                        stringResource(R.string.recap_frozen_one)
                                    } else {
                                        stringResource(R.string.recap_frozen, recap.frozen)
                                    },
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun RecapMetric(value: String, label: String) {
    val colors = PantryTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = PantryTheme.Typography.kpiNumber, color = colors.textPrimary)
        Text(text = label, style = PantryTheme.Typography.caption, color = colors.textSecondary, textAlign = TextAlign.Center)
    }
}

private fun shareRecapImage(context: Context, recap: WeeklyRecap, currencyCode: String) {
    val width = 1080
    val height = 1350
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    // Paper cream background
    canvas.drawColor(0xFFF4EEE2.toInt())

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB23A27.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    canvas.drawRoundRect(RectF(48f, 48f, width - 48f, height - 48f), 36f, 36f, borderPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB23A27.toInt()
        textSize = 40f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(context.getString(R.string.recap_title).uppercase(), width / 2f, 160f, titlePaint)

    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF26211C.toInt()
        textSize = 72f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(recap.periodText(), width / 2f, 260f, heroPaint)

    val kpiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF26211C.toInt()
        textSize = 92f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6B6258.toInt()
        textSize = 36f
        textAlign = Paint.Align.CENTER
    }

    canvas.drawText(recap.saved.toString(), width / 2f, 440f, kpiPaint)
    canvas.drawText(context.getString(R.string.recap_saved_label), width / 2f, 496f, subPaint)

    canvas.drawText(recap.streak.toString(), width / 2f, 640f, kpiPaint)
    canvas.drawText(context.getString(R.string.recap_streak_label), width / 2f, 696f, subPaint)

    var nextY = 780f
    if (recap.moneySaved > 0) {
        canvas.drawText(Money.format(recap.moneySaved, currencyCode), width / 2f, nextY, kpiPaint)
        canvas.drawText(context.getString(R.string.recap_money_label), width / 2f, nextY + 54f, subPaint)
        nextY += 130f
    }

    if (recap.co2Saved > 0.05) {
        val ecoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E7B58.toInt()
            textSize = 38f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(context.getString(R.string.co2_saved, CO2Estimate.text(recap.co2Saved)), width / 2f, nextY, ecoPaint)
        nextY += 64f
    }

    if (recap.frozen > 0) {
        val frozenText = if (recap.frozen == 1) {
            context.getString(R.string.recap_frozen_one)
        } else {
            context.getString(R.string.recap_frozen, recap.frozen)
        }
        canvas.drawText(frozenText, width / 2f, nextY, subPaint)
        nextY += 56f
    }

    if (recap.topConsumed.isNotEmpty()) {
        canvas.drawText(recap.topConsumed.joinToString(" · "), width / 2f, nextY, subPaint)
        nextY += 64f
    }

    if (recap.isWasteFree) {
        canvas.save()
        val stampY = maxOf(nextY + 20f, 1180f)
        canvas.rotate(-6f, width / 2f, stampY)
        val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3E7B58.toInt()
            textSize = 48f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(context.getString(R.string.recap_waste_free_stamp), width / 2f, stampY, stampPaint)
        canvas.restore()
    } else if (recap.wasted > 0) {
        val wastedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB23A27.toInt()
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        val wastedText = if (recap.wasted == 1) {
            context.getString(R.string.recap_wasted_one)
        } else {
            context.getString(R.string.recap_wasted, recap.wasted)
        }
        canvas.drawText(wastedText, width / 2f, maxOf(nextY + 20f, 1180f), wastedPaint)
    }

    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(dir, "recap.png")
    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.recap_title)))
}
