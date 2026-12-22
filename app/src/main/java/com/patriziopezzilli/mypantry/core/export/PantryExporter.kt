package com.patriziopezzilli.mypantry.core.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.ExpirationStatus
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.data.model.SubcategoryWithProducts
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed class ExportScope {
    data object All : ExportScope()
    data class Category(val category: CategoryWithContents) : ExportScope()
    data class Subcategory(val category: CategoryWithContents, val subcategory: SubcategoryWithProducts) : ExportScope()
}

class PantryExporter(
    private val context: Context,
    private val nowMillis: Long = System.currentTimeMillis(),
    private val zone: ZoneId = ZoneId.systemDefault()
) {
    private fun statusText(status: ExpirationStatus): String = when (status) {
        ExpirationStatus.FRESH -> context.getString(R.string.status_fresh)
        ExpirationStatus.WARNING -> context.getString(R.string.status_warning)
        ExpirationStatus.CRITICAL -> context.getString(R.string.status_critical)
        ExpirationStatus.EXPIRED -> context.getString(R.string.status_expired)
    }

    fun workbook(
        scope: ExportScope,
        categories: List<CategoryWithContents>,
        shoppingLists: List<ShoppingListEntity>
    ): XLSXWorkbook = when (scope) {
        is ExportScope.All -> XLSXWorkbook(
            sheets = listOf(
                productsSheet(categories.flatMap { it.products }),
                categoriesSheet(categories),
                shoppingListsSheet(shoppingLists)
            ),
            title = context.getString(R.string.export_all_name)
        )
        is ExportScope.Category -> XLSXWorkbook(
            sheets = listOf(
                productsSheet(scope.category.products),
                categoriesSheet(listOf(scope.category))
            ),
            title = scope.category.name
        )
        is ExportScope.Subcategory -> XLSXWorkbook(
            sheets = listOf(productsSheet(scope.subcategory.products)),
            title = scope.subcategory.name
        )
    }

    fun exportToFile(
        scope: ExportScope,
        categories: List<CategoryWithContents>,
        shoppingLists: List<ShoppingListEntity>
    ): File {
        val dir = File(context.cacheDir, "Exports").apply { mkdirs() }
        val file = File(dir, fileName(scope))
        val bytes = XLSXWriter(zone, nowMillis).data(workbook(scope, categories, shoppingLists))
        file.writeBytes(bytes)
        return file
    }

    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun fileName(scope: ExportScope): String {
        val rawName = when (scope) {
            is ExportScope.All -> context.getString(R.string.export_all_name)
            is ExportScope.Category -> scope.category.name
            is ExportScope.Subcategory -> scope.subcategory.name
        }
        val safe = rawName.split(Regex("[^\\p{Alnum}]+")).filter { it.isNotEmpty() }.joinToString("-")
        val date = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "MyPantry-${safe.ifEmpty { "export" }}-$date.xlsx"
    }

    private fun productsSheet(products: List<ProductItem>): XLSXWorkbook.Sheet {
        val sorted = products.sortedWith(
            compareBy<ProductItem> { it.category?.order ?: 0 }.thenBy { it.expirationDate }
        )
        val yes = context.getString(R.string.yes)
        val no = context.getString(R.string.no)
        val rows = sorted.map { product ->
            val days = ExpirationPolicy.daysUntil(product.expirationDate, nowMillis, zone)
            listOf(
                XLSXWorkbook.Cell.Text(product.category?.name.orEmpty()),
                product.subcategory?.let { XLSXWorkbook.Cell.Text(it.name) } ?: XLSXWorkbook.Cell.Empty,
                XLSXWorkbook.Cell.Text(product.name),
                XLSXWorkbook.Cell.Date(product.expirationDate),
                XLSXWorkbook.Cell.Text(
                    if (product.isConsumed) context.getString(R.string.column_consumed)
                    else statusText(ExpirationPolicy.status(days))
                ),
                if (product.isConsumed) XLSXWorkbook.Cell.Empty else XLSXWorkbook.Cell.Number(days.toDouble()),
                product.quantity?.let { XLSXWorkbook.Cell.Text(it) } ?: XLSXWorkbook.Cell.Empty,
                product.notes?.let { XLSXWorkbook.Cell.Text(it) } ?: XLSXWorkbook.Cell.Empty,
                XLSXWorkbook.Cell.Text(if (product.isConsumed) yes else no),
                product.entity.consumedAt?.let { XLSXWorkbook.Cell.Date(it) } ?: XLSXWorkbook.Cell.Empty,
                XLSXWorkbook.Cell.Date(product.entity.createdAt),
                product.price?.let { XLSXWorkbook.Cell.Number(it) } ?: XLSXWorkbook.Cell.Empty,
                product.entity.openedAt?.let { XLSXWorkbook.Cell.Date(it) } ?: XLSXWorkbook.Cell.Empty,
                product.entity.frozenAt?.let { XLSXWorkbook.Cell.Date(it) } ?: XLSXWorkbook.Cell.Empty
            )
        }
        return XLSXWorkbook.Sheet(
            name = context.getString(R.string.sheet_products),
            columns = listOf(
                XLSXWorkbook.Column(context.getString(R.string.column_category), 18.0),
                XLSXWorkbook.Column(context.getString(R.string.column_subcategory), 18.0),
                XLSXWorkbook.Column(context.getString(R.string.column_name), 28.0),
                XLSXWorkbook.Column(context.getString(R.string.column_expiration), 14.0),
                XLSXWorkbook.Column(context.getString(R.string.column_status), 14.0),
                XLSXWorkbook.Column(context.getString(R.string.column_days_left), 12.0),
                XLSXWorkbook.Column(context.getString(R.string.column_quantity), 12.0),
                XLSXWorkbook.Column(context.getString(R.string.column_notes), 30.0),
                XLSXWorkbook.Column(context.getString(R.string.column_consumed), 12.0),
                XLSXWorkbook.Column(context.getString(R.string.column_consumed_on), 14.0),
                XLSXWorkbook.Column(context.getString(R.string.column_added), 14.0),
                XLSXWorkbook.Column(context.getString(R.string.column_price), 10.0),
                XLSXWorkbook.Column(context.getString(R.string.column_opened_on), 14.0),
                XLSXWorkbook.Column(context.getString(R.string.column_frozen_on), 14.0)
            ),
            rows = rows
        )
    }

    private fun categoriesSheet(categories: List<CategoryWithContents>): XLSXWorkbook.Sheet {
        val rows = mutableListOf<List<XLSXWorkbook.Cell>>()
        for (cat in categories) {
            rows.add(
                listOf(
                    XLSXWorkbook.Cell.Text(cat.name),
                    XLSXWorkbook.Cell.Empty,
                    XLSXWorkbook.Cell.Text(cat.emoji),
                    XLSXWorkbook.Cell.Number(cat.activeProducts.size.toDouble()),
                    XLSXWorkbook.Cell.Number(cat.expiringCount(nowMillis).toDouble())
                )
            )
            for (sub in cat.subcategories) {
                rows.add(
                    listOf(
                        XLSXWorkbook.Cell.Text(cat.name),
                        XLSXWorkbook.Cell.Text(sub.name),
                        XLSXWorkbook.Cell.Text(sub.emoji),
                        XLSXWorkbook.Cell.Number(sub.activeProducts.size.toDouble()),
                        XLSXWorkbook.Cell.Number(sub.expiringCount(nowMillis).toDouble())
                    )
                )
            }
        }
        return XLSXWorkbook.Sheet(
            name = context.getString(R.string.sheet_categories),
            columns = listOf(
                XLSXWorkbook.Column(context.getString(R.string.column_category), 20.0),
                XLSXWorkbook.Column(context.getString(R.string.column_subcategory), 20.0),
                XLSXWorkbook.Column(context.getString(R.string.column_emoji), 8.0),
                XLSXWorkbook.Column(context.getString(R.string.column_active), 16.0),
                XLSXWorkbook.Column(context.getString(R.string.column_expiring), 14.0)
            ),
            rows = rows
        )
    }

    private fun shoppingListsSheet(lists: List<ShoppingListEntity>): XLSXWorkbook.Sheet {
        val yes = context.getString(R.string.yes)
        val no = context.getString(R.string.no)
        val rows = lists.sortedByDescending { it.createdAt }.flatMap { list ->
            list.items.map { item ->
                listOf(
                    XLSXWorkbook.Cell.Text(list.name),
                    XLSXWorkbook.Cell.Text(item.name),
                    if (item.quantity.isEmpty()) XLSXWorkbook.Cell.Empty else XLSXWorkbook.Cell.Text(item.quantity),
                    XLSXWorkbook.Cell.Text(item.category),
                    XLSXWorkbook.Cell.Text(if (item.isPurchased) yes else no),
                    XLSXWorkbook.Cell.Date(list.createdAt)
                )
            }
        }
        return XLSXWorkbook.Sheet(
            name = context.getString(R.string.sheet_shopping_lists),
            columns = listOf(
                XLSXWorkbook.Column(context.getString(R.string.column_list), 22.0),
                XLSXWorkbook.Column(context.getString(R.string.column_item), 24.0),
                XLSXWorkbook.Column(context.getString(R.string.column_quantity), 12.0),
                XLSXWorkbook.Column(context.getString(R.string.column_aisle), 16.0),
                XLSXWorkbook.Column(context.getString(R.string.column_purchased), 12.0),
                XLSXWorkbook.Column(context.getString(R.string.column_created), 14.0)
            ),
            rows = rows
        )
    }

    companion object {
        fun cleanUp(context: Context) {
            try {
                File(context.cacheDir, "Exports").deleteRecursively()
            } catch (_: Exception) {
            }
        }
    }
}
