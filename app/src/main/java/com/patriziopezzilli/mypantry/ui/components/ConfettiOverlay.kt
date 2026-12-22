package com.patriziopezzilli.mypantry.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class ConfettiPiece(
    val color: Color,
    val isCircle: Boolean,
    val xFraction: Float,
    val rotation: Float,
    val scale: Float,
    val delayMs: Int,
    val swayPx: Float
)

@Composable
fun ConfettiView(modifier: Modifier = Modifier) {
    val colors = PantryTheme.colors
    val palette = remember(colors) {
        listOf(colors.primary, colors.olive, colors.mustard, colors.chartSeries1, colors.cardBackground)
    }
    val pieces = remember(palette) {
        List(80) { index ->
            ConfettiPiece(
                color = palette[index % palette.size],
                isCircle = index % 2 == 0,
                xFraction = Random.nextFloat(),
                rotation = Random.nextFloat() * 360f,
                scale = 0.5f + Random.nextFloat() * 0.7f,
                delayMs = Random.nextInt(0, 500),
                swayPx = (Random.nextFloat() - 0.5f) * 90f
            )
        }
    }
    val progressList = remember { pieces.map { Animatable(0f) } }

    LaunchedEffect(Unit) {
        pieces.forEachIndexed { index, piece ->
            launch {
                delay(piece.delayMs.toLong())
                progressList[index].animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2500, easing = FastOutLinearInEasing)
                )
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        pieces.forEachIndexed { index, piece ->
            val p = progressList[index].value
            if (p <= 0f || p >= 1f) return@forEachIndexed
            val x = piece.xFraction * size.width + piece.swayPx * p
            val y = -30f + (size.height + 160f) * p
            val alpha = (1f - p).coerceIn(0f, 1f)
            val rot = piece.rotation + 720f * p
            val w = 10.dp.toPx() * piece.scale
            val h = if (piece.isCircle) w else 12.dp.toPx() * piece.scale

            rotate(degrees = rot, pivot = Offset(x, y)) {
                if (piece.isCircle) {
                    drawCircle(
                        color = piece.color.copy(alpha = alpha),
                        radius = w / 2f,
                        center = Offset(x, y)
                    )
                } else {
                    drawRect(
                        color = piece.color.copy(alpha = alpha),
                        topLeft = Offset(x - w / 2f, y - h / 2f),
                        size = Size(w, h)
                    )
                }
            }
        }
    }
}

@Composable
fun CelebrationOverlay(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    durationMs: Long = 3000L
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    var appeared by remember { mutableStateOf(false) }
    val scale = remember { Animatable(if (reduceMotion) 1f else 0.6f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        Haptics.celebrate()
        appeared = true
        launch { alpha.animateTo(1f, tween(250)) }
        if (!reduceMotion) {
            launch { scale.animateTo(1f, PantryTheme.Animation.bouncy()) }
        }
        delay(durationMs)
        alpha.animateTo(0f, tween(250))
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        LabelCard(
            radius = PantryTheme.Radius.large,
            contentPadding = PantryTheme.Spacing.xl,
            modifier = Modifier
                .padding(PantryTheme.Spacing.lg)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                Spacer(modifier = Modifier.height(PantryTheme.Spacing.sm))
                StampView(
                    text = stringResource(R.string.stamp_bravo),
                    color = colors.primary,
                    icon = icon,
                    rotation = -8f,
                    modifier = Modifier.graphicsLayer {
                        scaleX = 2.1f
                        scaleY = 2.1f
                    }
                )
                Spacer(modifier = Modifier.height(PantryTheme.Spacing.sm))
                Text(
                    text = title,
                    style = PantryTheme.Typography.title,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = PantryTheme.Typography.body,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (!reduceMotion && appeared) {
            ConfettiView()
        }
    }
}
