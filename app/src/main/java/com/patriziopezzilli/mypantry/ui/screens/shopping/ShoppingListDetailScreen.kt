package com.patriziopezzilli.mypantry.ui.screens.shopping

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.RestockAdvisor
import com.patriziopezzilli.mypantry.core.intake.IntakeBuilder
import com.patriziopezzilli.mypantry.core.intake.IntakeItem
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.ProductSource
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.screens.intake.IntakeReviewScreen
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListDetailScreen(
    dependencies: AppDependencies,
    listId: String,
    onBack: (() -> Unit)? = null
) {
    val view = LocalView.current
    val context = LocalContext.current
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.SHOPPING_LIST_DETAIL)
    }

    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val categories by dependencies.store.categoriesFlow.collectAsState()
    val patterns by dependencies.store.patternsFlow.collectAsState()
    val liveRevision by dependencies.liveActivities.revision.collectAsState()

    val list = shoppingLists.firstOrNull { it.id == listId }
    var newItemName by remember { mutableStateOf("") }
    var newItemQuantity by remember { mutableStateOf("") }
    var newItemCategory by remember { mutableStateOf("") }
    var showExtraFields by remember { mutableStateOf(false) }
    var newItemPriority by remember { mutableStateOf(ShoppingItem.Priority.MEDIUM) }
    var intakeItemsForPantry by remember { mutableStateOf<List<IntakeItem>?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var confirmDeleteList by remember { mutableStateOf(false) }

    LaunchedEffect(intakeItemsForPantry != null) {
        if (intakeItemsForPantry != null) {
            dependencies.analytics.trackScreen(AnalyticsService.Screen.PANTRY_INTAKE)
        }
    }

    if (list == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStateView(
                icon = Icons.Rounded.ShoppingBag,
                title = stringResource(R.string.no_shopping_list),
                subtitle = ""
            )
        }
        return
    }

    val isShoppingLive = remember(liveRevision, list.id) { dependencies.liveActivities.isShopping(list.id) }
    val checkedReadyForPantry = list.items.filter { it.isPurchased && it.addedToPantryAt == null }
    val habitMap = remember(patterns) { patterns.associate { RestockAdvisor.key(it.productName) to it.suggestedExpirationDays } }
    val restockSuggestions = remember(patterns, categories, shoppingLists) {
        val habits = patterns.map { RestockAdvisor.Habit(it) }
        val inPantry = categories.flatMap { c -> c.activeProducts.map { it.name } }
        val onLists = shoppingLists.flatMap { l -> l.items.filter { !it.isPurchased }.map { it.name } }
        RestockAdvisor.suggestions(habits, inPantry, onLists, dependencies.clock.now())
    }

    fun openIntakeReview(itemsToReview: List<ShoppingItem>) {
        if (itemsToReview.isEmpty() || categories.isEmpty()) return
        val builder = IntakeBuilder(
            categories = categories,
            matcher = dependencies.categoryMatcher,
            habitDays = { name -> habitMap[RestockAdvisor.key(name)] ?: 0 },
            now = dependencies.clock.now()
        )
        val sources = itemsToReview.map {
            IntakeBuilder.Source(
                name = it.name,
                quantity = it.quantity.ifBlank { null },
                shoppingItemId = it.id,
                fallbackKind = if (it.category.isNotBlank()) ProductClassifier.kind(it.category) else null
            )
        }
        intakeItemsForPantry = builder.items(sources)
    }

    fun submitNewItem() {
        val trimmed = newItemName.trim()
        if (trimmed.isEmpty()) return
        Haptics.perform(view, Haptics.TAP)
        val qty = newItemQuantity.trim()
        val cat = newItemCategory.trim()
        scope.launch {
            dependencies.store.addItem(
                ShoppingItem(
                    name = trimmed,
                    quantity = qty,
                    category = cat,
                    priority = newItemPriority
                ),
                list
            )
        }
        newItemName = ""
        newItemQuantity = ""
        newItemCategory = ""
    }

    val pendingReview = intakeItemsForPantry
    if (pendingReview != null) {
        val builder = remember(categories, habitMap) {
            IntakeBuilder(
                categories = categories,
                matcher = dependencies.categoryMatcher,
                habitDays = { name -> habitMap[RestockAdvisor.key(name)] ?: 0 },
                now = dependencies.clock.now()
            )
        }
        IntakeReviewScreen(
            title = stringResource(R.string.add_to_pantry),
            items = pendingReview,
            categories = categories,
            currencyCode = dependencies.currency.effectiveCode,
            onItemsChange = { intakeItemsForPantry = it },
            onConfirm = { confirmed ->
                scope.launch {
                    builder.learnCorrections(confirmed)
                    val drafts = builder.drafts(confirmed, dependencies.notificationSettings.defaultReminderDays)
                        .map { (draft, cat) -> draft to cat.entity }
                    dependencies.store.addProducts(drafts, ProductSource.SHOPPING_LIST)
                    val movedIds = confirmed.filter { it.isIncluded }.mapNotNull { it.shoppingItemId }.toSet()
                    if (movedIds.isNotEmpty()) {
                        dependencies.store.markAddedToPantry(movedIds, list)
                    }
                    intakeItemsForPantry = null
                }
            },
            onCancel = { intakeItemsForPantry = null }
        )
        return
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = list.name,
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
                            }
                        }
                    },
                    actions = {
                        if (dependencies.liveActivities.canStartShopping(list) || isShoppingLive) {
                            TextButton(onClick = {
                                Haptics.perform(view, Haptics.TAP)
                                if (isShoppingLive) {
                                    dependencies.liveActivities.stopShopping(list.id)
                                } else {
                                    dependencies.liveActivities.startShopping(list)
                                }
                            }) {
                                Text(
                                    text = stringResource(if (isShoppingLive) R.string.stop_shopping else R.string.start_shopping),
                                    color = colors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = colors.textPrimary)
                            }
                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.share_list)) },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val body = buildString {
                                            appendLine(list.name)
                                            list.items.forEach { item ->
                                                val box = if (item.isPurchased) "☑" else "☐"
                                                val qty = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                                                appendLine("$box ${item.name}$qty")
                                            }
                                        }.trim()
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, list.name)
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                        context.startActivity(Intent.createChooser(intent, list.name))
                                    }
                                )
                                if (!list.isPurchased) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.mark_as_completed)) },
                                        leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.fresh) },
                                        onClick = {
                                            showOverflowMenu = false
                                            scope.launch { dependencies.store.markCompleted(list) }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete), color = colors.expired) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.expired) },
                                    onClick = {
                                        showOverflowMenu = false
                                        confirmDeleteList = true
                                    }
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = PantryTheme.Spacing.md,
                    end = PantryTheme.Spacing.md,
                    top = PantryTheme.Spacing.xs,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
            ) {
                item(key = "progress_ring") {
                    val total = list.items.size
                    val done = list.items.count { it.isPurchased }
                    val targetProgress = if (total > 0) done.toFloat() / total.toFloat() else 0f
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = if (reduceMotion) tween(0) else PantryTheme.Animation.smooth(),
                        label = "shoppingRing"
                    )
                    if (total > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(52.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = colors.divider,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = colors.primary,
                                        startAngle = -90f,
                                        sweepAngle = animatedProgress * 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Text(
                                    text = "${(animatedProgress * 100f).roundToInt()}%",
                                    style = PantryTheme.Typography.caption2,
                                    color = colors.textPrimary
                                )
                            }
                            Text(
                                text = stringResource(R.string.a11y_list_progress, done, total),
                                style = PantryTheme.Typography.headline,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                // Inline composer
                item(key = "composer") {
                    LabelCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = newItemName,
                                    onValueChange = { newItemName = it },
                                    placeholder = { Text(stringResource(R.string.add_item)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitNewItem() }),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { showExtraFields = !showExtraFields }) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = if (showExtraFields) colors.accent else colors.textMuted
                                    )
                                }
                                IconButton(
                                    onClick = ::submitNewItem,
                                    enabled = newItemName.trim().isNotEmpty()
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_item), tint = colors.accent)
                                }
                            }
                            if (showExtraFields) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = newItemQuantity,
                                        onValueChange = { newItemQuantity = it },
                                        label = { Text(stringResource(R.string.quantity_optional_short)) },
                                        placeholder = { Text(stringResource(R.string.quantity_placeholder)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = newItemCategory,
                                        onValueChange = { newItemCategory = it },
                                        label = { Text(stringResource(R.string.category_label)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (restockSuggestions.isNotEmpty() && !list.isPurchased) {
                    item(key = "restock_in_detail") {
                        RestockSuggestionsCard(
                            suggestions = restockSuggestions,
                            onAddSuggestion = { suggestion ->
                                dependencies.analytics.trackRestockSuggestionUsed()
                                scope.launch {
                                    dependencies.store.addProductToList(suggestion.name, list = list)
                                }
                            }
                        )
                    }
                }

                if (checkedReadyForPantry.isNotEmpty() && categories.isNotEmpty()) {
                    item(key = "to_pantry_cta") {
                        PastelButton(
                            title = stringResource(R.string.add_to_pantry) + " (${checkedReadyForPantry.size})",
                            kind = PastelButtonKind.PRIMARY,
                            icon = Icons.Rounded.Inventory2,
                            onClick = { openIntakeReview(checkedReadyForPantry) }
                        )
                    }
                }

                if (list.items.isEmpty()) {
                    item(key = "empty_items") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                icon = Icons.Rounded.ShoppingBag,
                                title = stringResource(R.string.add_items_to_list),
                                subtitle = stringResource(R.string.add_first_item)
                            )
                        }
                    }
                } else {
                    val unpurchased = list.items.filter { !it.isPurchased }
                    val completed = list.items.filter { it.isPurchased }
                    val groupedUnpurchased = unpurchased
                        .groupBy { it.category.trim() }
                        .entries
                        .sortedWith(compareBy<Map.Entry<String, List<ShoppingItem>>> { it.key.isEmpty() }.thenBy { it.key.lowercase() })

                    groupedUnpurchased.forEach { (aisle, aisleItems) ->
                        if (aisle.isNotEmpty()) {
                            item(key = "aisle_$aisle") {
                                Text(
                                    text = aisle.uppercase(),
                                    style = PantryTheme.Typography.labelCaps,
                                    color = colors.textMuted,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                        items(aisleItems, key = { it.id }) { item ->
                            ShoppingItemRow(
                                item = item,
                                onToggle = {
                                    Haptics.perform(view, Haptics.SELECT)
                                    val willCompleteList = !item.isPurchased &&
                                        list.items.none { !it.isPurchased && it.id != item.id }
                                    scope.launch {
                                        dependencies.store.toggleItem(item.id, list)
                                        if (willCompleteList) {
                                            val ready = (checkedReadyForPantry + item)
                                                .distinctBy { it.id }
                                                .filter { it.addedToPantryAt == null }
                                            if (ready.isNotEmpty()) {
                                                openIntakeReview(ready)
                                            }
                                        }
                                    }
                                },
                                onDelete = {
                                    scope.launch { dependencies.store.deleteItem(item.id, list) }
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = PantryTheme.Animation.quick(),
                                    placementSpec = PantryTheme.Animation.smooth()
                                )
                            )
                        }
                    }

                    if (completed.isNotEmpty()) {
                        if (unpurchased.isNotEmpty()) {
                            item(key = "completed_items_header") {
                                Text(
                                    text = stringResource(R.string.completed_lists),
                                    style = PantryTheme.Typography.labelCaps,
                                    color = colors.textMuted,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                        items(completed, key = { it.id }) { item ->
                            ShoppingItemRow(
                                item = item,
                                onToggle = {
                                    Haptics.perform(view, Haptics.SELECT)
                                    scope.launch { dependencies.store.toggleItem(item.id, list) }
                                },
                                onDelete = {
                                    scope.launch { dependencies.store.deleteItem(item.id, list) }
                                },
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

    if (confirmDeleteList) {
        AlertDialog(
            onDismissRequest = { confirmDeleteList = false },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.delete_list_confirm, list.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dependencies.store.deleteShoppingList(list) }
                    confirmDeleteList = false
                    onBack?.invoke()
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteList = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    val checkBg by animateColorAsState(
        targetValue = if (item.isPurchased) colors.fresh else colors.bgSurface,
        animationSpec = PantryTheme.Animation.quick(),
        label = "checkBg"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (item.isPurchased) colors.fresh else colors.border,
        animationSpec = PantryTheme.Animation.quick(),
        label = "checkBorder"
    )
    LabelCard(
        modifier = modifier
            .fillMaxWidth()
            .pressScaleClickable(scaleDown = 0.98f, onClick = onToggle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(checkBg)
                    .border(1.5.dp, checkBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (item.isPurchased) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = PantryTheme.Typography.bodySemibold,
                    color = if (item.isPurchased) colors.textMuted else colors.textPrimary,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None
                )
                val subtitle = listOf(item.quantity, item.category).filter { it.isNotBlank() }.joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = PantryTheme.Typography.caption,
                        color = colors.textMuted
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}
