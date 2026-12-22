package com.patriziopezzilli.mypantry.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    dependencies: AppDependencies,
    onComplete: () -> Unit
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val scope = rememberCoroutineScope()

    val pages = listOf(
        Triple(Icons.Default.Kitchen, stringResource(R.string.onboarding_title_1), stringResource(R.string.onboarding_subtitle_1)),
        Triple(Icons.Default.Schedule, stringResource(R.string.onboarding_title_2), stringResource(R.string.onboarding_subtitle_2)),
        Triple(Icons.Default.NotificationsActive, stringResource(R.string.stay_updated), stringResource(R.string.enable_notifications_description))
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val isLastPage = pagerState.currentPage == pages.lastIndex

    fun finishOnboarding() {
        dependencies.prefs.hasSeenOnboarding = true
        dependencies.analytics.trackOnboardingCompleted()
        onComplete()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            dependencies.notifications.setEnabled(true)
            finishOnboarding()
        }
    }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.ONBOARDING)
        dependencies.analytics.trackOnboardingStarted()
    }

    LaunchedEffect(pagerState.currentPage) {
        Haptics.select()
        dependencies.analytics.trackOnboardingStep(pagerState.currentPage)
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = PantryTheme.Spacing.lg, vertical = PantryTheme.Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.lg)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { idx ->
                val page = pages[idx]
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OnboardingPageContent(
                        icon = page.first,
                        title = page.second,
                        subtitle = page.third
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (active) 24.dp else 8.dp,
                        animationSpec = PantryTheme.Animation.smooth(),
                        label = "dotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .width(width)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(if (active) colors.primary else colors.divider)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
            ) {
                PastelButton(
                    title = stringResource(if (isLastPage) R.string.enable_notifications else R.string.continue_text),
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    kind = PastelButtonKind.PRIMARY,
                    onClick = {
                        if (isLastPage) {
                            if (Build.VERSION.SDK_INT >= 33) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                scope.launch {
                                    dependencies.notifications.setEnabled(true)
                                    finishOnboarding()
                                }
                            }
                        } else {
                            scope.launch {
                                val next = pagerState.currentPage + 1
                                if (reduceMotion) pagerState.scrollToPage(next) else pagerState.animateScrollToPage(next)
                            }
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                        .clickable {
                            if (isLastPage) {
                                finishOnboarding()
                            } else {
                                scope.launch {
                                    val last = pages.lastIndex
                                    if (reduceMotion) pagerState.scrollToPage(last) else pagerState.animateScrollToPage(last)
                                }
                            }
                        }
                        .padding(horizontal = PantryTheme.Spacing.md),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(if (isLastPage) R.string.not_now else R.string.skip),
                        style = PantryTheme.Typography.subheadline,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}
