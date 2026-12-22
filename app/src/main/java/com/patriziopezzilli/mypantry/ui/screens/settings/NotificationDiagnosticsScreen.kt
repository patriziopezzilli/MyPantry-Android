package com.patriziopezzilli.mypantry.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationDiagnosticsScreen(
    dependencies: AppDependencies,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()
    var diag by remember { mutableStateOf(dependencies.notifications.diagnostics()) }
    var testStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.NOTIFICATION_DIAGNOSTICS)
    }

    val dateTimeFormatter = remember {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.getDefault())
    }
    fun formatDateTime(millis: Long?): String? = millis?.let {
        dateTimeFormatter.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.notification_diagnostics),
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            diag = dependencies.notifications.diagnostics()
                        }) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh_action),
                                tint = colors.textPrimary
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(PantryTheme.Spacing.md),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                item {
                    LabelCard {
                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            DiagnosticRow(
                                label = stringResource(R.string.permission_status),
                                value = stringResource(if (diag.isAuthorized) R.string.status_authorized else R.string.status_denied)
                            )
                            DiagnosticRow(
                                label = stringResource(R.string.reminders_enabled),
                                value = stringResource(if (diag.isEnabled) R.string.yes else R.string.no)
                            )
                            DiagnosticRow(
                                label = stringResource(R.string.scheduled_notifications),
                                value = diag.scheduledCount.toString()
                            )
                            DiagnosticRow(
                                label = stringResource(R.string.next_notification),
                                value = formatDateTime(diag.nextFireDate) ?: stringResource(R.string.none_value)
                            )
                            diag.nextBody?.takeIf { it.isNotBlank() }?.let { body ->
                                Text(
                                    text = body,
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                            DiagnosticRow(
                                label = stringResource(R.string.last_update_check),
                                value = formatDateTime(diag.lastResync) ?: stringResource(R.string.never_value)
                            )
                        }
                    }
                }

                item {
                    PastelButton(
                        title = stringResource(R.string.send_test_notification),
                        kind = PastelButtonKind.PRIMARY,
                        onClick = {
                            scope.launch {
                                val sent = dependencies.notifications.sendTestNotification()
                                diag = dependencies.notifications.diagnostics()
                                testStatus = if (sent) {
                                    context.getString(R.string.test_notification_sent)
                                } else {
                                    context.getString(R.string.test_notification_failed)
                                }
                            }
                        }
                    )
                }

                if (!diag.isAuthorized) {
                    item {
                        PastelButton(
                            title = stringResource(R.string.open_settings),
                            kind = PastelButtonKind.SECONDARY,
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                )
                            }
                        )
                    }
                }

                if (testStatus != null) {
                    item {
                        Text(
                            text = testStatus!!,
                            style = PantryTheme.Typography.caption,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val colors = PantryTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = PantryTheme.Typography.body, color = colors.textPrimary)
        Text(text = value, style = PantryTheme.Typography.bodySemibold, color = colors.accent)
    }
}
