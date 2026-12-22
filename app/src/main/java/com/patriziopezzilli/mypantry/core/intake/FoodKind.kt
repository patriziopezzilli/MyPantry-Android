package com.patriziopezzilli.mypantry.core.intake

import com.patriziopezzilli.mypantry.R

enum class FoodKind(val defaultShelfDays: Int, val labelRes: Int) {
    DAIRY(10, R.string.kind_dairy),
    EGGS(28, R.string.kind_eggs),
    MEAT(3, R.string.kind_meat),
    FISH(2, R.string.kind_fish),
    DELI(7, R.string.kind_deli),
    VEGETABLES(6, R.string.kind_vegetables),
    FRUIT(7, R.string.kind_fruit),
    BAKERY(3, R.string.kind_bakery),
    DRY_GOODS(365, R.string.kind_dry_goods),
    CANNED(730, R.string.kind_canned),
    FROZEN(180, R.string.kind_frozen),
    DRINKS(270, R.string.kind_drinks),
    SWEETS(180, R.string.kind_sweets),
    NON_FOOD(730, R.string.kind_non_food);

    val isChilled: Boolean
        get() = this in listOf(DAIRY, EGGS, MEAT, FISH, DELI)
}

data class FoodMatch(
    val kind: FoodKind,
    val shelfDays: Int
)
