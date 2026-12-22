package com.patriziopezzilli.mypantry.ui.screens.shopping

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.RestockAdvisor
import com.patriziopezzilli.mypantry.core.RestockSuggestion
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.DoubleRule
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PantryProgressBar
import com.patriziopezzilli.mypantry.ui.components.SealFloatingActionButton
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@Composable
fun ShoppingListsScreen(
    dependencies: AppDependencies,
    selectedListId: String? = null,
    isWideScreen: Boolean = false,
    onSelectList: (String) -> Unit
) {
    val view = LocalView.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()

    val shoppingLists by dependencies.store.shoppingListsFlow.collectAsState()
    val categories by dependencies.store.categoriesFlow.collectAsState()
    val patterns by dependencies.store.patternsFlow.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ShoppingListEntity?>(null) }
    var restockTarget by remember { mutableStateOf<RestockSuggestion?>(null) }
    var isSelecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showAllCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.SHOPPING_LISTS)
    }

    val activeLists = remember(shoppingLists) { shoppingLists.filter { !it.isPurchased } }
    val completedLists = remember(shoppingLists) { shoppingLists.filter { it.isPurchased } }
    val unpurchasedCount = remember(activeLists) {
        activeLists.sumOf { l -> l.items.count { !it.isPurchased } }
    }

    val restockSuggestions = remember(patterns, categories, shoppingLists) {
        val habits = patterns.map { RestockAdvisor.Habit(it) }
        val inPantry = categories.flatMap { c -> c.activeProducts.map { it.name } }
        val onLists = shoppingLists.flatMap { l -> l.items.filter { !it.isPurchased }.map { it.name } }
        RestockAdvisor.suggestions(habits, inPantry, onLists, dependencies.clock.now())
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = PantryTheme.Spacing.md,
                    end = PantryTheme.Spacing.md,
                    top = PantryTheme.Spacing.md,
                    bottom = 140.dp
                ),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.shopping_list),
                                style = PantryTheme.Typography.largeDisplay,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (shoppingLists.isNotEmpty()) {
                                if (isSelecting) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (selectedIds.isNotEmpty()) {
                                            TextButton(onClick = { confirmBulkDelete = true }) {
                                                Text(
                                                    text = "${stringResource(R.string.delete)} (${selectedIds.size})",
                                                    color = colors.expired
                                                )
                                            }
                                        }
                                        TextButton(onClick = {
                                            isSelecting = false
                                            selectedIds = emptySet()
                                        }) {
                                            Text(stringResource(R.string.cancel), color = colors.accent)
                                        }
                                    }
                                } else {
                                    TextButton(onClick = {
                                        Haptics.perform(view, Haptics.SELECT)
                                        isSelecting = true
                                    }) {
                                        Text(stringResource(R.string.select), color = colors.accent)
                                    }
                                }
                            }
                        }
                        if (shoppingLists.isNotEmpty()) {
                            val activeLabel = if (activeLists.size == 1) {
                                stringResource(R.string.active_lists_count_one)
                            } else {
                                stringResource(R.string.active_lists_count, activeLists.size)
                            }
                            val itemsLabel = if (unpurchasedCount == 1) {
                                stringResource(R.string.items_to_buy_count_one)
                            } else {
                                stringResource(R.string.items_to_buy_count, unpurchasedCount)
                            }
                            Text(
                                text = if (isSelecting) {
                                    stringResource(R.string.selected_count, selectedIds.size)
                                } else {
                                    "$activeLabel · $itemsLabel"
                                },
                                style = PantryTheme.Typography.caption,
                                color = colors.textSecondary
                            )
                        }
                        DoubleRule()
                    }
                }

                if (restockSuggestions.isNotEmpty()) {
                    item(key = "restock") {
                        RestockSuggestionsCard(
                            suggestions = restockSuggestions,
                            onAddSuggestion = { suggestion ->
                                dependencies.analytics.trackRestockSuggestionUsed()
                                if (activeLists.size > 1) {
                                    restockTarget = suggestion
                                } else {
                                    scope.launch {
                                        dependencies.store.addProductToList(
                                            name = suggestion.name,
                                            list = activeLists.firstOrNull()
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                if (shoppingLists.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                icon = Icons.Rounded.ShoppingCart,
                                title = stringResource(R.string.no_shopping_list),
                                subtitle = stringResource(R.string.no_shopping_list_subtitle)
                            )
                        }
                    }
                } else {
                    if (activeLists.isNotEmpty()) {
                        item(key = "active_header") {
                            Text(
                                text = stringResource(R.string.active),
                                style = PantryTheme.Typography.labelCaps,
                                color = colors.textMuted
                            )
                        }
                        items(activeLists, key = { it.id }) { list ->
                            val isChecked = list.id in selectedIds
                            ShoppingListCard(
                                list = list,
                                isSelected = selectedListId == list.id,
                                isMultiSelectMode = isSelecting,
                                isMultiSelected = isChecked,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = PantryTheme.Animation.quick(),
                                    fadeOutSpec = PantryTheme.Animation.quick(),
                                    placementSpec = PantryTheme.Animation.smooth()
                                ),
                                onClick = {
                                    if (isSelecting) {
                                        selectedIds = if (isChecked) selectedIds - list.id else selectedIds + list.id
                                    } else {
                                        Haptics.perform(view, Haptics.SELECT)
                                        onSelectList(list.id)
                                    }
                                },
                                onLongClick = {
                                    Haptics.perform(view, Haptics.PRESS)
                                    isSelecting = true
                                    selectedIds = selectedIds + list.id
                                },
                                onDelete = { deleteTarget = list }
                            )
                        }
                    }

                    if (completedLists.isNotEmpty()) {
                        item(key = "completed_header") {
                            Text(
                                text = stringResource(R.string.completed_lists),
                                style = PantryTheme.Typography.labelCaps,
                                color = colors.textMuted
                            )
                        }
                        val displayedCompleted = if (showAllCompleted) completedLists else completedLists.take(3)
                        items(displayedCompleted, key = { it.id }) { list ->
                            val isChecked = list.id in selectedIds
                            ShoppingListCard(
                                list = list,
                                isSelected = selectedListId == list.id,
                                isMultiSelectMode = isSelecting,
                                isMultiSelected = isChecked,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = PantryTheme.Animation.quick(),
                                    fadeOutSpec = PantryTheme.Animation.quick(),
                                    placementSpec = PantryTheme.Animation.smooth()
                                ),
                                onClick = {
                                    if (isSelecting) {
                                        selectedIds = if (isChecked) selectedIds - list.id else selectedIds + list.id
                                    } else {
                                        Haptics.perform(view, Haptics.SELECT)
                                        onSelectList(list.id)
                                    }
                                },
                                onLongClick = {
                                    Haptics.perform(view, Haptics.PRESS)
                                    isSelecting = true
                                    selectedIds = selectedIds + list.id
                                },
                                onDelete = { deleteTarget = list }
                            )
                        }
                        if (completedLists.size > 3) {
                            item(key = "toggle_completed") {
                                TextButton(
                                    onClick = { showAllCompleted = !showAllCompleted },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (showAllCompleted) {
                                            stringResource(R.string.show_fewer_completed)
                                        } else {
                                            stringResource(R.string.show_all_completed, completedLists.size)
                                        },
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SealFloatingActionButton(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.create_new_shopping_list),
                prominent = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = PantryTheme.Spacing.lg,
                        bottom = if (isWideScreen) PantryTheme.Spacing.lg else 96.dp
                    ),
                onClick = {
                    Haptics.perform(view, Haptics.TAP)
                    showCreateDialog = true
                }
            )
        }
    }

    if (showCreateDialog) {
        CreateShoppingListDialog(
            onConfirm = { listName ->
                scope.launch {
                    val created = dependencies.store.addShoppingList(listName)
                    if (created != null) {
                        Haptics.perform(view, Haptics.SUCCESS)
                        onSelectList(created.id)
                    }
                }
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    val listToDelete = deleteTarget
    if (listToDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.delete_list_confirm, listToDelete.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dependencies.store.deleteShoppingList(listToDelete) }
                    deleteTarget = null
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmBulkDelete) {
        val targets = shoppingLists.filter { it.id in selectedIds }
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text(stringResource(R.string.confirm_delete)) },
            text = { Text(stringResource(R.string.selected_count, targets.size)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        targets.forEach { dependencies.store.deleteShoppingList(it) }
                    }
                    selectedIds = emptySet()
                    isSelecting = false
                    confirmBulkDelete = false
                }) {
                    Text(stringResource(R.string.delete), color = colors.expired)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    restockTarget?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { restockTarget = null },
            title = { Text(suggestion.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeLists.forEach { list ->
                        TextButton(
                            onClick = {
                                scope.launch {
                                    dependencies.store.addProductToList(suggestion.name, list = list)
                                }
                                restockTarget = null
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
                TextButton(onClick = { restockTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShoppingListCard(
    list: ShoppingListEntity,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    isMultiSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PantryTheme.colors
    val reduceMotion = PantryTheme.reduceMotion
    val total = list.items.size
    val checked = list.items.count { it.isPurchased }
    val progress = if (total > 0) checked.toFloat() / total.toFloat() else 0f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = PantryTheme.Animation.bouncy(),
        label = "shoppingCardScale"
    )

    LabelCard(
        tint = if (isSelected || isMultiSelected) colors.accentSoft else colors.bgElevated,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isSelected || isMultiSelected) {
                    Modifier.border(2.dp, colors.primary, RoundedCornerShape(PantryTheme.Radius.large))
                } else Modifier
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isMultiSelectMode) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isMultiSelected) colors.accent else colors.bgSurface)
                            .border(
                                1.5.dp,
                                if (isMultiSelected) colors.accent else colors.border,
                                RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isMultiSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = list.name,
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (list.isPurchased) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.fresh, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "$checked / $total",
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary
                    )
                }
                if (!isMultiSelectMode) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.delete), tint = colors.textMuted, modifier = Modifier.size(18.dp))
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                }
            }

            if (total > 0) {
                PantryProgressBar(progress = progress, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateShoppingListDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PantryTheme.colors
    var name by remember { mutableStateOf("") }
    val templates = listOf(
        stringResource(R.string.weekly_shopping),
        stringResource(R.string.monthly_shopping),
        stringResource(R.string.pantry_restock),
        stringResource(R.string.grocery_list),
        stringResource(R.string.special_occasion),
        stringResource(R.string.quick_shop)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_new_shopping_list)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.list_name)) },
                    placeholder = { Text(stringResource(R.string.list_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    templates.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                .background(colors.bgSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(PantryTheme.Radius.chip))
                                .clickable { name = preset }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(preset, style = PantryTheme.Typography.caption, color = colors.textPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) }
            ) {
                Text(stringResource(R.string.save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
