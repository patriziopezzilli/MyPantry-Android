package com.patriziopezzilli.mypantry.core

import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.db.ShoppingItem
import com.patriziopezzilli.mypantry.data.db.ShoppingListEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PantrySearchTest {
    @Test
    fun searchNormalizesDiacriticsAndRanksExactPrefixFirst() {
        val fridge = CategoryEntity(id = "cat-1", name = "Frigorifero", emoji = "❄️")
        val p1 = ProductItem(
            entity = ProductEntity(id = "p1", name = "Caffè Macinato", expirationDate = 1_000L, categoryId = "cat-1"),
            category = fridge
        )
        val p2 = ProductItem(
            entity = ProductEntity(id = "p2", name = "Latte al caffè", expirationDate = 900L, categoryId = "cat-1"),
            category = fridge
        )
        val cat = CategoryWithContents(entity = fridge, subcategories = emptyList(), products = listOf(p2, p1))
        val list = ShoppingListEntity(
            id = "l1",
            name = "Spesa",
            items = listOf(ShoppingItem(id = "i1", name = "Caffè espresso"))
        )

        val res = PantrySearch.search("caffe", listOf(cat), listOf(list), SearchScope.All)
        assertFalse(res.isEmpty)
        assertEquals(listOf("Caffè Macinato", "Latte al caffè"), res.products.map { it.name })
        assertEquals(1, res.shoppingItems.size)
    }
}
