package com.patriziopezzilli.mypantry.core

import android.net.Uri

sealed class DeepLink {
    data class ShoppingList(val id: String) : DeepLink()
    data class Product(val id: String) : DeepLink()
    data object Expiring : DeepLink()
    data object Scan : DeepLink()
    data class Join(val code: String) : DeepLink()

    val analyticsName: String
        get() = when (this) {
            is ShoppingList -> "shopping_list"
            is Product -> "product"
            is Expiring -> "expiring"
            is Scan -> "scan"
            is Join -> "join"
        }

    fun urlString(source: String? = null): String {
        val base = when (this) {
            is ShoppingList -> "$SCHEME://list/$id"
            is Product -> "$SCHEME://product/$id"
            is Expiring -> "$SCHEME://expiring"
            is Scan -> "$SCHEME://scan"
            is Join -> "$SCHEME://join/$code"
        }
        return if (source != null) "$base?$SOURCE_KEY=$source" else base
    }

    companion object {
        const val SCHEME = "mypantry"
        const val SOURCE_KEY = "src"

        fun source(uri: Uri): String? = uri.getQueryParameter(SOURCE_KEY)

        fun parse(uri: Uri): DeepLink? {
            if (uri.scheme != SCHEME) return null
            val host = uri.host ?: return null
            val firstSegment = uri.pathSegments.firstOrNull()
            return when (host) {
                "list" -> firstSegment?.let { ShoppingList(it) }
                "product" -> firstSegment?.let { Product(it) }
                "expiring" -> Expiring
                "scan" -> Scan
                "join" -> firstSegment?.takeIf { it.isNotEmpty() }?.let { Join(it.uppercase()) }
                else -> null
            }
        }
    }
}
