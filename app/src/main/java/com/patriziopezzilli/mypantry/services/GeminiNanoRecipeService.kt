package com.patriziopezzilli.mypantry.services

import android.content.Context
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.recipes.MenuSuggesting
import com.patriziopezzilli.mypantry.core.recipes.PlannedDinner
import com.patriziopezzilli.mypantry.core.recipes.RecipeError
import com.patriziopezzilli.mypantry.core.recipes.RecipeIdea
import com.patriziopezzilli.mypantry.core.recipes.RecipeIngredient
import com.patriziopezzilli.mypantry.core.recipes.RecipeSuggesting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * On-device recipe & weekly dinner generator powered by Google Gemini Nano (ML Kit GenAI Prompt / AICore).
 * If the device does not support Gemini Nano (`FeatureStatus.UNAVAILABLE`), the feature stays hidden.
 * Product names never leave the device.
 */
class GeminiNanoRecipeService(
    private val context: Context
) : RecipeSuggesting, MenuSuggesting {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _availabilityFlow = MutableStateFlow(false)
    val availabilityFlow: StateFlow<Boolean> = _availabilityFlow.asStateFlow()

    override val isAvailable: Boolean
        get() = _availabilityFlow.value

    @Volatile
    private var model: GenerativeModel? = null
    @Volatile
    private var downloadStarted = false

    private fun client(): GenerativeModel? {
        model?.let { return it }
        return try {
            Generation.getClient().also { model = it }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun refreshAvailability() {
        val genModel = client() ?: run {
            _availabilityFlow.value = false
            return
        }
        try {
            when (genModel.checkStatus()) {
                FeatureStatus.AVAILABLE -> {
                    _availabilityFlow.value = true
                }
                FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> {
                    _availabilityFlow.value = false
                    if (!downloadStarted) {
                        downloadStarted = true
                        scope.launch {
                            try {
                                genModel.download().collect { status ->
                                    if (status is DownloadStatus.DownloadCompleted) {
                                        _availabilityFlow.value = true
                                    }
                                }
                            } catch (_: Exception) {
                                downloadStarted = false
                            }
                        }
                    }
                }
                else -> {
                    _availabilityFlow.value = false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _availabilityFlow.value = false
        }
    }

    override suspend fun suggest(from: List<RecipeIngredient>): List<RecipeIdea> {
        if (!isAvailable) throw RecipeError.Unavailable
        if (from.isEmpty()) throw RecipeError.NoIngredients
        val raw = runPrompt(buildRecipesPrompt(from))
        val parsed = parseRecipesResponse(raw)
        if (parsed.isEmpty()) throw RecipeError.Failed("empty")
        return parsed
    }

    override suspend fun dinner(using: List<RecipeIngredient>, avoiding: List<String>): PlannedDinner {
        if (!isAvailable) throw RecipeError.Unavailable
        val raw = runPrompt(buildDinnerPrompt(using, avoiding))
        return parseDinnerResponse(raw) ?: throw RecipeError.Failed("parse")
    }

    override suspend fun steps(title: String, uses: List<String>): List<String> {
        if (!isAvailable) throw RecipeError.Unavailable
        val raw = runPrompt(buildStepsPrompt(title, uses))
        val parsed = parseStepsResponse(raw)
        if (parsed.isEmpty()) throw RecipeError.Failed("empty")
        return parsed
    }

    private suspend fun runPrompt(prompt: String): String {
        val genModel = client() ?: throw RecipeError.Unavailable
        try {
            if (genModel.checkStatus() != FeatureStatus.AVAILABLE) {
                _availabilityFlow.value = false
                throw RecipeError.Unavailable
            }
            val request = generateContentRequest(TextPart(prompt)) {
                temperature = 0.25f
                topK = 24
            }
            val response = genModel.generateContent(request)
            return response.candidates.firstOrNull()?.text
                ?: throw RecipeError.Failed("empty")
        } catch (e: RecipeError) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw RecipeError.Failed(e.javaClass.simpleName)
        }
    }

    private fun buildRecipesPrompt(ingredients: List<RecipeIngredient>): String {
        val instructions = context.getString(R.string.recipes_instructions)
        val header = context.getString(R.string.recipes_prompt)
        val lines = ingredients.joinToString("\n") { "- ${describeIngredient(it)}" }
        return """
            $instructions
            Suggest up to 3 recipes. Output ONLY valid JSON matching this schema without markdown fences:
            {"recipes":[{"title":"...","minutes":15,"uses":["exact ingredient name from list"],"missing":["0-2 common pantry extras"],"steps":["Step 1","Step 2","Step 3"]}]}

            $header
            $lines
        """.trimIndent()
    }

    private fun buildDinnerPrompt(using: List<RecipeIngredient>, avoiding: List<String>): String {
        val instructions = context.getString(R.string.menu_instructions)
        val body = if (using.isEmpty()) {
            context.getString(R.string.menu_prompt_empty)
        } else {
            val header = context.getString(R.string.menu_prompt)
            val lines = using.joinToString("\n") { "- ${describeIngredient(it)}" }
            "$header\n$lines"
        }
        val avoidLine = if (avoiding.isNotEmpty()) {
            "\n" + context.getString(R.string.menu_prompt_avoid, avoiding.joinToString(", "))
        } else ""

        return """
            $instructions
            Output ONLY valid JSON matching this schema without markdown fences:
            {"title":"...","minutes":20,"uses":["exact ingredient name from list"],"missing":["0-2 extras"]}

            $body$avoidLine
        """.trimIndent()
    }

    private fun buildStepsPrompt(title: String, uses: List<String>): String {
        val instructions = context.getString(R.string.menu_instructions)
        val prompt = context.getString(R.string.menu_steps_prompt, title, uses.joinToString(", "))
        return """
            $instructions
            Output ONLY valid JSON matching this schema without markdown fences:
            {"steps":["Step 1","Step 2","Step 3"]}

            $prompt
        """.trimIndent()
    }

    private fun describeIngredient(ing: RecipeIngredient): String {
        val parts = mutableListOf<String>()
        when (ing.daysLeft) {
            0 -> parts.add(context.getString(R.string.recipes_prompt_today))
            1 -> parts.add(context.getString(R.string.recipes_prompt_tomorrow))
            else -> parts.add(context.getString(R.string.recipes_prompt_days, ing.daysLeft))
        }
        if (ing.isOpened) parts.add(context.getString(R.string.recipes_prompt_opened))
        return "${ing.name} (${parts.joinToString(", ")})"
    }

    fun close() {
        try {
            model?.close()
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class JsonRecipesEnvelope(val recipes: List<JsonRecipe> = emptyList())

    @Serializable
    private data class JsonRecipe(
        val title: String = "",
        val minutes: Int = 20,
        val uses: List<String> = emptyList(),
        val missing: List<String> = emptyList(),
        val steps: List<String> = emptyList()
    )

    @Serializable
    private data class JsonDinner(
        val title: String = "",
        val minutes: Int = 20,
        val uses: List<String> = emptyList(),
        val missing: List<String> = emptyList()
    )

    @Serializable
    private data class JsonStepsEnvelope(val steps: List<String> = emptyList())

    companion object {
        private val lenientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        internal fun extractJsonObject(raw: String): String {
            val cleaned = raw
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        }

        fun parseRecipesResponse(raw: String): List<RecipeIdea> {
            return try {
                val jsonText = extractJsonObject(raw)
                val envelope = lenientJson.decodeFromString<JsonRecipesEnvelope>(jsonText)
                envelope.recipes
                    .filter { it.title.isNotBlank() }
                    .map {
                        RecipeIdea(
                            title = it.title.trim(),
                            minutes = it.minutes.coerceIn(5, 180),
                            uses = it.uses.map { u -> u.trim() }.filter { u -> u.isNotEmpty() },
                            missing = it.missing.map { m -> m.trim() }.filter { m -> m.isNotEmpty() },
                            steps = it.steps.map { s -> s.trim() }.filter { s -> s.isNotEmpty() }
                        )
                    }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseDinnerResponse(raw: String): PlannedDinner? {
            return try {
                val jsonText = extractJsonObject(raw)
                val dinner = lenientJson.decodeFromString<JsonDinner>(jsonText)
                if (dinner.title.isBlank()) return null
                PlannedDinner(
                    title = dinner.title.trim(),
                    minutes = dinner.minutes.coerceIn(5, 180),
                    uses = dinner.uses.map { it.trim() }.filter { it.isNotEmpty() },
                    missing = dinner.missing.map { it.trim() }.filter { it.isNotEmpty() }
                )
            } catch (_: Exception) {
                null
            }
        }

        fun parseStepsResponse(raw: String): List<String> {
            try {
                val jsonText = extractJsonObject(raw)
                val env = lenientJson.decodeFromString<JsonStepsEnvelope>(jsonText)
                val cleaned = env.steps.map { it.trim() }.filter { it.isNotEmpty() }
                if (cleaned.isNotEmpty()) return cleaned
            } catch (_: Exception) {
            }
            // Fallback for numbered lines if model replies with plain list
            return raw.lines()
                .map { it.trim().replace(Regex("^\\d+[.)]\\s*|^[-*]\\s*"), "").trim() }
                .filter { it.isNotEmpty() && !it.startsWith("{") && !it.startsWith("}") }
        }
    }
}
