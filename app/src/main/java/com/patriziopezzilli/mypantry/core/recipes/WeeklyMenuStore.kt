package com.patriziopezzilli.mypantry.core.recipes

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface WeeklyMenuStoring {
    fun load(): WeeklyMenu?
    fun save(menu: WeeklyMenu)
    fun clear()
}

class FileWeeklyMenuStore(private val file: File) : WeeklyMenuStoring {
    private val json = Json { ignoreUnknownKeys = true }

    constructor(context: Context) : this(File(context.filesDir, "weekly-menu.json"))

    override fun load(): WeeklyMenu? {
        if (!file.exists()) return null
        return try {
            json.decodeFromString<WeeklyMenu>(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    override fun save(menu: WeeklyMenu) {
        try {
            file.writeText(json.encodeToString(menu))
        } catch (_: Exception) {
        }
    }

    override fun clear() {
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }
}
