package com.patriziopezzilli.mypantry.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ProductInfo(
    val name: String,
    val brand: String? = null,
    val quantity: String? = null,
    val categories: List<String> = emptyList()
)

interface ProductLookup {
    suspend fun lookup(barcode: String): ProductInfo?
}

class OpenFoodFactsService(
    private val userAgent: String = "MyPantry/1.0.0 (Android; github.com/patriziopezzilli/MyPantry)"
) : ProductLookup {
    override suspend fun lookup(barcode: String): ProductInfo? = withContext(Dispatchers.IO) {
        if (!isValidBarcode(barcode)) return@withContext null
        val url = URL("https://world.openfoodfacts.org/api/v2/product/$barcode.json?fields=$FIELDS")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val FIELDS = "product_name,product_name_it,product_name_en,generic_name,generic_name_it,brands,quantity,categories_tags"

        fun isValidBarcode(barcode: String): Boolean =
            barcode.length in 8..14 && barcode.all { it in '0'..'9' }

        fun parse(jsonText: String): ProductInfo? {
            return try {
                val root = JSONObject(jsonText)
                if (root.optInt("status", 0) != 1) return null
                val product = root.optJSONObject("product") ?: return null
                val isItalian = Locale.getDefault().language == "it"
                val preferred = if (isItalian) {
                    listOf("product_name_it", "product_name", "product_name_en", "generic_name_it", "generic_name")
                } else {
                    listOf("product_name_en", "product_name", "product_name_it", "generic_name", "generic_name_it")
                }
                val name = preferred.firstNotNullOfOrNull { key ->
                    product.optString(key, "").trim().takeIf { it.isNotEmpty() }
                } ?: return null

                val brand = product.optString("brands", "").trim().takeIf { it.isNotEmpty() }
                val quantity = product.optString("quantity", "").trim().takeIf { it.isNotEmpty() }
                val catsArr = product.optJSONArray("categories_tags")
                val categories = buildList {
                    if (catsArr != null) {
                        for (i in 0 until catsArr.length()) {
                            catsArr.optString(i, "").takeIf { it.isNotEmpty() }?.let { add(it) }
                        }
                    }
                }
                ProductInfo(name = name, brand = brand, quantity = quantity, categories = categories)
            } catch (_: Exception) {
                null
            }
        }
    }
}
