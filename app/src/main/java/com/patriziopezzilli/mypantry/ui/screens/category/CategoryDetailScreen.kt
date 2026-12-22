package com.patriziopezzilli.mypantry.ui.screens.category

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.PantrySearch
import com.patriziopezzilli.mypantry.core.PantryStore
import com.patriziopezzilli.mypantry.core.SearchScope
import com.patriziopezzilli.mypantry.core.export.ExportScope
import com.patriziopezzilli.mypantry.core.export.PantryExporter
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.data.model.SubcategoryWithProducts
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.ActionToast
import com.patriziopezzilli.mypantry.ui.components.ActionToastOverlay
import com.patriziopezzilli.mypantry.ui.components.DottedLeader
import com.patriziopezzilli.mypantry.ui.components.DoubleRule
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.ExpirationBadge
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.SealFloatingActionButton
import com.patriziopezzilli.mypantry.ui.components.StampView
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.screens.product.ProductFormMode
import com.patriziopezzilli.mypantry.ui.screens.product.ProductFormSheet
import com.patriziopezzilli.mypantry.ui.screens.product.formatAbbrevDate
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ProductFilter {
    ALL, EXPIRING, FRESH, FROZEN
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CategoryDetailScreen(
    dependencies: AppDependencies,
    categoryId: String,
    initialSubcategoryId: String? = null,
    initialProductId: String? = null,
    initialFilter: ProductFilter = ProductFilter.ALL,
    onBack: (() -> Unit)? = null,
    onEditCategory: (CategoryWithContents) -> Unit = {},
    onDeleteCategory: (CategoryWithContents) -> Unit = {},
    onOpenCategoryForm: (CategoryFormMode) -> Unit = {},
    onOpenQuickAdd: (categoryId: String, subcategoryId: String?, startWithScanner: Boolean) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.CATEGORY_DETAIL)
    }

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val category = categories.firstOrNull { it.id == categoryId }

    var selectedSubcategoryId by remember(categoryId, initialSubcategoryId) {
        mutableStateOf(initialSubcategoryId)
    }
    val selectedSubcategory = category?.subcategory(selectedSubcategoryId)
    var filter by remember(categoryId, initialFilter) { mutableStateOf(initialFilter) }
    var searchQuery by remember(categoryId) { mutableStateOf("") }
    var productFormMode by remember(initialProductId) { mutableStateOf<ProductFormMode?>(null) }
    LaunchedEffect(initialProductId, category?.id) {
        val id = initialProductId ?: return@LaunchedEffect
        val cat = category ?: return@LaunchedEffect
        if (productFormMode == null) {
            cat.allProducts.firstOrNull { it.id == id }?.let {
                productFormMode = ProductFormMode.Edit(it, cat)
            }
        }
    }
    var deleteSubTarget by remember { mutableStateOf<SubcategoryWithProducts?>(null) }
    var deleteProductTarget by remember { mutableStateOf<ProductItem?>(null) }
    var putBackTarget by remember { mutableStateOf<ProductItem?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var confirmDeleteExpired by remember { mutableStateOf(false) }
    var wasteOverlayCount by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf<ActionToast?>(null) }
    var stampedOverlayIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(wasteOverlayCount) {
        if (wasteOverlayCount > 0) {
            delay(2200L)
            wasteOverlayCount = 0
        }
    }

    if (category == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStateView(
                icon = Icons.Rounded.DeleteOutline,
                title = stringResource(R.string.no_products),
                subtitle = ""
            )
        }
        return
    }

    val now = dependencies.clock.now()
    val baseProducts = remember(category, selectedSubcategoryId) {
        if (selectedSubcategory != null) selectedSubcategory.activeProducts else category.activeProducts
    }
    val expiringCount = remember(baseProducts, now) {
        baseProducts.count { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS }
    }
    val freshCount = remember(baseProducts, now) {
        baseProducts.count { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) > ExpirationPolicy.WARNING_DAYS }
    }
    val frozenCount = remember(baseProducts) {
        baseProducts.count { it.isFrozen }
    }
    val hasFrozen = frozenCount > 0
    if (filter == ProductFilter.FROZEN && !hasFrozen) filter = ProductFilter.ALL

    val searchedProducts = remember(searchQuery, baseProducts, categories, shoppingLists, selectedSubcategory, category) {
        if (searchQuery.isBlank()) {
            baseProducts
        } else {
            val searchScope = if (selectedSubcategory != null) {
                SearchScope.Subcategory(selectedSubcategory)
            } else {
                SearchScope.Category(category)
            }
            val result = PantrySearch.search(searchQuery, categories, shoppingLists, searchScope)
            result.products
        }
    }
    LaunchedEffect(searchQuery, searchedProducts) {
        if (searchQuery.isNotBlank()) {
            dependencies.analytics.trackSearch(global = false, resultCount = searchedProducts.size)
        }
    }

    val filteredProducts = remember(searchedProducts, filter, now) {
        val list = when (filter) {
            ProductFilter.ALL -> searchedProducts
            ProductFilter.EXPIRING -> searchedProducts.filter { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS }
            ProductFilter.FRESH -> searchedProducts.filter { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) > ExpirationPolicy.WARNING_DAYS }
            ProductFilter.FROZEN -> searchedProducts.filter { it.isFrozen }
        }
        list.sortedBy { it.expirationDate }
    }
    val expiredProducts = remember(baseProducts, now) {
        baseProducts.filter { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) < 0 }
    }

    fun addProductBackToList(item: ProductItem, list: ShoppingListEntity?) {
        scope.launch {
            val targetList = dependencies.store.addProductToList(
                name = item.name,
                quantity = item.quantity,
                list = list
            )
            if (targetList != null) {
                toast = ActionToast(
                    message = context.getString(R.string.added_to_list, item.name, targetList.name)
                )
            }
        }
    }

    fun performConsume(item: ProductItem) {
        if (item.id in stampedOverlayIds) return
        Haptics.perform(view, Haptics.STAMP)
        stampedOverlayIds = stampedOverlayIds + item.id
        scope.launch {
            delay(500L)
            dependencies.store.consume(item.entity)
            stampedOverlayIds = stampedOverlayIds - item.id
            toast = ActionToast(
                message = context.getString(R.string.consumed_product, item.name),
                actionLabel = context.getString(R.string.put_back_on_list),
                onAction = {
                    val activeLists = shoppingLists.filter { !it.isPurchased }
                    if (activeLists.size > 1) {
                        putBackTarget = item
                    } else {
                        addProductBackToList(item, activeLists.firstOrNull())
                    }
                }
            )
        }
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = selectedSubcategory?.emoji ?: category.emoji,
                                    fontSize = 22.sp
                                )
                                Text(
                                    text = selectedSubcategory?.name ?: category.name,
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            if (selectedSubcategory != null) {
                                IconButton(onClick = { selectedSubcategoryId = null }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
                                }
                            } else if (onBack != null) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
                                }
                            }
                        },
                        actions = {
                            if (expiredProducts.isNotEmpty()) {
                                TextButton(onClick = { confirmDeleteExpired = true }) {
                                    Text(
                                        text = expiredProducts.size.toString(),
                                        color = colors.expired,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.expired, modifier = Modifier.size(18.dp))
                                }
                            }
                            Box {
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = colors.textPrimary)
                                }
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    if (selectedSubcategory == null) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.new_subcategory)) },
                                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                onOpenCategoryForm(CategoryFormMode.AddSubcategory(category.id))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.edit)) },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                onEditCategory(category)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.delete), color = colors.expired) },
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.expired) },
                                            onClick = {
                                                showMenu = false
                                                onDeleteCategory(category)
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.edit_subcategory)) },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                onOpenCategoryForm(CategoryFormMode.EditSubcategory(selectedSubcategory.entity))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.delete_subcategory), color = colors.expired) },
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.expired) },
                                            onClick = {
                                                showMenu = false
                                                deleteSubTarget = selectedSubcategory
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (selectedSubcategory != null) stringResource(R.string.export_subcategory)
                                                else stringResource(R.string.export_category)
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            val exporter = PantryExporter(context, nowMillis = dependencies.clock.now())
                                            val scopeTarget = if (selectedSubcategory != null) {
                                                ExportScope.Subcategory(category, selectedSubcategory)
                                            } else {
                                                ExportScope.Category(category)
                                            }
                                            val file = exporter.exportToFile(scopeTarget, categories, shoppingLists)
                                            context.startActivity(Intent.createChooser(exporter.shareIntent(file), category.name))
                                        }
                                    )
                                }
                            }
                        }
                    )
                },
                floatingActionButton = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        SealFloatingActionButton(
                            icon = Icons.Rounded.QrCodeScanner,
                            label = stringResource(R.string.quick_add),
                            prominent = false,
                            onClick = {
                                Haptics.press(view)
                                onOpenQuickAdd(category.id, selectedSubcategoryId, true)
                            }
                        )
                        SealFloatingActionButton(
                            icon = Icons.Rounded.Add,
                            label = stringResource(R.string.add_product),
                            prominent = true,
                            onClick = {
                                Haptics.press(view)
                                productFormMode = ProductFormMode.Add(
                                    category = category,
                                    preselectedSubcategoryId = selectedSubcategoryId
                                )
                            }
                        )
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = PantryTheme.Spacing.md,
                        end = PantryTheme.Spacing.md,
                        top = PantryTheme.Spacing.xs,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    item(key = "category_search") {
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
                                        text = stringResource(
                                            R.string.search_in_category,
                                            selectedSubcategory?.name ?: category.name
                                        ),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

                    if (selectedSubcategory == null) {
                        item(key = "subcategories_strip") {
                            Text(
                                text = stringResource(R.string.subcategories_title),
                                style = PantryTheme.Typography.labelCaps,
                                color = colors.textMuted,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                            ) {
                                items(category.subcategories, key = { it.id }) { sub ->
                                    val subInteraction = remember { MutableInteractionSource() }
                                    val subPressed by subInteraction.collectIsPressedAsState()
                                    val subScale by animateFloatAsState(
                                        targetValue = if (subPressed && !reduceMotion) 0.96f else 1f,
                                        animationSpec = PantryTheme.Animation.bouncy(),
                                        label = "subScale"
                                    )
                                    LabelCard(
                                        modifier = Modifier
                                            .width(156.dp)
                                            .graphicsLayer {
                                                scaleX = subScale
                                                scaleY = subScale
                                            }
                                            .combinedClickable(
                                                interactionSource = subInteraction,
                                                indication = null,
                                                onClick = {
                                                    Haptics.perform(view, Haptics.SELECT)
                                                    selectedSubcategoryId = sub.id
                                                },
                                                onLongClick = {
                                                    Haptics.perform(view, Haptics.PRESS)
                                                    onOpenCategoryForm(CategoryFormMode.EditSubcategory(sub.entity))
                                                }
                                            )
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(sub.emoji, fontSize = 22.sp)
                                                Text(
                                                    text = sub.activeProducts.size.toString(),
                                                    style = PantryTheme.Typography.bodySemibold,
                                                    color = colors.accent
                                                )
                                            }
                                            Text(
                                                text = sub.name,
                                                style = PantryTheme.Typography.bodySemibold,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                item(key = "add_subcategory_card") {
                                    val shape = RoundedCornerShape(PantryTheme.Radius.medium)
                                    Box(
                                        modifier = Modifier
                                            .width(136.dp)
                                            .height(74.dp)
                                            .clip(shape)
                                            .background(colors.bgElevated.copy(alpha = 0.65f))
                                            .drawBehind {
                                                drawRoundRect(
                                                    color = colors.border,
                                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                                        PantryTheme.Radius.medium.toPx()
                                                    ),
                                                    style = Stroke(
                                                        width = 1.2.dp.toPx(),
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                                                    )
                                                )
                                            }
                                            .pressScaleClickable(scaleDown = 0.96f) {
                                                Haptics.perform(view, Haptics.TAP)
                                                onOpenCategoryForm(CategoryFormMode.AddSubcategory(category.id))
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                            Text(
                                                text = stringResource(R.string.new_subcategory),
                                                style = PantryTheme.Typography.caption,
                                                color = colors.accent,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            DoubleRule(modifier = Modifier.padding(top = PantryTheme.Spacing.md))
                        }
                    }

                    // Filter Pills with animated colors + counts
                    item(key = "filter_pills") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            val pills = buildList {
                                add(Triple(ProductFilter.ALL, context.getString(R.string.filter_all), baseProducts.size))
                                add(Triple(ProductFilter.EXPIRING, context.getString(R.string.filter_expiring), expiringCount))
                                add(Triple(ProductFilter.FRESH, context.getString(R.string.filter_fresh), freshCount))
                                if (hasFrozen) add(Triple(ProductFilter.FROZEN, context.getString(R.string.filter_frozen), frozenCount))
                            }
                            items(pills, key = { it.first.name }) { (pillFilter, label, count) ->
                                val active = filter == pillFilter
                                val pillBg by animateColorAsState(
                                    targetValue = if (active) colors.accent else colors.bgElevated,
                                    animationSpec = PantryTheme.Animation.quick(),
                                    label = "pillBg"
                                )
                                val pillBorder by animateColorAsState(
                                    targetValue = if (active) colors.accent else colors.border,
                                    animationSpec = PantryTheme.Animation.quick(),
                                    label = "pillBorder"
                                )
                                val pillText by animateColorAsState(
                                    targetValue = if (active) Color.White else colors.textPrimary,
                                    animationSpec = PantryTheme.Animation.quick(),
                                    label = "pillText"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                        .background(pillBg)
                                        .border(1.dp, pillBorder, RoundedCornerShape(PantryTheme.Radius.chip))
                                        .pressScaleClickable(scaleDown = 0.95f) {
                                            Haptics.perform(view, Haptics.SELECT)
                                            filter = pillFilter
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "$label ($count)",
                                        style = PantryTheme.Typography.caption,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pillText
                                    )
                                }
                            }
                        }
                    }

                    if (filteredProducts.isEmpty()) {
                        item(key = "empty_products") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateView(
                                    icon = Icons.Rounded.DeleteOutline,
                                    title = stringResource(
                                        if (baseProducts.isEmpty()) R.string.no_products else R.string.filter_empty_title
                                    ),
                                    subtitle = if (baseProducts.isEmpty()) {
                                        stringResource(R.string.no_products_in_category, selectedSubcategory?.name ?: category.name)
                                    } else {
                                        stringResource(R.string.empty_pantry_subtitle)
                                    },
                                    actionTitle = if (baseProducts.isEmpty()) stringResource(R.string.add_product) else null,
                                    onAction = if (baseProducts.isEmpty()) {
                                        {
                                            productFormMode = ProductFormMode.Add(
                                                category = category,
                                                preselectedSubcategoryId = selectedSubcategoryId
                                            )
                                        }
                                    } else null
                                )
                            }
                        }
                    } else {
                        items(filteredProducts, key = { it.id }) { item ->
                            ProductRowCard(
                                item = item,
                                now = now,
                                isStampedConsumed = item.id in stampedOverlayIds,
                                categoryName = category.name,
                                showsSubcategory = selectedSubcategory == null,
                                canFreeze = dependencies.store.canFreeze(item.entity),
                                subcategories = category.subcategories,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = PantryTheme.Animation.quick(),
                                    fadeOutSpec = PantryTheme.Animation.quick(),
                                    placementSpec = PantryTheme.Animation.smooth()
                                ),
                                onClick = {
                                    Haptics.tap(view)
                                    productFormMode = ProductFormMode.Edit(item, category)
                                },
                                onConsume = { performConsume(item) },
                                onToggleOpen = {
                                    scope.launch {
                                        Haptics.perform(view, Haptics.SELECT)
                                        if (item.isOpened) {
                                            dependencies.store.markUnopened(item.entity)
                                        } else {
                                            val updated = dependencies.store.markOpened(item.entity)
                                            toast = ActionToast(
                                                message = context.getString(
                                                    R.string.opened_notice,
                                                    updated.name,
                                                    formatAbbrevDate(updated.expirationDate)
                                                )
                                            )
                                        }
                                    }
                                },
                                onFreezeOrThaw = {
                                    scope.launch {
                                        Haptics.perform(view, Haptics.SELECT)
                                        if (item.isFrozen) {
                                            val prevExp = item.expirationDate
                                            val updated = dependencies.store.thaw(item.entity)
                                            toast = ActionToast(
                                                message = context.getString(
                                                    R.string.thawed_notice,
                                                    updated.name,
                                                    formatAbbrevDate(updated.expirationDate)
                                                ),
                                                actionLabel = context.getString(R.string.undo),
                                                onAction = {
                                                    scope.launch { dependencies.store.undoThaw(updated, prevExp) }
                                                }
                                            )
                                        } else if (dependencies.store.canFreeze(item.entity)) {
                                            val updated = dependencies.store.freeze(item.entity)
                                            toast = ActionToast(
                                                message = context.getString(
                                                    R.string.frozen_notice,
                                                    updated.name,
                                                    formatAbbrevDate(updated.expirationDate)
                                                ),
                                                actionLabel = context.getString(R.string.undo),
                                                onAction = {
                                                    scope.launch { dependencies.store.unfreeze(updated) }
                                                }
                                            )
                                        }
                                    }
                                },
                                onUnfreeze = {
                                    scope.launch { dependencies.store.unfreeze(item.entity) }
                                },
                                onMoveToSubcategory = { targetSubId ->
                                    scope.launch { dependencies.store.moveProduct(item.entity, targetSubId) }
                                },
                                onDelete = {
                                    Haptics.destructive(view)
                                    deleteProductTarget = item
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = wasteOverlayCount > 0,
                enter = fadeIn(PantryTheme.Animation.quick()) + scaleIn(initialScale = 0.85f, animationSpec = PantryTheme.Animation.bouncy()),
                exit = fadeOut(PantryTheme.Animation.quick()) + scaleOut(targetScale = 0.9f, animationSpec = PantryTheme.Animation.quick()),
                modifier = Modifier.align(Alignment.Center)
            ) {
                LabelCard(
                    modifier = Modifier.padding(horizontal = PantryTheme.Spacing.xl)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                        modifier = Modifier.padding(PantryTheme.Spacing.sm)
                    ) {
                        StampView(
                            text = stringResource(R.string.stamp_wasted),
                            color = colors.expired,
                            rotation = -6f
                        )
                        Text(
                            text = stringResource(R.string.products_expired_deleted, wasteOverlayCount),
                            style = PantryTheme.Typography.bodySemibold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.try_better_next_time),
                            style = PantryTheme.Typography.caption,
                            color = colors.textSecondary
                        )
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

    val activeProductMode = productFormMode
    if (activeProductMode != null) {
        ProductFormSheet(
            mode = activeProductMode,
            dependencies = dependencies,
            onDismiss = { productFormMode = null }
        )
    }

    val subToDelete = deleteSubTarget
    if (subToDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteSubTarget = null },
            title = { Text(stringResource(R.string.delete_subcategory)) },
            text = {
                Text(stringResource(R.string.delete_subcategory_message, subToDelete.activeProducts.size, subToDelete.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dependencies.store.deleteSubcategory(subToDelete, PantryStore.SubcategoryDeletion.MOVE_TO_PARENT)
                        if (selectedSubcategoryId == subToDelete.id) selectedSubcategoryId = null
                    }
                    deleteSubTarget = null
                }) {
                    Text(stringResource(R.string.move_products_to_category, category.name))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        dependencies.store.deleteSubcategory(subToDelete, PantryStore.SubcategoryDeletion.DELETE_PRODUCTS)
                        if (selectedSubcategoryId == subToDelete.id) selectedSubcategoryId = null
                    }
                    deleteSubTarget = null
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            }
        )
    }

    if (confirmDeleteExpired) {
        AlertDialog(
            onDismissRequest = { confirmDeleteExpired = false },
            title = { Text(stringResource(R.string.delete_expired_products_confirm, expiredProducts.size)) },
            text = { Text(stringResource(R.string.delete_expired_products_message, expiredProducts.size)) },
            confirmButton = {
                TextButton(onClick = {
                    val count = expiredProducts.size
                    scope.launch { dependencies.store.deleteExpired(expiredProducts.map { it.entity }) }
                    confirmDeleteExpired = false
                    wasteOverlayCount = count
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteExpired = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    deleteProductTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteProductTarget = null },
            title = { Text(stringResource(R.string.delete_product)) },
            text = { Text(stringResource(R.string.delete_product_confirm, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    Haptics.destructive(view)
                    scope.launch { dependencies.store.delete(target.entity) }
                    deleteProductTarget = null
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteProductTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    putBackTarget?.let { item ->
        val activeLists = shoppingLists.filter { !it.isPurchased }
        AlertDialog(
            onDismissRequest = { putBackTarget = null },
            title = { Text(stringResource(R.string.put_back_on_list)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeLists.forEach { list ->
                        TextButton(
                            onClick = {
                                addProductBackToList(item, list)
                                putBackTarget = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(list.name, color = colors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { putBackTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductRowCard(
    item: ProductItem,
    now: Long,
    isStampedConsumed: Boolean,
    categoryName: String,
    showsSubcategory: Boolean,
    canFreeze: Boolean,
    subcategories: List<SubcategoryWithProducts>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onConsume: () -> Unit,
    onToggleOpen: () -> Unit,
    onFreezeOrThaw: () -> Unit,
    onUnfreeze: () -> Unit,
    onMoveToSubcategory: (String?) -> Unit,
    onDelete: () -> Unit
) {
    val product = item.entity
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    var showMenu by remember { mutableStateOf(false) }
    val rowSubcategory = if (showsSubcategory) subcategories.firstOrNull { it.id == product.subcategoryId } else null

    val statusColor = when {
        product.isFrozen -> Color(0xFF4A789C)
        else -> colors.colorFor(item.expirationStatus(now))
    }

    val tiltRotation by animateFloatAsState(
        targetValue = if (isStampedConsumed && !reduceMotion) -1.5f else 0f,
        animationSpec = PantryTheme.Animation.stamp(),
        label = "consumeTilt"
    )

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onConsume()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val isConsume = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(PantryTheme.Radius.small))
                    .background(if (isConsume) colors.freshSoft else colors.expiredSoft)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isConsume) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = if (isConsume) Icons.Rounded.Check else Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = if (isConsume) colors.fresh else colors.expired
                )
            }
        }
    ) {
        val shape = RoundedCornerShape(PantryTheme.Radius.small)
        val shadowColor = colors.textPrimary.copy(alpha = 0.14f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = tiltRotation }
                .shadow(4.dp, shape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(shape)
                .background(colors.cardBackground)
                .border(0.5.dp, colors.divider.copy(alpha = 0.8f), shape)
                .pressScaleClickable(scaleDown = 0.98f, onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Full-height left status ribbon (5dp matching iOS)
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(statusColor)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = PantryTheme.Spacing.md, vertical = PantryTheme.Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = product.name,
                            style = PantryTheme.Typography.headline,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        DottedLeader(modifier = Modifier.weight(1f).width(16.dp))
                        if (product.isFrozen) {
                            com.patriziopezzilli.mypantry.ui.components.InfoTag(
                                text = stringResource(R.string.filter_frozen),
                                color = Color(0xFF3E6B89),
                                icon = Icons.Rounded.AcUnit
                            )
                        } else {
                            ExpirationBadge(expirationMillis = product.expirationDate)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
                    ) {
                        Text(
                            text = formatAbbrevDate(product.expirationDate),
                            style = PantryTheme.Typography.aside,
                            color = colors.textSecondary
                        )
                        if (product.isOpened) {
                            val daysOpened = item.daysSinceOpened(now)
                            Text(
                                text = "· " + if (daysOpened != null) stringResource(R.string.opened_days_ago, daysOpened) else stringResource(R.string.recipes_prompt_opened),
                                style = PantryTheme.Typography.caption,
                                color = colors.warningText
                            )
                        }
                        if (product.isFrozen) {
                            val frozenDays = item.daysInFreezer(now)
                            if (frozenDays != null) {
                                Text(
                                    text = "· " + stringResource(R.string.frozen_days_ago, frozenDays),
                                    style = PantryTheme.Typography.caption,
                                    color = Color(0xFF3E6B89)
                                )
                            }
                        } else if (product.thawedAt != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(11.dp))
                                Text(
                                    text = stringResource(R.string.thawed_label),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.warningText
                                )
                            }
                        }
                        if (!product.quantity.isNullOrBlank()) {
                            Text(
                                text = "· ${product.quantity}",
                                style = PantryTheme.Typography.caption,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (rowSubcategory != null) {
                            Text(
                                text = "· ${rowSubcategory.emoji} ${rowSubcategory.name}",
                                style = PantryTheme.Typography.caption,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.stamp_consumed), color = colors.freshText) },
                            leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.freshText) },
                            onClick = {
                                showMenu = false
                                onConsume()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (product.isOpened) R.string.mark_unopened else R.string.mark_opened_today)) },
                            onClick = {
                                showMenu = false
                                onToggleOpen()
                            }
                        )
                        if (product.isFrozen || canFreeze) {
                            DropdownMenuItem(
                                text = { Text(stringResource(if (product.isFrozen) R.string.thaw else R.string.freeze)) },
                                onClick = {
                                    showMenu = false
                                    onFreezeOrThaw()
                                }
                            )
                        }
                        if (product.isFrozen && product.expirationBeforeFreeze != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.unfreeze)) },
                                onClick = {
                                    showMenu = false
                                    onUnfreeze()
                                }
                            )
                        }
                        if (product.subcategoryId != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.directly_in, categoryName)) },
                                onClick = {
                                    showMenu = false
                                    onMoveToSubcategory(null)
                                }
                            )
                        }
                        if (subcategories.isNotEmpty()) {
                            subcategories.forEach { sub ->
                                if (sub.id != product.subcategoryId) {
                                    DropdownMenuItem(
                                        text = { Text("${stringResource(R.string.move_to)} ${sub.emoji} ${sub.name}") },
                                        onClick = {
                                            showMenu = false
                                            onMoveToSubcategory(sub.id)
                                        }
                                    )
                                }
                            }
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_product)) },
                            onClick = {
                                showMenu = false
                                onClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete), color = colors.expired) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (isStampedConsumed) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.bgPrimary.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    StampView(
                        text = stringResource(R.string.stamp_consumed),
                        color = colors.freshText,
                        icon = Icons.Rounded.Check,
                        rotation = -8f,
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1.55f
                            scaleY = 1.55f
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WasteOverlaySheet(
    dependencies: AppDependencies,
    onDismiss: () -> Unit,
    onOpenProduct: (categoryId: String, productId: String) -> Unit
) {
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val categories by dependencies.store.categoriesFlow.collectAsState()
    val now = dependencies.clock.now()
    val urgent = remember(categories, now) {
        categories.flatMap { cat ->
            cat.activeProducts
                .filter { !it.isFrozen && ExpirationPolicy.daysUntil(it.expirationDate, now) <= ExpirationPolicy.WARNING_DAYS }
                .map { cat to it }
        }.sortedBy { it.second.expirationDate }
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.waste_warning),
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
            }
        ) { innerPadding ->
            if (urgent.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Check,
                        title = stringResource(R.string.all_fresh_status),
                        subtitle = ""
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = PantryTheme.Spacing.md,
                        end = PantryTheme.Spacing.md,
                        top = PantryTheme.Spacing.xs,
                        bottom = 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    items(urgent, key = { it.second.id }) { (cat, prod) ->
                        LabelCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(placementSpec = PantryTheme.Animation.smooth())
                                .pressScaleClickable(scaleDown = 0.98f) { onOpenProduct(cat.id, prod.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(cat.emoji, fontSize = 22.sp)
                                Spacer(Modifier.width(PantryTheme.Spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.name,
                                        style = PantryTheme.Typography.bodySemibold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = cat.name,
                                        style = PantryTheme.Typography.caption,
                                        color = colors.textSecondary
                                    )
                                }
                                DottedLeader(modifier = Modifier.width(24.dp))
                                Spacer(Modifier.width(8.dp))
                                ExpirationBadge(expirationMillis = prod.expirationDate)
                                IconButton(onClick = {
                                    Haptics.perform(view, Haptics.STAMP)
                                    scope.launch { dependencies.store.consume(prod.entity) }
                                }) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.fresh)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
