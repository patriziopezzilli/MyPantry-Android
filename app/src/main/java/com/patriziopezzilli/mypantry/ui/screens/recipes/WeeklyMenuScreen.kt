package com.patriziopezzilli.mypantry.ui.screens.recipes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.recipes.MenuDay
import com.patriziopezzilli.mypantry.core.recipes.WeeklyMenuModel
import com.patriziopezzilli.mypantry.ui.components.ActionToast
import com.patriziopezzilli.mypantry.ui.components.ActionToastOverlay
import com.patriziopezzilli.mypantry.ui.components.InfoTag
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.StampView
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyMenuScreen(
    dependencies: AppDependencies,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val model = remember(categories) {
        WeeklyMenuModel(
            context = context,
            service = dependencies.menus,
            store = dependencies.store,
            menuStore = dependencies.weeklyMenuStore,
            analytics = dependencies.analytics,
            productsProvider = { categories.flatMap { cat -> cat.allProducts.map { it.entity } } },
            clock = dependencies.clock
        )
    }
    val state by model.state.collectAsState()
    val menu by model.menu.collectAsState()
    val loadingStepsId by model.loadingStepsId.collectAsState()
    var toast by remember { mutableStateOf<ActionToast?>(null) }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        title = {
                            Text(
                                text = stringResource(R.string.menu_title),
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.done), tint = colors.textPrimary)
                            }
                        },
                        actions = {
                            if (menu != null) {
                                TextButton(onClick = {
                                    Haptics.perform(view, Haptics.TAP)
                                    scope.launch { model.generate() }
                                }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.menu_new), color = colors.accent)
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
                val currentMenu = menu
                when {
                    currentMenu == null && state == WeeklyMenuModel.State.Failed -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(PantryTheme.Spacing.lg),
                            contentAlignment = Alignment.Center
                        ) {
                            LabelCard {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.menu_failed_title),
                                        style = PantryTheme.Typography.sectionHeading,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_failed_subtitle),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.retry),
                                        kind = PastelButtonKind.PRIMARY,
                                        onClick = { scope.launch { model.generate() } }
                                    )
                                }
                            }
                        }
                    }

                    currentMenu == null || (currentMenu.days.isEmpty() && state is WeeklyMenuModel.State.Generating) -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(PantryTheme.Spacing.lg),
                            contentAlignment = Alignment.Center
                        ) {
                            LabelCard {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_title),
                                        style = PantryTheme.Typography.sectionHeading,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_intro),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    val genState = state as? WeeklyMenuModel.State.Generating
                                    if (genState != null) {
                                        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                                        Text(
                                            text = stringResource(R.string.menu_generating, genState.done + 1, genState.total),
                                            style = PantryTheme.Typography.caption,
                                            color = colors.textMuted
                                        )
                                    } else {
                                        PastelButton(
                                            title = stringResource(R.string.menu_generate),
                                            kind = PastelButtonKind.PRIMARY,
                                            onClick = { scope.launch { model.generate() } }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentPadding = PaddingValues(PantryTheme.Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            val genState = state as? WeeklyMenuModel.State.Generating
                            if (genState != null) {
                                item {
                                    LabelCard(tint = colors.accentSoft) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                                        ) {
                                            CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = stringResource(R.string.menu_generating, genState.done + 1, genState.total),
                                                style = PantryTheme.Typography.body,
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            } else if (model.isOver) {
                                item {
                                    LabelCard(tint = colors.expiringSoft) {
                                        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                            Text(
                                                text = stringResource(R.string.menu_over),
                                                style = PantryTheme.Typography.bodySemibold,
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = stringResource(R.string.menu_over_subtitle),
                                                style = PantryTheme.Typography.caption,
                                                color = colors.textSecondary
                                            )
                                            PastelButton(
                                                title = stringResource(R.string.menu_new),
                                                kind = PastelButtonKind.PRIMARY,
                                                onClick = { scope.launch { model.generate() } }
                                            )
                                        }
                                    }
                                }
                            }

                            items(currentMenu.days, key = { it.id }) { day ->
                                val availability = remember(day, categories) { model.availability(day) }
                                MenuDayCard(
                                    day = day,
                                    availability = availability,
                                    isLoadingSteps = loadingStepsId == day.id,
                                    hasCookable = model.usedProducts(day).isNotEmpty(),
                                    onExpandSteps = { scope.launch { model.loadSteps(day) } },
                                    onSwap = {
                                        Haptics.perform(view, Haptics.TAP)
                                        scope.launch { model.regenerate(day) }
                                    },
                                    onCook = {
                                        scope.launch {
                                            val count = model.cook(day)
                                            Haptics.perform(view, Haptics.STAMP)
                                            toast = ActionToast(
                                                message = if (count == 1) {
                                                    context.getString(R.string.recipes_cooked_one)
                                                } else {
                                                    context.getString(R.string.recipes_cooked, count)
                                                }
                                            )
                                        }
                                    }
                                )
                            }

                            item {
                                PastelButton(
                                    title = stringResource(R.string.menu_create_list),
                                    kind = PastelButtonKind.SECONDARY,
                                    icon = Icons.Rounded.ShoppingCart,
                                    onClick = {
                                        scope.launch {
                                            val name = model.createShoppingList()
                                            toast = ActionToast(
                                                message = if (name != null) {
                                                    context.getString(R.string.menu_list_created, name)
                                                } else {
                                                    context.getString(R.string.menu_nothing_missing)
                                                }
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            ActionToastOverlay(
                toast = toast,
                onDismiss = { toast = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuDayCard(
    day: MenuDay,
    availability: Map<String, Boolean>,
    isLoadingSteps: Boolean,
    hasCookable: Boolean,
    onExpandSteps: () -> Unit,
    onSwap: () -> Unit,
    onCook: () -> Unit
) {
    val colors = PantryTheme.colors
    var expanded by remember { mutableStateOf(false) }

    LabelCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = java.time.Instant.ofEpochMilli(day.date)
                        .atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                        .format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM", java.util.Locale.getDefault()))
                        .uppercase(),
                    style = PantryTheme.Typography.labelCaps,
                    color = colors.accent
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
                ) {
                    if (day.cookedAt != null) {
                        StampView(
                            text = stringResource(R.string.menu_cooked_badge),
                            color = colors.fresh,
                            rotationDegrees = -4f
                        )
                    } else {
                        InfoTag(
                            text = stringResource(R.string.recipes_minutes, day.minutes),
                            icon = Icons.Rounded.Schedule
                        )
                    }
                }
            }

            Text(
                text = day.title,
                style = PantryTheme.Typography.sectionHeading,
                color = colors.textPrimary,
                textDecoration = if (day.cookedAt != null) TextDecoration.LineThrough else TextDecoration.None
            )

            if (day.uses.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    day.uses.forEach { ing ->
                        val available = availability[ing.productId] == true
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                .background(
                                    if (available) colors.freshSoft else colors.bgSurface
                                )
                                .border(
                                    1.dp,
                                    if (available) colors.fresh.copy(alpha = 0.4f) else colors.border,
                                    RoundedCornerShape(PantryTheme.Radius.chip)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = ing.name,
                                style = PantryTheme.Typography.caption,
                                color = if (available) colors.textPrimary else colors.textMuted,
                                textDecoration = if (available) TextDecoration.None else TextDecoration.LineThrough
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                    .clickable {
                        expanded = !expanded
                        if (expanded && day.steps == null) {
                            onExpandSteps()
                        }
                    }
                    .padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.recipes_steps),
                    style = PantryTheme.Typography.bodySemibold,
                    color = colors.accent
                )
            }

            val currentSteps = day.steps
            AnimatedVisibility(visible = expanded) {
                when {
                    isLoadingSteps -> {
                        CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    }
                    !currentSteps.isNullOrEmpty() -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            currentSteps.forEachIndexed { idx, step ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${idx + 1}.", style = PantryTheme.Typography.bodySemibold, color = colors.accent)
                                    Text(step, style = PantryTheme.Typography.body, color = colors.textPrimary)
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = stringResource(R.string.menu_steps_failed),
                            style = PantryTheme.Typography.caption,
                            color = colors.textMuted
                        )
                    }
                }
            }

            if (day.cookedAt == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                    PastelButton(
                        title = stringResource(R.string.menu_swap),
                        kind = PastelButtonKind.SECONDARY,
                        icon = Icons.Rounded.SwapHoriz,
                        modifier = Modifier.weight(1f),
                        onClick = onSwap
                    )
                    if (hasCookable) {
                        PastelButton(
                            title = stringResource(R.string.recipes_cook),
                            kind = PastelButtonKind.PRIMARY,
                            icon = Icons.Rounded.CheckCircle,
                            modifier = Modifier.weight(1f),
                            onClick = onCook
                        )
                    }
                }
            }
        }
    }
}
