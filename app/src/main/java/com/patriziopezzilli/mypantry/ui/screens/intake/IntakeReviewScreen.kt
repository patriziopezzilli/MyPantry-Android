package com.patriziopezzilli.mypantry.ui.screens.intake

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.intake.IntakeItem
import com.patriziopezzilli.mypantry.core.intake.ShelfLifeEstimate
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.ui.components.ExpirationBadge
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.screens.product.formatAbbrevDate
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntakeReviewScreen(
    title: String,
    items: List<IntakeItem>,
    categories: List<CategoryWithContents>,
    currencyCode: String,
    onItemsChange: (List<IntakeItem>) -> Unit,
    onConfirm: (List<IntakeItem>) -> Unit,
    onCancel: () -> Unit,
    emptyMessage: String = stringResource(R.string.nothing_found_receipt),
    onRetry: (() -> Unit)? = null
) {
    val colors = PantryTheme.colors
    val view = LocalView.current
    val includedCount = items.count { it.isIncluded && it.name.isNotBlank() && it.categoryId != null }
    var datePickerIndex by remember { mutableStateOf<Int?>(null) }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Column {
                            Text(
                                text = title,
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary
                            )
                            if (items.isNotEmpty()) {
                                Text(
                                    text = "$includedCount / ${items.size}",
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = colors.textPrimary)
                        }
                    },
                    actions = {
                        if (items.isNotEmpty()) {
                            val allIncluded = items.all { it.isIncluded }
                            TextButton(onClick = {
                                Haptics.perform(view, Haptics.SELECT)
                                val target = !allIncluded
                                onItemsChange(items.map { it.copy(isIncluded = target) })
                            }) {
                                Text(
                                    text = stringResource(if (allIncluded) R.string.select_none else R.string.select_all),
                                    color = colors.accent
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (items.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.bgPrimary.copy(alpha = 0.96f))
                            .navigationBarsPadding()
                            .padding(horizontal = PantryTheme.Spacing.md, vertical = PantryTheme.Spacing.sm)
                    ) {
                        PastelButton(
                            title = stringResource(R.string.add_products_count, includedCount),
                            kind = PastelButtonKind.PRIMARY,
                            enabled = includedCount > 0,
                            onClick = {
                                Haptics.perform(view, Haptics.SUCCESS)
                                onConfirm(items)
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (items.isEmpty() || categories.isEmpty()) {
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
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            Text(
                                text = if (categories.isEmpty()) stringResource(R.string.empty_pantry_subtitle) else emptyMessage,
                                style = PantryTheme.Typography.body,
                                color = colors.textSecondary
                            )
                            if (categories.isNotEmpty() && onRetry != null) {
                                PastelButton(
                                    title = stringResource(R.string.retry),
                                    kind = PastelButtonKind.PRIMARY,
                                    onClick = onRetry
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = PantryTheme.Spacing.md,
                        end = PantryTheme.Spacing.md,
                        top = PantryTheme.Spacing.xs,
                        bottom = PantryTheme.Spacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                        IntakeItemRow(
                            item = item,
                            categories = categories,
                            currencyCode = currencyCode,
                            onUpdate = { updated ->
                                val mutable = items.toMutableList()
                                mutable[index] = updated
                                onItemsChange(mutable)
                            },
                            onPickDate = { datePickerIndex = index }
                        )
                    }
                }
            }
        }
    }

    val activeDateIndex = datePickerIndex
    if (activeDateIndex != null && activeDateIndex in items.indices) {
        val current = items[activeDateIndex]
        val dateState = rememberDatePickerState(initialSelectedDateMillis = current.expirationDate)
        DatePickerDialog(
            onDismissRequest = { datePickerIndex = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dateState.selectedDateMillis ?: current.expirationDate
                    val mutable = items.toMutableList()
                    mutable[activeDateIndex] = current.copy(expirationDate = ExpirationPolicy.startOfDayMillis(millis))
                    onItemsChange(mutable)
                    datePickerIndex = null
                }) {
                    Text(stringResource(R.string.done), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerIndex = null }) {
                    Text(stringResource(R.string.cancel), color = colors.textSecondary)
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun IntakeItemRow(
    item: IntakeItem,
    categories: List<CategoryWithContents>,
    currencyCode: String,
    onUpdate: (IntakeItem) -> Unit,
    onPickDate: () -> Unit
) {
    val colors = PantryTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    val selectedCategory = categories.firstOrNull { it.id == item.categoryId }
    val selectedSub = selectedCategory?.subcategory(item.subcategoryId)
    var showPlacementMenu by remember { mutableStateOf(false) }
    var priceText by remember(item.id, item.price) {
        mutableStateOf(
            item.price?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        )
    }

    LabelCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isIncluded) 1f else 0.55f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (item.isIncluded) colors.accent else colors.bgSurface)
                        .border(1.5.dp, if (item.isIncluded) colors.accent else colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            Haptics.perform(view, Haptics.SELECT)
                            onUpdate(item.copy(isIncluded = !item.isIncluded))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (item.isIncluded) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                BasicTextField(
                    value = item.name,
                    onValueChange = { onUpdate(item.copy(name = it)) },
                    singleLine = true,
                    textStyle = PantryTheme.Typography.bodySemibold.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.weight(1f)
                )

                // Optional price chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                        .background(colors.bgSurface)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = Money.symbol(currencyCode),
                        style = PantryTheme.Typography.caption,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.width(3.dp))
                    BasicTextField(
                        value = priceText,
                        onValueChange = { raw ->
                            priceText = raw
                            onUpdate(item.copy(price = Money.parse(raw)))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = PantryTheme.Typography.caption.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.width(44.dp),
                        decorationBox = { inner ->
                            if (priceText.isEmpty()) {
                                Text(stringResource(R.string.price_placeholder), style = PantryTheme.Typography.caption, color = colors.textMuted)
                            }
                            inner()
                        }
                    )
                }
            }

            if (!item.quantity.isNullOrBlank()) {
                Text(
                    text = item.quantity,
                    style = PantryTheme.Typography.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 32.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp)
            ) {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                            .background(colors.bgSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(PantryTheme.Radius.chip))
                            .clickable { showPlacementMenu = true }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = buildString {
                                append(selectedCategory?.entity?.emoji ?: "📦")
                                append(" ")
                                append(selectedCategory?.entity?.name ?: stringResource(R.string.suggested))
                                if (selectedSub != null) {
                                    append(" · ")
                                    append(selectedSub.entity.name)
                                }
                            },
                            style = PantryTheme.Typography.caption,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showPlacementMenu,
                        onDismissRequest = { showPlacementMenu = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.entity.emoji} ${cat.entity.name}") },
                                onClick = {
                                    showPlacementMenu = false
                                    Haptics.perform(view, Haptics.SELECT)
                                    onUpdate(
                                        item.copy(
                                            categoryId = cat.id,
                                            subcategoryId = null,
                                            placementChanged = true
                                        )
                                    )
                                }
                            )
                            cat.subcategories.forEach { sub ->
                                DropdownMenuItem(
                                    text = { Text("   ${sub.entity.emoji} ${sub.entity.name}") },
                                    onClick = {
                                        showPlacementMenu = false
                                        Haptics.perform(view, Haptics.SELECT)
                                        onUpdate(
                                            item.copy(
                                                categoryId = cat.id,
                                                subcategoryId = sub.id,
                                                placementChanged = true
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                        .clickable(onClick = onPickDate)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = formatAbbrevDate(item.expirationDate),
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary
                    )
                }

                ExpirationBadge(expirationMillis = item.expirationDate)
            }

            Text(
                text = item.estimate.explanation(context),
                style = PantryTheme.Typography.caption.copy(fontStyle = FontStyle.Italic),
                color = colors.textMuted,
                modifier = Modifier.padding(start = 32.dp)
            )
        }
    }
}
