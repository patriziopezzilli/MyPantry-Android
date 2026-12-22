package com.patriziopezzilli.mypantry.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.SearchResults
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.ui.components.EmptyStateView
import com.patriziopezzilli.mypantry.ui.components.ExpirationBadge
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.LabelHeading
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@Composable
fun SearchResultsView(
    query: String,
    results: SearchResults,
    onOpenProduct: (ProductItem) -> Unit,
    onOpenCategory: (String, String?) -> Unit,
    onOpenShoppingList: (ShoppingListEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors

    if (results.isEmpty) {
        EmptyStateView(
            icon = Icons.Default.Search,
            title = stringResource(R.string.filter_empty_title),
            subtitle = stringResource(R.string.search_no_results, query),
            modifier = modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PantryTheme.Spacing.md,
            end = PantryTheme.Spacing.md,
            top = PantryTheme.Spacing.sm,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
    ) {
        if (results.products.isNotEmpty()) {
            item { LabelHeading(stringResource(R.string.search_section_products)) }
            items(results.products, key = { "prod-${it.id}" }) { product ->
                SearchProductRow(product = product, onClick = { onOpenProduct(product) })
            }
        }

        if (results.categories.isNotEmpty() || results.subcategories.isNotEmpty()) {
            item { LabelHeading(stringResource(R.string.search_section_categories)) }
            items(results.categories, key = { "cat-${it.id}" }) { cat ->
                LabelCard(
                    stitched = false,
                    contentPadding = PantryTheme.Spacing.md,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategory(cat.id, null) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                    ) {
                        Text(text = cat.emoji, fontSize = 20.sp)
                        Text(text = cat.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                    }
                }
            }
            items(results.subcategories, key = { "sub-${it.subcategory.id}" }) { match ->
                LabelCard(
                    stitched = false,
                    contentPadding = PantryTheme.Spacing.md,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategory(match.category.id, match.subcategory.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                    ) {
                        Text(text = match.subcategory.emoji, fontSize = 20.sp)
                        Column {
                            Text(text = match.subcategory.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                            Text(text = match.category.name, style = PantryTheme.Typography.caption, color = colors.textSecondary)
                        }
                    }
                }
            }
        }

        if (results.shoppingItems.isNotEmpty()) {
            item { LabelHeading(stringResource(R.string.search_section_shopping)) }
            items(results.shoppingItems, key = { "shop-${it.list.id}-${it.item.id}" }) { match ->
                LabelCard(
                    stitched = false,
                    contentPadding = PantryTheme.Spacing.md,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenShoppingList(match.list) }
                ) {
                    Column {
                        Text(
                            text = match.item.name,
                            style = PantryTheme.Typography.body.copy(
                                textDecoration = if (match.item.isPurchased) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = colors.textPrimary
                        )
                        Text(text = match.list.name, style = PantryTheme.Typography.caption, color = colors.textSecondary)
                    }
                }
            }
        }

        if (results.consumedProducts.isNotEmpty()) {
            item { LabelHeading(stringResource(R.string.search_section_consumed)) }
            items(results.consumedProducts, key = { "cons-${it.id}" }) { product ->
                SearchProductRow(product = product, onClick = { onOpenProduct(product) })
            }
        }
    }
}

@Composable
private fun SearchProductRow(
    product: ProductItem,
    onClick: () -> Unit
) {
    val colors = PantryTheme.colors
    val location = buildString {
        val cat = product.category ?: return@buildString
        append("${cat.emoji} ${cat.name}")
        product.subcategory?.let { append(" › ${it.name}") }
    }

    LabelCard(
        stitched = false,
        contentPadding = PantryTheme.Spacing.md,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = product.name, style = PantryTheme.Typography.body, color = colors.textPrimary)
                if (location.isNotEmpty()) {
                    Text(text = location, style = PantryTheme.Typography.caption, color = colors.textSecondary)
                }
            }
            Spacer(modifier = Modifier.padding(PantryTheme.Spacing.xs))
            if (!product.isConsumed) {
                ExpirationBadge(
                    status = product.expirationStatus(),
                    daysRemaining = product.daysUntilExpiration()
                )
            }
        }
    }
}
