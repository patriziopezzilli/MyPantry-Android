package com.patriziopezzilli.mypantry.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun AnalyticsConsentScreen(
    onAnswer: (Boolean) -> Unit
) {
    val colors = PantryTheme.colors

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = PantryTheme.Spacing.lg, vertical = PantryTheme.Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(1f))

            OnboardingPageContent(
                icon = Icons.Default.BarChart,
                title = stringResource(R.string.consent_title),
                subtitle = stringResource(R.string.consent_message)
            )

            Spacer(modifier = Modifier.height(PantryTheme.Spacing.lg))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.consent_promise),
                    style = PantryTheme.Typography.caption,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
            ) {
                PastelButton(
                    title = stringResource(R.string.consent_accept),
                    icon = Icons.Default.Check,
                    kind = PastelButtonKind.PRIMARY,
                    onClick = {
                        Haptics.success()
                        onAnswer(true)
                    }
                )

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                        .clickable {
                            Haptics.tap()
                            onAnswer(false)
                        }
                        .padding(horizontal = PantryTheme.Spacing.md),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.consent_decline),
                        style = PantryTheme.Typography.subheadline,
                        color = colors.textSecondary
                    )
                }

                Text(
                    text = stringResource(R.string.consent_footnote),
                    style = PantryTheme.Typography.caption,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun OnboardingPageContent(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val shadowColor = colors.textPrimary.copy(alpha = 0.16f)

    Column(
        modifier = modifier.padding(horizontal = PantryTheme.Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xl)
    ) {
        Box(
            modifier = Modifier
                .size(180.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(CircleShape)
                .background(colors.cardBackground)
                .border(0.5.dp, colors.divider, CircleShape)
                .drawBehind {
                    val inset = 8.dp.toPx()
                    drawCircle(
                        color = colors.textPrimary.copy(alpha = 0.25f),
                        radius = (size.minDimension / 2f) - inset,
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(64.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            Text(
                text = title,
                style = PantryTheme.Typography.largeTitle,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = PantryTheme.Typography.aside,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
