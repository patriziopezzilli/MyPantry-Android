package com.patriziopezzilli.mypantry.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.play.core.review.ReviewManagerFactory
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.AppRouter
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.InsightEvent
import com.patriziopezzilli.mypantry.core.InsightsCalculator
import com.patriziopezzilli.mypantry.core.InsightsPeriod
import com.patriziopezzilli.mypantry.core.MoneyAtRisk
import com.patriziopezzilli.mypantry.core.WeeklyRecap
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.services.PantrySharingModel
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.FloatingPillTabBar
import com.patriziopezzilli.mypantry.ui.components.TabDestination
import com.patriziopezzilli.mypantry.ui.screens.category.CategoryDetailScreen
import com.patriziopezzilli.mypantry.ui.screens.category.CategoryFormMode
import com.patriziopezzilli.mypantry.ui.screens.category.CategoryFormSheet
import com.patriziopezzilli.mypantry.ui.screens.category.ProductFilter
import com.patriziopezzilli.mypantry.ui.screens.category.WasteOverlaySheet
import com.patriziopezzilli.mypantry.ui.screens.home.HomeScreen
import com.patriziopezzilli.mypantry.ui.screens.home.QuickAddSheet
import com.patriziopezzilli.mypantry.ui.screens.insights.InsightsScreen
import com.patriziopezzilli.mypantry.ui.screens.insights.WeeklyRecapScreen
import com.patriziopezzilli.mypantry.ui.screens.intake.ReceiptScanScreen
import com.patriziopezzilli.mypantry.ui.screens.onboarding.AnalyticsConsentScreen
import com.patriziopezzilli.mypantry.ui.screens.onboarding.WelcomeScreen
import com.patriziopezzilli.mypantry.ui.screens.recipes.RecipesSheet
import com.patriziopezzilli.mypantry.ui.screens.recipes.WeeklyMenuScreen
import com.patriziopezzilli.mypantry.ui.screens.scanner.BarcodeScannerScreen
import com.patriziopezzilli.mypantry.ui.screens.scanner.ScanResult
import com.patriziopezzilli.mypantry.ui.screens.settings.JoinPantrySheet
import com.patriziopezzilli.mypantry.ui.screens.settings.SettingsScreen
import com.patriziopezzilli.mypantry.ui.screens.shopping.ShoppingListDetailScreen
import com.patriziopezzilli.mypantry.ui.screens.shopping.ShoppingListsScreen
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@Composable
fun MainAppScreen(
    dependencies: AppDependencies,
    findActivity: () -> android.app.Activity?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion

    var needsConsent by remember { mutableStateOf(dependencies.analytics.needsConsent) }
    var hasSeenOnboarding by remember { mutableStateOf(dependencies.prefs.hasSeenOnboarding) }

    AnimatedContent(
        targetState = when {
            needsConsent -> 0
            !hasSeenOnboarding -> 1
            else -> 2
        },
        transitionSpec = {
            if (reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (slideInHorizontally(PantryTheme.Animation.smooth()) { it / 3 } + fadeIn(PantryTheme.Animation.standard())) togetherWith
                (slideOutHorizontally(PantryTheme.Animation.quick()) { -it / 4 } + fadeOut(PantryTheme.Animation.quick()))
        },
        label = "launchFlow"
    ) { launchStage ->
        when (launchStage) {
            0 -> {
                AnalyticsConsentScreen(
                    onAnswer = { granted ->
                        dependencies.analytics.isEnabled = granted
                        needsConsent = false
                    }
                )
            }
            1 -> {
                WelcomeScreen(
                    dependencies = dependencies,
                    onComplete = { hasSeenOnboarding = true }
                )
            }
            else -> {
                val selectedTab by dependencies.router.selectedTab.collectAsState()
                val categories by dependencies.store.categoriesFlow.collectAsState()
                val events by dependencies.store.eventsFlow.collectAsState()
                val patterns by dependencies.store.patternsFlow.collectAsState()
                val streak by dependencies.store.streakFlow.collectAsState(initial = null)
                val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
                val pendingAction by dependencies.router.pendingAction.collectAsState()
                val pendingProductId by dependencies.router.pendingProductId.collectAsState()
                val pendingShoppingListId by dependencies.router.pendingShoppingListId.collectAsState()
                val pendingRecap by dependencies.router.pendingRecap.collectAsState()
                val pendingJoinCode by dependencies.router.pendingJoinCode.collectAsState()
                val storeError by dependencies.store.lastError.collectAsState()
                val storeRecovered by dependencies.storeRecovered.collectAsState()
                val shouldRequestReview by dependencies.review.shouldRequestReview.collectAsState()

                var selectedCategoryId by remember { mutableStateOf<String?>(null) }
                var selectedSubcategoryId by remember { mutableStateOf<String?>(null) }
                var selectedProductForDetail by remember { mutableStateOf<String?>(null) }
                var initialCategoryFilter by remember { mutableStateOf(ProductFilter.ALL) }
                var selectedShoppingListId by remember { mutableStateOf<String?>(null) }

                var showSettings by remember { mutableStateOf(false) }
                var showQuickAdd by remember { mutableStateOf(false) }
                var quickAddPreselectedCategoryId by remember { mutableStateOf<String?>(null) }
                var quickAddPreselectedSubcategoryId by remember { mutableStateOf<String?>(null) }
                var quickAddStartWithScanner by remember { mutableStateOf(false) }
                var showBarcodeScanner by remember { mutableStateOf(false) }
                var quickAddScanResult by remember { mutableStateOf<ScanResult?>(null) }
                var showReceiptScanner by remember { mutableStateOf(false) }
                var showRecipes by remember { mutableStateOf(false) }
                var showWeeklyMenu by remember { mutableStateOf(false) }
                var menuRefreshKey by remember { mutableIntStateOf(0) }
                var showWasteOverlay by remember { mutableStateOf(false) }
                var categoryFormMode by remember { mutableStateOf<CategoryFormMode?>(null) }
                var deleteCategoryTarget by remember { mutableStateOf<CategoryWithContents?>(null) }
                var activeRecap by remember { mutableStateOf<WeeklyRecap?>(null) }
                var joinInviteCode by remember { mutableStateOf<String?>(null) }
                var inviteOutcomeAlert by remember { mutableStateOf<PantrySharingModel.InviteOutcome?>(null) }

                val isWideScreen = LocalConfiguration.current.screenWidthDp >= 840

                // System Back handling so overlays & pushed detail pages pop gracefully
                BackHandler(enabled = showBarcodeScanner) { showBarcodeScanner = false }
                BackHandler(enabled = !showBarcodeScanner && showReceiptScanner) { showReceiptScanner = false }
                BackHandler(enabled = !showBarcodeScanner && !showReceiptScanner && showQuickAdd) { showQuickAdd = false }
                BackHandler(enabled = showRecipes) {
                    showRecipes = false
                    menuRefreshKey++
                }
                BackHandler(enabled = showWeeklyMenu) {
                    showWeeklyMenu = false
                    menuRefreshKey++
                }
                BackHandler(enabled = showWasteOverlay) { showWasteOverlay = false }
                BackHandler(enabled = showSettings) { showSettings = false }
                BackHandler(enabled = activeRecap != null) { activeRecap = null }
                BackHandler(enabled = joinInviteCode != null) { joinInviteCode = null }
                BackHandler(
                    enabled = !isWideScreen &&
                        !showSettings && !showQuickAdd && !showRecipes && !showWeeklyMenu &&
                        !showWasteOverlay && !showReceiptScanner && !showBarcodeScanner &&
                        activeRecap == null && joinInviteCode == null &&
                        ((selectedTab == AppRouter.Tab.PANTRY && selectedCategoryId != null) ||
                            (selectedTab == AppRouter.Tab.SHOPPING && selectedShoppingListId != null))
                ) {
                    if (selectedTab == AppRouter.Tab.PANTRY) {
                        selectedCategoryId = null
                        selectedSubcategoryId = null
                        selectedProductForDetail = null
                        initialCategoryFilter = ProductFilter.ALL
                    } else if (selectedTab == AppRouter.Tab.SHOPPING) {
                        selectedShoppingListId = null
                    }
                }

                // Route deep links / quick actions
                LaunchedEffect(pendingAction, categories) {
                    if (pendingAction == null || categories.isEmpty()) return@LaunchedEffect
                    when (dependencies.router.consumePendingAction()) {
                        AppRouter.QuickAction.ADD_PRODUCT -> {
                            quickAddPreselectedCategoryId = null
                            quickAddPreselectedSubcategoryId = null
                            quickAddStartWithScanner = false
                            showQuickAdd = true
                        }
                        AppRouter.QuickAction.EXPIRING -> {
                            val now = dependencies.clock.now()
                            val targetCat = categories.maxByOrNull { cat ->
                                cat.activeProducts.count {
                                    !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS
                                }
                            } ?: categories.firstOrNull()
                            if (targetCat != null) {
                                dependencies.router.selectTab(AppRouter.Tab.PANTRY)
                                selectedCategoryId = targetCat.id
                                selectedSubcategoryId = null
                                selectedProductForDetail = null
                                initialCategoryFilter = ProductFilter.EXPIRING
                            }
                        }
                        AppRouter.QuickAction.SCAN -> {
                            quickAddPreselectedCategoryId = null
                            quickAddPreselectedSubcategoryId = null
                            quickAddStartWithScanner = false
                            showQuickAdd = true
                            showBarcodeScanner = true
                        }
                        AppRouter.QuickAction.RECEIPT -> showReceiptScanner = true
                        null -> Unit
                    }
                }

                LaunchedEffect(pendingProductId, categories) {
                    val id = pendingProductId ?: return@LaunchedEffect
                    val owner = categories.firstOrNull { cat -> cat.allProducts.any { it.id == id } }
                    if (owner != null) {
                        selectedCategoryId = owner.id
                        selectedSubcategoryId = null
                        selectedProductForDetail = id
                        initialCategoryFilter = ProductFilter.ALL
                        dependencies.router.consumePendingProductId()
                    }
                }

                LaunchedEffect(pendingShoppingListId) {
                    val id = dependencies.router.consumePendingShoppingListId() ?: return@LaunchedEffect
                    selectedShoppingListId = id
                }

                LaunchedEffect(pendingRecap) {
                    if (dependencies.router.consumePendingRecap()) {
                        dependencies.router.selectTab(AppRouter.Tab.INSIGHTS)
                        val now = dependencies.clock.now()
                        val allProducts = categories.flatMap { it.activeProducts }
                        val atRisk = MoneyAtRisk.total(allProducts.filter { !it.isFrozen }.map { it.entity }, now)
                        val weekInsights = InsightsCalculator.compute(
                            period = InsightsPeriod.WEEK,
                            events = events.map { InsightEvent(it) },
                            activeExpirations = allProducts.filter { !it.isFrozen }.map { it.expirationDate },
                            categoryNames = categories.associate { it.id to it.name },
                            consumptionPatterns = patterns.filter { it.consumptionCount >= 2 }.map { it.productName to it.averageDays },
                            shoppingLists = shoppingLists.map { it.isPurchased to it.items.size },
                            streak = (streak?.currentStreak ?: 0) to (streak?.longestStreak ?: 0),
                            atRisk = atRisk,
                            now = now
                        )
                        activeRecap = WeeklyRecap.from(weekInsights, now)
                        dependencies.analytics.trackRecapOpened("notification")
                    }
                }

                LaunchedEffect(pendingJoinCode) {
                    val code = dependencies.router.consumePendingJoinCode() ?: return@LaunchedEffect
                    when (val outcome = dependencies.sharing.outcomeOfInvite(code)) {
                        is PantrySharingModel.InviteOutcome.OfferJoin -> joinInviteCode = outcome.code
                        PantrySharingModel.InviteOutcome.AlreadyMember,
                        PantrySharingModel.InviteOutcome.LeaveFirst -> inviteOutcomeAlert = outcome
                    }
                }

                LaunchedEffect(shouldRequestReview) {
                    if (shouldRequestReview) {
                        val activity = findActivity()
                        if (activity != null) {
                            val mgr = ReviewManagerFactory.create(context)
                            mgr.requestReviewFlow().addOnSuccessListener { reviewInfo ->
                                mgr.launchReviewFlow(activity, reviewInfo)
                            }
                        }
                        dependencies.review.didRequestReview()
                    }
                }

                val destinations = listOf(
                    TabDestination(
                        tab = AppRouter.Tab.PANTRY,
                        label = stringResource(R.string.nav_pantry),
                        selectedIcon = Icons.Rounded.Kitchen,
                        unselectedIcon = Icons.Outlined.Kitchen
                    ),
                    TabDestination(
                        tab = AppRouter.Tab.SHOPPING,
                        label = stringResource(R.string.nav_shopping),
                        selectedIcon = Icons.Rounded.ShoppingCart,
                        unselectedIcon = Icons.Outlined.ShoppingCart
                    ),
                    TabDestination(
                        tab = AppRouter.Tab.INSIGHTS,
                        label = stringResource(R.string.nav_insights),
                        selectedIcon = Icons.Rounded.BarChart,
                        unselectedIcon = Icons.Outlined.BarChart
                    )
                )

                val modalEnter = if (reduceMotion) fadeIn(tween(0))
                else slideInVertically(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick())
                val modalExit = if (reduceMotion) fadeOut(tween(0))
                else slideOutVertically(PantryTheme.Animation.quick()) { it } + fadeOut(PantryTheme.Animation.quick())

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                (fadeIn(PantryTheme.Animation.quick()) + scaleIn(initialScale = 0.985f, animationSpec = PantryTheme.Animation.smooth())) togetherWith
                                    fadeOut(PantryTheme.Animation.quick())
                            }
                        },
                        label = "tabSwitch"
                    ) { tab ->
                        when (tab) {
                            AppRouter.Tab.PANTRY -> {
                                if (isWideScreen) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                                            HomeScreen(
                                                dependencies = dependencies,
                                                selectedCategoryId = selectedCategoryId,
                                                isWideScreen = true,
                                                menuRefreshKey = menuRefreshKey,
                                                onSelectCategory = { catId, subId ->
                                                    selectedProductForDetail = null
                                                    initialCategoryFilter = ProductFilter.ALL
                                                    selectedCategoryId = catId
                                                    selectedSubcategoryId = subId
                                                },
                                                onOpenSettings = { showSettings = true },
                                                onOpenQuickAdd = {
                                                    quickAddPreselectedCategoryId = null
                                                    quickAddPreselectedSubcategoryId = null
                                                    quickAddStartWithScanner = false
                                                    showQuickAdd = true
                                                },
                                                onOpenNewCategory = { categoryFormMode = CategoryFormMode.Add },
                                                onEditCategory = { categoryFormMode = CategoryFormMode.Edit(it.entity) },
                                                onDeleteCategory = { deleteCategoryTarget = it },
                                                onOpenReceiptScanner = { showReceiptScanner = true },
                                                onOpenRecipes = { showRecipes = true },
                                                onOpenWeeklyMenu = { showWeeklyMenu = true },
                                                onOpenWasteOverlay = { showWasteOverlay = true },
                                                onOpenSearchProduct = { catId, prodId ->
                                                    initialCategoryFilter = ProductFilter.ALL
                                                    selectedCategoryId = catId
                                                    selectedSubcategoryId = null
                                                    selectedProductForDetail = prodId
                                                }
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            val catId = selectedCategoryId ?: categories.firstOrNull()?.id
                                            if (catId != null) {
                                                CategoryDetailScreen(
                                                    dependencies = dependencies,
                                                    categoryId = catId,
                                                    initialSubcategoryId = selectedSubcategoryId,
                                                    initialProductId = selectedProductForDetail,
                                                    initialFilter = initialCategoryFilter,
                                                    onBack = null,
                                                    onEditCategory = { categoryFormMode = CategoryFormMode.Edit(it.entity) },
                                                    onDeleteCategory = { deleteCategoryTarget = it },
                                                    onOpenCategoryForm = { categoryFormMode = it },
                                                    onOpenQuickAdd = { preCat, preSub, scan ->
                                                        quickAddPreselectedCategoryId = preCat
                                                        quickAddPreselectedSubcategoryId = preSub
                                                        quickAddStartWithScanner = scan
                                                        showQuickAdd = true
                                                    }
                                                )
                                            } else {
                                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    EmptyStateView(
                                                        icon = Icons.Outlined.Kitchen,
                                                        title = stringResource(R.string.no_categories_yet),
                                                        subtitle = stringResource(R.string.empty_pantry_subtitle)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val validCatId = selectedCategoryId?.takeIf { id -> categories.any { it.id == id } }
                                    AnimatedContent(
                                        targetState = validCatId,
                                        transitionSpec = {
                                            if (reduceMotion) {
                                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                            } else if (targetState != null) {
                                                // Push CategoryDetail from right
                                                (slideInHorizontally(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeOut(PantryTheme.Animation.quick()))
                                            } else {
                                                // Pop back to Home
                                                (slideInHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { it } + fadeOut(PantryTheme.Animation.quick()))
                                            }
                                        },
                                        label = "pantryNav"
                                    ) { activeCatId ->
                                        if (activeCatId != null) {
                                            CategoryDetailScreen(
                                                dependencies = dependencies,
                                                categoryId = activeCatId,
                                                initialSubcategoryId = selectedSubcategoryId,
                                                initialProductId = selectedProductForDetail,
                                                initialFilter = initialCategoryFilter,
                                                onBack = {
                                                    selectedCategoryId = null
                                                    selectedSubcategoryId = null
                                                    selectedProductForDetail = null
                                                    initialCategoryFilter = ProductFilter.ALL
                                                },
                                                onEditCategory = { categoryFormMode = CategoryFormMode.Edit(it.entity) },
                                                onDeleteCategory = { deleteCategoryTarget = it },
                                                onOpenCategoryForm = { categoryFormMode = it },
                                                onOpenQuickAdd = { preCat, preSub, scan ->
                                                    quickAddPreselectedCategoryId = preCat
                                                    quickAddPreselectedSubcategoryId = preSub
                                                    quickAddStartWithScanner = scan
                                                    showQuickAdd = true
                                                }
                                            )
                                        } else {
                                            HomeScreen(
                                                dependencies = dependencies,
                                                menuRefreshKey = menuRefreshKey,
                                                onSelectCategory = { catId, subId ->
                                                    selectedProductForDetail = null
                                                    initialCategoryFilter = ProductFilter.ALL
                                                    selectedCategoryId = catId
                                                    selectedSubcategoryId = subId
                                                },
                                                onOpenSettings = { showSettings = true },
                                                onOpenQuickAdd = {
                                                    quickAddPreselectedCategoryId = null
                                                    quickAddPreselectedSubcategoryId = null
                                                    quickAddStartWithScanner = false
                                                    showQuickAdd = true
                                                },
                                                onOpenNewCategory = { categoryFormMode = CategoryFormMode.Add },
                                                onEditCategory = { categoryFormMode = CategoryFormMode.Edit(it.entity) },
                                                onDeleteCategory = { deleteCategoryTarget = it },
                                                onOpenReceiptScanner = { showReceiptScanner = true },
                                                onOpenRecipes = { showRecipes = true },
                                                onOpenWeeklyMenu = { showWeeklyMenu = true },
                                                onOpenWasteOverlay = { showWasteOverlay = true },
                                                onOpenSearchProduct = { catId, prodId ->
                                                    initialCategoryFilter = ProductFilter.ALL
                                                    selectedCategoryId = catId
                                                    selectedSubcategoryId = null
                                                    selectedProductForDetail = prodId
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            AppRouter.Tab.SHOPPING -> {
                                if (isWideScreen) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                                            ShoppingListsScreen(
                                                dependencies = dependencies,
                                                selectedListId = selectedShoppingListId,
                                                isWideScreen = true,
                                                onSelectList = { selectedShoppingListId = it }
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            val listId = selectedShoppingListId ?: shoppingLists.firstOrNull()?.id
                                            if (listId != null) {
                                                ShoppingListDetailScreen(dependencies = dependencies, listId = listId, onBack = null)
                                            } else {
                                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    EmptyStateView(
                                                        icon = Icons.Outlined.ShoppingCart,
                                                        title = stringResource(R.string.no_shopping_list),
                                                        subtitle = stringResource(R.string.no_shopping_list_subtitle)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val validListId = selectedShoppingListId?.takeIf { id -> shoppingLists.any { it.id == id } }
                                    AnimatedContent(
                                        targetState = validListId,
                                        transitionSpec = {
                                            if (reduceMotion) {
                                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                            } else if (targetState != null) {
                                                (slideInHorizontally(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeOut(PantryTheme.Animation.quick()))
                                            } else {
                                                (slideInHorizontally(PantryTheme.Animation.smooth()) { -it / 4 } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                                    (slideOutHorizontally(PantryTheme.Animation.smooth()) { it } + fadeOut(PantryTheme.Animation.quick()))
                                            }
                                        },
                                        label = "shoppingNav"
                                    ) { activeListId ->
                                        if (activeListId != null) {
                                            ShoppingListDetailScreen(
                                                dependencies = dependencies,
                                                listId = activeListId,
                                                onBack = { selectedShoppingListId = null }
                                            )
                                        } else {
                                            ShoppingListsScreen(
                                                dependencies = dependencies,
                                                onSelectList = { selectedShoppingListId = it }
                                            )
                                        }
                                    }
                                }
                            }

                            AppRouter.Tab.INSIGHTS -> {
                                InsightsScreen(
                                    dependencies = dependencies,
                                    onOpenSettings = { showSettings = true },
                                    onOpenRecap = { activeRecap = it }
                                )
                            }
                        }
                    }

                    val isMobileDetailPushed = !isWideScreen && (
                        (selectedTab == AppRouter.Tab.PANTRY && selectedCategoryId != null) ||
                            (selectedTab == AppRouter.Tab.SHOPPING && selectedShoppingListId != null)
                        )
                    AnimatedVisibility(
                        visible = !isMobileDetailPushed,
                        enter = slideInVertically(PantryTheme.Animation.smooth()) { it } + fadeIn(PantryTheme.Animation.quick()),
                        exit = slideOutVertically(PantryTheme.Animation.quick()) { it } + fadeOut(PantryTheme.Animation.quick()),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp)
                    ) {
                        FloatingPillTabBar(
                            selectedTab = selectedTab,
                            destinations = destinations,
                            onSelect = { dependencies.router.selectTab(it) }
                        )
                    }

                    // Modal overlays & sheets with smooth slide-up entrance/exit
                    AnimatedVisibility(visible = showSettings, enter = modalEnter, exit = modalExit) {
                        SettingsScreen(dependencies = dependencies, onDismiss = { showSettings = false })
                    }
                    AnimatedVisibility(visible = showQuickAdd, enter = modalEnter, exit = modalExit) {
                        QuickAddSheet(
                            dependencies = dependencies,
                            onOpenBarcodeScanner = { showBarcodeScanner = true },
                            onOpenReceiptScanner = {
                                showQuickAdd = false
                                showReceiptScanner = true
                            },
                            onDismiss = {
                                showQuickAdd = false
                                quickAddPreselectedCategoryId = null
                                quickAddPreselectedSubcategoryId = null
                                quickAddStartWithScanner = false
                            },
                            preselectedCategoryId = quickAddPreselectedCategoryId,
                            preselectedSubcategoryId = quickAddPreselectedSubcategoryId,
                            startWithScanner = quickAddStartWithScanner,
                            scannedResult = quickAddScanResult,
                            onConsumeScannedResult = { quickAddScanResult = null }
                        )
                    }
                    AnimatedVisibility(visible = showBarcodeScanner, enter = modalEnter, exit = modalExit) {
                        BarcodeScannerScreen(
                            dependencies = dependencies,
                            onResult = { res ->
                                showBarcodeScanner = false
                                quickAddScanResult = res
                                showQuickAdd = true
                            },
                            onDismiss = { showBarcodeScanner = false }
                        )
                    }
                    AnimatedVisibility(visible = showReceiptScanner, enter = modalEnter, exit = modalExit) {
                        ReceiptScanScreen(
                            dependencies = dependencies,
                            onCompleted = { showReceiptScanner = false },
                            onDismiss = { showReceiptScanner = false }
                        )
                    }
                    AnimatedVisibility(visible = showRecipes, enter = modalEnter, exit = modalExit) {
                        RecipesSheet(
                            dependencies = dependencies,
                            onDismiss = {
                                showRecipes = false
                                menuRefreshKey++
                            }
                        )
                    }
                    AnimatedVisibility(visible = showWeeklyMenu, enter = modalEnter, exit = modalExit) {
                        WeeklyMenuScreen(
                            dependencies = dependencies,
                            onDismiss = {
                                showWeeklyMenu = false
                                menuRefreshKey++
                            }
                        )
                    }
                    AnimatedVisibility(visible = showWasteOverlay, enter = modalEnter, exit = modalExit) {
                        WasteOverlaySheet(
                            dependencies = dependencies,
                            onDismiss = { showWasteOverlay = false },
                            onOpenProduct = { catId, prodId ->
                                showWasteOverlay = false
                                selectedCategoryId = catId
                                selectedProductForDetail = prodId
                                dependencies.router.selectTab(AppRouter.Tab.PANTRY)
                            }
                        )
                    }
                    AnimatedVisibility(visible = activeRecap != null, enter = modalEnter, exit = modalExit) {
                        activeRecap?.let { recap ->
                            WeeklyRecapScreen(
                                recap = recap,
                                currencyCode = dependencies.currency.effectiveCode,
                                onShareTracked = { dependencies.analytics.trackRecapShared() },
                                onDismiss = { activeRecap = null }
                            )
                        }
                    }
                    AnimatedVisibility(visible = joinInviteCode != null, enter = modalEnter, exit = modalExit) {
                        joinInviteCode?.let { code ->
                            JoinPantrySheet(
                                sharing = dependencies.sharing,
                                initialCode = code,
                                via = "qr",
                                onDismiss = { joinInviteCode = null }
                            )
                        }
                    }
                }

                categoryFormMode?.let { mode ->
                    CategoryFormSheet(
                        mode = mode,
                        analytics = dependencies.analytics,
                        onDismiss = { categoryFormMode = null },
                        onSave = { name, emoji ->
                            scope.launch {
                                when (mode) {
                                    CategoryFormMode.Add -> dependencies.store.addCategory(name, emoji)
                                    is CategoryFormMode.Edit -> dependencies.store.updateCategory(mode.category, name, emoji)
                                    is CategoryFormMode.AddSubcategory -> dependencies.store.addSubcategory(name, emoji, mode.categoryId)
                                    is CategoryFormMode.EditSubcategory -> dependencies.store.updateSubcategory(mode.subcategory, name, emoji)
                                }
                                categoryFormMode = null
                            }
                        }
                    )
                }

                deleteCategoryTarget?.let { targetCat ->
                    val count = targetCat.allProducts.size
                    AlertDialog(
                        onDismissRequest = { deleteCategoryTarget = null },
                        title = { Text(stringResource(R.string.delete_category)) },
                        text = {
                            Text(
                                if (count > 0) stringResource(R.string.delete_category_with_products, targetCat.name, count)
                                else stringResource(R.string.delete_category_confirm, targetCat.name)
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                scope.launch {
                                    dependencies.store.deleteCategory(targetCat)
                                    if (selectedCategoryId == targetCat.id) {
                                        selectedCategoryId = null
                                        selectedSubcategoryId = null
                                        selectedProductForDetail = null
                                    }
                                    deleteCategoryTarget = null
                                }
                            }) {
                                Text(stringResource(R.string.delete), color = colors.expired)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { deleteCategoryTarget = null }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }

                inviteOutcomeAlert?.let { outcome ->
                    AlertDialog(
                        onDismissRequest = { inviteOutcomeAlert = null },
                        title = {
                            Text(
                                stringResource(
                                    if (outcome == PantrySharingModel.InviteOutcome.AlreadyMember) {
                                        R.string.join_already_member_title
                                    } else {
                                        R.string.join_leave_first_title
                                    }
                                )
                            )
                        },
                        text = {
                            Text(
                                stringResource(
                                    if (outcome == PantrySharingModel.InviteOutcome.AlreadyMember) {
                                        R.string.join_already_member_message
                                    } else {
                                        R.string.join_leave_first_message
                                    }
                                )
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = { inviteOutcomeAlert = null }) {
                                Text(stringResource(R.string.done), color = colors.primary)
                            }
                        }
                    )
                }

                if (storeRecovered) {
                    AlertDialog(
                        onDismissRequest = { dependencies.dismissStoreRecovered() },
                        title = { Text(stringResource(R.string.store_recovered_title)) },
                        text = { Text(stringResource(R.string.store_recovered_message)) },
                        confirmButton = {
                            TextButton(onClick = { dependencies.dismissStoreRecovered() }) {
                                Text(stringResource(R.string.done), color = colors.primary)
                            }
                        }
                    )
                }

                storeError?.let { err ->
                    AlertDialog(
                        onDismissRequest = { dependencies.store.clearError() },
                        title = { Text(stringResource(R.string.error_title)) },
                        text = { Text(err) },
                        confirmButton = {
                            TextButton(onClick = { dependencies.store.clearError() }) {
                                Text(stringResource(R.string.done), color = colors.primary)
                            }
                        }
                    )
                }
            }
        }
    }
}
