package com.patriziopezzilli.mypantry.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.AppRouter
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.MoneyAtRisk
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.core.SearchScope
import com.patriziopezzilli.mypantry.core.recipes.RecipeIngredients
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.ReviewPolicy
import com.patriziopezzilli.mypantry.ui.components.CelebrationOverlay
import com.patriziopezzilli.mypantry.ui.components.DoubleRule
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.FreshnessInsightsCard
import com.patriziopezzilli.mypantry.ui.components.HeaderStreakView
import com.patriziopezzilli.mypantry.ui.components.InfoTag
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.NotificationPermissionBanner
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.SealFloatingActionButton
import com.patriziopezzilli.mypantry.ui.components.StreakCard
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.screens.search.SearchResultsView
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    dependencies: AppDependencies,
    selectedCategoryId: String? = null,
    isWideScreen: Boolean = false,
    menuRefreshKey: Int = 0,
    onSelectCategory: (categoryId: String, subcategoryId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenNewCategory: () -> Unit,
    onEditCategory: (CategoryWithContents) -> Unit,
    onDeleteCategory: (CategoryWithContents) -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenWeeklyMenu: () -> Unit,
    onOpenWasteOverlay: () -> Unit,
    onOpenSearchProduct: (categoryId: String, productId: String) -> Unit
) {
    val view = LocalView.current
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val streak by dependencies.store.streakFlow.collectAsState(initial = null)
    val pantryCode by dependencies.sharing.pantryCodeFlow.collectAsState()
    val aiAvailable by dependencies.aiAvailable.collectAsState()
    val weeklyMenu = remember(categories, menuRefreshKey) { dependencies.weeklyMenuStore.load() }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.HOME)
    }

    var searchQuery by remember { mutableStateOf("") }
    val notificationsAuthorized = remember { dependencies.notifications.isAuthorized() }
    var showingCelebration by remember { mutableStateOf(false) }

    val now = dependencies.clock.now()
    val allProducts = remember(categories) { categories.flatMap { it.activeProducts } }
    val hasRecipeIngredients = remember(allProducts, now) {
        RecipeIngredients.pick(allProducts.map { it.entity }, now).isNotEmpty()
    }
    val activeCount = allProducts.size
    val expiringCount = remember(allProducts, now) {
        allProducts.count { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS }
    }
    var previousExpiring by remember { mutableIntStateOf(expiringCount) }
    LaunchedEffect(expiringCount) {
        if (previousExpiring > 0 && expiringCount == 0 && activeCount > 0) {
            showingCelebration = true
            dependencies.analytics.trackCelebrationShown()
            dependencies.review.recordHappyMoment(ReviewPolicy.HappyMoment.EXPIRING_CLEARED)
        }
        previousExpiring = expiringCount
    }

    val moneyAtRisk = remember(allProducts, now) {
        MoneyAtRisk.total(
            products = allProducts.filter { !it.isFrozen }.map { it.entity },
            now = now
        )
    }
    val searchResults = remember(searchQuery, categories, shoppingLists) {
        if (searchQuery.isBlank()) null
        else PantrySearch.search(searchQuery, categories, shoppingLists, SearchScope.All)
    }
    LaunchedEffect(searchQuery, searchResults) {
        val activeSearch = searchResults
        if (searchQuery.isNotBlank() && activeSearch != null) {
            dependencies.analytics.trackSearch(global = true, resultCount = activeSearch.count)
        }
    }
    val dateHeader = remember(now) {
        val date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()).format(date)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PantryTheme.Spacing.xs, vertical = PantryTheme.Spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        Haptics.perform(view, Haptics.TAP)
                        onOpenSettings()
                    }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings),
                            tint = colors.textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                        modifier = Modifier.padding(end = PantryTheme.Spacing.xs)
                    ) {
                        HeaderStreakView(streak = streak?.currentStreak ?: 0)
                        if (pantryCode != null) {
                            IconButton(onClick = {
                                Haptics.tap(view)
                                dependencies.sync.start()
                            }) {
                                Icon(
                                    Icons.Rounded.Sync,
                                    contentDescription = stringResource(R.string.a11y_sync_status),
                                    tint = colors.freshText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Title + Search Bar (stays pinned smoothly above search results & list)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PantryTheme.Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.pantry),
                        style = PantryTheme.Typography.largeDisplay,
                        color = colors.textPrimary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PantryTheme.Radius.pill))
                            .background(colors.bgElevated)
                            .border(0.8.dp, colors.border, RoundedCornerShape(PantryTheme.Radius.pill))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_pantry),
                                    style = PantryTheme.Typography.body,
                                    color = colors.textMuted
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = PantryTheme.Typography.body.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(PantryTheme.Spacing.xs))

                AnimatedContent(
                    targetState = searchResults,
                    transitionSpec = {
                        if (reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(PantryTheme.Animation.quick()) togetherWith fadeOut(PantryTheme.Animation.quick())
                    },
                    modifier = Modifier.weight(1f),
                    label = "homeSearchSwitch"
                ) { activeSearch ->
                    if (activeSearch != null) {
                        SearchResultsView(
                            query = searchQuery,
                            results = activeSearch,
                            onOpenProduct = { prod ->
                                prod.category?.id?.let { catId ->
                                    onOpenSearchProduct(catId, prod.id)
                                }
                            },
                            onOpenCategory = { catId, subId ->
                                onSelectCategory(catId, subId)
                            },
                            onOpenShoppingList = { list ->
                                dependencies.router.selectTab(AppRouter.Tab.SHOPPING)
                                dependencies.router.openShoppingList(list.id)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = PantryTheme.Spacing.md,
                                end = PantryTheme.Spacing.md,
                                top = PantryTheme.Spacing.xs,
                                bottom = 180.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            // Newspaper masthead
                            item(key = "masthead") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Text(
                                            text = dateHeader,
                                            style = PantryTheme.Typography.aside,
                                            color = colors.textSecondary
                                        )
                                        Text(
                                            text = stringResource(R.string.items_count, activeCount).uppercase(),
                                            style = PantryTheme.Typography.label,
                                            color = colors.textSecondary
                                        )
                                    }
                                    DoubleRule()
                                }
                            }

                            if (!notificationsAuthorized) {
                                item(key = "notif_banner") {
                                    NotificationPermissionBanner(
                                        isDenied = true,
                                        onEnable = onOpenSettings
                                    )
                                }
                            }

                            if (activeCount > 0) {
                                item(key = "freshness") {
                                    FreshnessInsightsCard(
                                        totalProducts = activeCount,
                                        expiringProducts = expiringCount,
                                        streak = streak?.currentStreak ?: 0,
                                        moneyAtRisk = moneyAtRisk,
                                        modifier = Modifier.pressScaleClickable(scaleDown = 0.98f) {
                                            Haptics.tap(view)
                                            onOpenWasteOverlay()
                                        }
                                    )
                                }
                            }

                            if (aiAvailable && (hasRecipeIngredients || weeklyMenu != null)) {
                                item(key = "recipes_menu") {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (hasRecipeIngredients) {
                                            LabelCard(
                                                tint = colors.accentSoft,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .pressScaleClickable(scaleDown = 0.97f) {
                                                        Haptics.perform(view, Haptics.TAP)
                                                        onOpenRecipes()
                                                    }
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                                        Text(
                                                            text = stringResource(R.string.recipes_button),
                                                            style = PantryTheme.Typography.bodySemibold,
                                                            color = colors.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = stringResource(R.string.recipes_from_pantry),
                                                        style = PantryTheme.Typography.caption,
                                                        color = colors.textSecondary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        LabelCard(
                                            modifier = Modifier
                                                .weight(1f)
                                                .pressScaleClickable(scaleDown = 0.97f) {
                                                    Haptics.perform(view, Haptics.TAP)
                                                    onOpenWeeklyMenu()
                                                }
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                                    Text(
                                                        text = stringResource(R.string.menu_title),
                                                        style = PantryTheme.Typography.bodySemibold,
                                                        color = colors.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val tonight = weeklyMenu?.tonight(now)
                                                Text(
                                                    text = if (tonight != null) {
                                                        stringResource(R.string.menu_tonight, tonight.title)
                                                    } else {
                                                        stringResource(R.string.menu_generate)
                                                    },
                                                    style = PantryTheme.Typography.caption,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (aiAvailable) {
                                item(key = "weekly_menu_only") {
                                    LabelCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pressScaleClickable(scaleDown = 0.97f) {
                                                Haptics.perform(view, Haptics.TAP)
                                                onOpenWeeklyMenu()
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = weeklyMenu?.tonight(now)?.let { stringResource(R.string.menu_tonight, it.title) }
                                                    ?: stringResource(R.string.menu_generate),
                                                style = PantryTheme.Typography.bodySemibold,
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            streak?.let { activeStreak ->
                                if (activeStreak.totalProductsConsumed > 0 || activeStreak.currentStreak > 0) {
                                    item(key = "streak") {
                                        StreakCard(streak = activeStreak)
                                    }
                                }
                            }

                            if (categories.isEmpty()) {
                                item(key = "empty_cats") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        EmptyStateView(
                                            icon = Icons.Rounded.Restaurant,
                                            title = stringResource(R.string.empty_pantry_title),
                                            subtitle = stringResource(R.string.empty_pantry_subtitle),
                                            actionTitle = stringResource(R.string.create_category),
                                            onAction = onOpenNewCategory
                                        )
                                    }
                                }
                            } else {
                                items(categories, key = { it.id }) { category ->
                                    CategoryRowCard(
                                        category = category,
                                        isSelected = selectedCategoryId == category.id,
                                        now = now,
                                        onClick = {
                                            Haptics.perform(view, Haptics.SELECT)
                                            onSelectCategory(category.id, null)
                                        },
                                        onEdit = { onEditCategory(category) },
                                        onDelete = { onDeleteCategory(category) },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = PantryTheme.Animation.quick(),
                                            placementSpec = PantryTheme.Animation.smooth()
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Vertical stack of 3 Wax-Seal FABs matching iOS HomeView.swift
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = PantryTheme.Spacing.lg,
                        bottom = if (isWideScreen) PantryTheme.Spacing.lg else 96.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (categories.isNotEmpty()) {
                    SealFloatingActionButton(
                        icon = Icons.Rounded.QrCodeScanner,
                        label = stringResource(R.string.quick_add),
                        prominent = true,
                        onClick = {
                            Haptics.press(view)
                            onOpenQuickAdd()
                        }
                    )
                    SealFloatingActionButton(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        label = stringResource(R.string.scan_receipt),
                        prominent = false,
                        onClick = {
                            Haptics.press(view)
                            onOpenReceiptScanner()
                        }
                    )
                }
                SealFloatingActionButton(
                    icon = Icons.Rounded.CreateNewFolder,
                    label = stringResource(R.string.new_category),
                    prominent = false,
                    onClick = {
                        Haptics.press(view)
                        onOpenNewCategory()
                    }
                )
            }

            if (showingCelebration) {
                CelebrationOverlay(
                    title = stringResource(R.string.celebration_title),
                    subtitle = stringResource(R.string.celebration_subtitle_expiring_cleared),
                    icon = Icons.Rounded.Star,
                    onDismiss = { showingCelebration = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryRowCard(
    category: CategoryWithContents,
    isSelected: Boolean,
    now: Long,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val products = category.activeProducts
    val urgentCount = remember(products, now) {
        products.count { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS }
    }
    val subCount = category.subcategories.size
    val metaText = buildString {
        append(stringResource(R.string.items_count, products.size))
        if (subCount > 0) {
            append(" · ")
            append(
                if (subCount == 1) stringResource(R.string.subcategories_count_one)
                else stringResource(R.string.subcategories_count, subCount)
            )
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.97f else 1f,
        animationSpec = PantryTheme.Animation.bouncy(),
        label = "categoryCardScale"
    )

    Box(modifier = modifier.fillMaxWidth()) {
        LabelCard(
            radius = PantryTheme.Radius.large,
            contentPadding = PantryTheme.Spacing.md,
            tint = if (isSelected) colors.accentSoft else colors.bgElevated,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (isPressed && reduceMotion) 0.7f else 1f
                }
                .then(
                    if (isSelected) Modifier.border(2.dp, colors.primary, RoundedCornerShape(PantryTheme.Radius.large))
                    else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = {
                        Haptics.perform(view, Haptics.PRESS)
                        showMenu = true
                    }
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Round jar lid icon matching iOS CategoryCard
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryBackground)
                        .drawBehind {
                            val inset = 3.dp.toPx()
                            drawCircle(
                                color = colors.textPrimary.copy(alpha = 0.25f),
                                radius = (size.minDimension / 2f) - inset,
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f)
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(category.emoji, fontSize = 28.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xxs)
                ) {
                    Text(
                        text = category.name,
                        style = PantryTheme.Typography.title3,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metaText.uppercase(),
                        style = PantryTheme.Typography.label,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (urgentCount > 0) {
                        InfoTag(
                            text = stringResource(R.string.in_expiring_count, urgentCount),
                            color = colors.warningText,
                            icon = Icons.Rounded.Schedule,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = colors.expiredText) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.expiredText) },
                onClick = {
                    showMenu = false
                    onDelete()
                }
            )
        }
    }
}
