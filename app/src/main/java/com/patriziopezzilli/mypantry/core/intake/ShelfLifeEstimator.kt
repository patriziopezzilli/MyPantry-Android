package com.patriziopezzilli.mypantry.core.intake

import android.content.Context
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.ExpirationPolicy

data class ShelfLifeEstimate(
    val days: Int,
    val source: Source
) {
    sealed class Source {
        data object Habit : Source()
        data class ProductDatabase(val kind: FoodKind) : Source()
        data class ProductFamily(val kind: FoodKind) : Source()
        data object Fallback : Source()
    }

    val kind: FoodKind?
        get() = when (source) {
            is Source.ProductDatabase -> source.kind
            is Source.ProductFamily -> source.kind
            Source.Habit, Source.Fallback -> null
        }

    fun dateMillis(fromMillis: Long): Long =
        ExpirationPolicy.addDays(ExpirationPolicy.startOfDayMillis(fromMillis), days)

    fun explanation(context: Context): String {
        val duration = durationText(context, days)
        return when (source) {
            Source.Habit -> context.getString(R.string.estimate_habit, duration)
            is Source.ProductDatabase -> context.getString(R.string.estimate_kind, duration, context.getString(source.kind.labelRes))
            is Source.ProductFamily -> context.getString(R.string.estimate_kind, duration, context.getString(source.kind.labelRes))
            Source.Fallback -> context.getString(R.string.estimate_fallback, duration)
        }
    }

    companion object {
        fun durationText(context: Context, days: Int): String = when {
            days < 1 -> context.getString(R.string.badge_today)
            days == 1 -> context.getString(R.string.badge_tomorrow)
            days == 7 -> context.getString(R.string.one_week)
            days == 14 -> context.getString(R.string.two_weeks)
            days in 28 until 60 -> context.getString(R.string.one_month)
            days in 60 until 360 -> context.getString(R.string.duration_months, days / 30)
            days in 360 until 730 -> context.getString(R.string.one_year)
            days >= 730 -> context.getString(R.string.duration_years, days / 365)
            else -> context.getString(R.string.days_count, days)
        }
    }
}

object ShelfLifeEstimator {
    const val FALLBACK_DAYS = 7

    fun estimate(name: String, habitDays: Int = 0, categoryTags: List<String> = emptyList()): ShelfLifeEstimate {
        if (habitDays > 0) return ShelfLifeEstimate(habitDays, ShelfLifeEstimate.Source.Habit)
        val family = ProductClassifier.match(name)
        val dbKind = ProductClassifier.kindFromCategoryTags(categoryTags)
        if (dbKind != null) {
            val days = if (family?.kind == dbKind) family.shelfDays else dbKind.defaultShelfDays
            return ShelfLifeEstimate(days, ShelfLifeEstimate.Source.ProductDatabase(dbKind))
        }
        if (family != null) {
            return ShelfLifeEstimate(family.shelfDays, ShelfLifeEstimate.Source.ProductFamily(family.kind))
        }
        return ShelfLifeEstimate(FALLBACK_DAYS, ShelfLifeEstimate.Source.Fallback)
    }
}
