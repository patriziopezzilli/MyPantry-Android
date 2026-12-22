package com.patriziopezzilli.mypantry.ui.screens.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.CurrencySettings
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.export.ExportScope
import com.patriziopezzilli.mypantry.core.export.PantryExporter
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.LabelHeading
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

private enum class SettingsSubRoute {
    NONE, DIAGNOSTICS, CURRENCY, INVITE, JOIN, LEADERBOARD, PRIVACY, TERMS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    dependencies: AppDependencies,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val pantryCode by dependencies.sharing.pantryCodeFlow.collectAsState()
    val sharingBusy by dependencies.sharing.isBusy.collectAsState()
    val sharingError by dependencies.sharing.errorMessage.collectAsState()
    val leaderboardTeam by dependencies.leaderboard.teamFlow.collectAsState()
    val chosenCurrency by dependencies.currency.chosenCodeFlow.collectAsState()
    val liveRevision by dependencies.liveActivities.revision.collectAsState()
    val liveShoppingEnabled = remember(liveRevision) { dependencies.liveActivities.isShoppingEnabled }
    val liveExpiringEnabled = remember(liveRevision) { dependencies.liveActivities.isExpiringEnabled }

    var route by remember { mutableStateOf(SettingsSubRoute.NONE) }
    var notificationsOn by remember { mutableStateOf(dependencies.notifications.isEnabled) }
    var analyticsOn by remember { mutableStateOf(dependencies.analytics.isEnabled) }
    var hapticsOn by remember { mutableStateOf(Haptics.isEnabled) }
    var confirmLeavePantry by remember { mutableStateOf(false) }
    var showNotificationsBlockedDialog by remember { mutableStateOf(false) }
    var codeCopied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.SETTINGS)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        scope.launch {
            notificationsOn = dependencies.notifications.setEnabled(granted)
            dependencies.analytics.trackNotificationsToggled(granted)
            if (!granted) showNotificationsBlockedDialog = true
        }
    }

    BackHandler(enabled = route != SettingsSubRoute.NONE) {
        route = SettingsSubRoute.NONE
    }

    val reduceMotion = PantryTheme.reduceMotion
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (targetState != SettingsSubRoute.NONE) {
                (slideInHorizontally(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeOut(PantryTheme.Animation.quick()))
            } else {
                (slideInHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { it } + fadeOut(PantryTheme.Animation.quick()))
            }
        },
        label = "settingsSubRoute"
    ) { activeRoute ->
        when (activeRoute) {
            SettingsSubRoute.DIAGNOSTICS -> {
                NotificationDiagnosticsScreen(dependencies = dependencies, onBack = { route = SettingsSubRoute.NONE })
            }
            SettingsSubRoute.CURRENCY -> {
                CurrencyPickerScreen(currencySettings = dependencies.currency, onBack = { route = SettingsSubRoute.NONE })
            }
            SettingsSubRoute.INVITE -> {
                val activeCode = pantryCode
                if (activeCode != null) {
                    InviteSheet(pantryCode = activeCode, onDismiss = { route = SettingsSubRoute.NONE })
                }
            }
            SettingsSubRoute.JOIN -> {
                JoinPantrySheet(sharing = dependencies.sharing, onDismiss = { route = SettingsSubRoute.NONE })
            }
            SettingsSubRoute.LEADERBOARD -> {
                LeaderboardOptInSheet(service = dependencies.leaderboard, onDismiss = { route = SettingsSubRoute.NONE })
            }
            SettingsSubRoute.PRIVACY -> {
                LegalDetailScreen(
                    title = stringResource(R.string.privacy_policy),
                    content = stringResource(R.string.privacy_policy_content),
                    onBack = { route = SettingsSubRoute.NONE }
                )
            }
            SettingsSubRoute.TERMS -> {
                LegalDetailScreen(
                    title = stringResource(R.string.terms_of_use),
                    content = stringResource(R.string.terms_of_use_content),
                    onBack = { route = SettingsSubRoute.NONE }
                )
            }
            SettingsSubRoute.NONE -> {

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.settings),
                            style = PantryTheme.Typography.title,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.done), tint = colors.textPrimary)
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(PantryTheme.Spacing.md),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                // Notifications
                item {
                    LabelHeading(title = stringResource(R.string.notifications))
                }
                item {
                    LabelCard {
                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = colors.primary)
                                    Column {
                                        Text(stringResource(R.string.notifications), style = PantryTheme.Typography.body, color = colors.textPrimary)
                                        Text(stringResource(R.string.notifications_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                                    }
                                }
                                Switch(
                                    checked = notificationsOn && dependencies.notifications.isAuthorized(),
                                    onCheckedChange = { want ->
                                        if (want && Build.VERSION.SDK_INT >= 33 && !dependencies.notifications.isAuthorized()) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            scope.launch {
                                                notificationsOn = dependencies.notifications.setEnabled(want)
                                                dependencies.analytics.trackNotificationsToggled(notificationsOn)
                                                if (want && !dependencies.notifications.isAuthorized()) {
                                                    showNotificationsBlockedDialog = true
                                                }
                                            }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primary)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.live_activity_shopping), style = PantryTheme.Typography.body, color = colors.textPrimary)
                                    Text(stringResource(R.string.live_activity_shopping_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = liveShoppingEnabled,
                                    onCheckedChange = { dependencies.liveActivities.isShoppingEnabled = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primary)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.live_activity_expiring), style = PantryTheme.Typography.body, color = colors.textPrimary)
                                    Text(stringResource(R.string.live_activity_expiring_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = liveExpiringEnabled,
                                    onCheckedChange = { dependencies.liveActivities.isExpiringEnabled = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primary)
                                )
                            }
                        }
                    }
                }

                if (notificationsOn && dependencies.notifications.isAuthorized()) {
                    item {
                        ReminderPreferencesView(
                            settings = dependencies.notificationSettings,
                            onSettingsChanged = { dependencies.notifications.scheduleResync() }
                        )
                    }
                }

                item {
                    SettingsNavRow(
                        title = stringResource(R.string.notification_diagnostics),
                        subtitle = null,
                        onClick = { route = SettingsSubRoute.DIAGNOSTICS }
                    )
                }

                // Synchronization & Family
                item {
                    LabelHeading(title = stringResource(R.string.synchronization))
                }
                item {
                    LabelCard {
                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            val activeCode = pantryCode
                            if (activeCode == null) {
                                PastelButton(
                                    title = stringResource(R.string.go_online),
                                    kind = PastelButtonKind.PRIMARY,
                                    icon = Icons.Rounded.Sync,
                                    isLoading = sharingBusy,
                                    onClick = {
                                        scope.launch { dependencies.sharing.createPantry() }
                                    }
                                )
                                PastelButton(
                                    title = stringResource(R.string.join_pantry),
                                    kind = PastelButtonKind.SECONDARY,
                                    icon = Icons.Rounded.GroupAdd,
                                    onClick = { route = SettingsSubRoute.JOIN }
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(stringResource(R.string.your_pantry), style = PantryTheme.Typography.labelCaps, color = colors.textMuted)
                                        Text(stringResource(R.string.synced), style = PantryTheme.Typography.caption, color = colors.freshText)
                                        Text(activeCode, style = PantryTheme.Typography.title, color = colors.primary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            Haptics.perform(view, Haptics.SELECT)
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("code", activeCode))
                                            codeCopied = true
                                            dependencies.analytics.trackPantryCodeShared("copy")
                                        }) {
                                            Icon(
                                                imageVector = if (codeCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                contentDescription = stringResource(R.string.copy_code),
                                                tint = if (codeCopied) colors.freshText else colors.primary
                                            )
                                        }
                                        IconButton(onClick = { route = SettingsSubRoute.INVITE }) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = stringResource(R.string.invite_family), tint = colors.primary)
                                        }
                                    }
                                }
                                PastelButton(
                                    title = stringResource(R.string.invite_family),
                                    kind = PastelButtonKind.PRIMARY,
                                    icon = Icons.Rounded.QrCode2,
                                    onClick = { route = SettingsSubRoute.INVITE }
                                )
                                PastelButton(
                                    title = stringResource(R.string.leave_pantry),
                                    kind = PastelButtonKind.DESTRUCTIVE,
                                    onClick = { confirmLeavePantry = true }
                                )
                            }
                            if (sharingError != null) {
                                Text(sharingError!!, style = PantryTheme.Typography.caption, color = colors.expired)
                            }
                        }
                    }
                }

                // Preferences (Currency, Leaderboard, Haptics, Analytics)
                item {
                    LabelHeading(title = stringResource(R.string.preferences))
                }
                item {
                    SettingsNavRow(
                        title = stringResource(R.string.currency),
                        subtitle = if (chosenCurrency == null) {
                            stringResource(R.string.currency_automatic_value, Money.symbol(Money.regionCode))
                        } else {
                            "$chosenCurrency · ${CurrencySettings.displayName(chosenCurrency!!)}"
                        },
                        icon = Icons.Rounded.Payments,
                        onClick = { route = SettingsSubRoute.CURRENCY }
                    )
                }
                item {
                    SettingsNavRow(
                        title = stringResource(R.string.leaderboard_settings),
                        subtitle = if (leaderboardTeam.optedIn) {
                            leaderboardTeam.nickname
                        } else {
                            stringResource(R.string.leaderboard_settings_off)
                        },
                        icon = Icons.Rounded.EmojiEvents,
                        onClick = { route = SettingsSubRoute.LEADERBOARD }
                    )
                }
                item {
                    LabelCard {
                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.haptics_title), style = PantryTheme.Typography.body, color = colors.textPrimary)
                                Switch(
                                    checked = hapticsOn,
                                    onCheckedChange = {
                                        hapticsOn = it
                                        Haptics.isEnabled = it
                                        if (it) Haptics.tap(view)
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primary)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.analytics_title), style = PantryTheme.Typography.body, color = colors.textPrimary)
                                    Text(stringResource(R.string.analytics_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = analyticsOn,
                                    onCheckedChange = {
                                        analyticsOn = it
                                        dependencies.analytics.isEnabled = it
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.primary)
                                )
                            }
                        }
                    }
                }

                // Export to Excel
                item {
                    SettingsNavRow(
                        title = stringResource(R.string.export_to_excel),
                        subtitle = stringResource(R.string.export_subtitle),
                        icon = Icons.Rounded.Download,
                        onClick = {
                            Haptics.tap(view)
                            val exporter = PantryExporter(context, nowMillis = dependencies.clock.now())
                            val file = exporter.exportToFile(ExportScope.All, categories, shoppingLists)
                            dependencies.analytics.trackExport()
                            context.startActivity(Intent.createChooser(exporter.shareIntent(file), context.getString(R.string.export_to_excel)))
                        }
                    )
                }

                // Legal & Info
                item {
                    SettingsNavRow(
                        title = stringResource(R.string.privacy_policy),
                        subtitle = null,
                        icon = Icons.Rounded.Info,
                        onClick = { route = SettingsSubRoute.PRIVACY }
                    )
                }
                item {
                    SettingsNavRow(
                        title = stringResource(R.string.terms_of_use),
                        subtitle = null,
                        icon = Icons.Rounded.Info,
                        onClick = { route = SettingsSubRoute.TERMS }
                    )
                }
                item {
                    LabelCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.version), style = PantryTheme.Typography.body, color = colors.textSecondary)
                            Text("${dependencies.appVersion} (${dependencies.buildNumber})", style = PantryTheme.Typography.bodySemibold, color = colors.textPrimary)
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.made_with_love),
                        style = PantryTheme.Typography.caption,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = PantryTheme.Spacing.sm)
                    )
                }
            }
        }
    }
            }
        }
    }

    if (showNotificationsBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsBlockedDialog = false },
            title = { Text(stringResource(R.string.notifications)) },
            text = { Text(stringResource(R.string.test_notification_failed)) },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationsBlockedDialog = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }) {
                    Text(stringResource(R.string.open_settings), color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsBlockedDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmLeavePantry) {
        AlertDialog(
            onDismissRequest = { confirmLeavePantry = false },
            title = { Text(stringResource(R.string.leave_pantry)) },
            text = { Text(stringResource(R.string.leave_pantry_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeavePantry = false
                    scope.launch { dependencies.sharing.leavePantry() }
                }) {
                    Text(stringResource(R.string.leave_pantry), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeavePantry = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val colors = PantryTheme.colors
    LabelCard(
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleClickable(scaleDown = 0.98f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = PantryTheme.Typography.body, color = colors.textPrimary)
                if (!subtitle.isNullOrBlank()) {
                    Text(text = subtitle, style = PantryTheme.Typography.caption, color = colors.textSecondary)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textTertiary)
        }
    }
}
