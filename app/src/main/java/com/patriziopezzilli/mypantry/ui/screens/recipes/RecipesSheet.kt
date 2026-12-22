package com.patriziopezzilli.mypantry.ui.screens.recipes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.recipes.RecipeIdea
import com.patriziopezzilli.mypantry.core.recipes.RecipeIngredient
import com.patriziopezzilli.mypantry.core.recipes.RecipesModel
import com.patriziopezzilli.mypantry.ui.components.ActionToast
import com.patriziopezzilli.mypantry.ui.components.ActionToastOverlay
import com.patriziopezzilli.mypantry.ui.components.InfoTag
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesSheet(
    dependencies: AppDependencies,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()

    val categories by dependencies.store.categoriesFlow.collectAsState()
    val allProducts = remember(categories) { categories.flatMap { cat -> cat.allProducts.map { it.entity } } }
    val model = remember {
        RecipesModel(
            service = dependencies.recipes,
            store = dependencies.store,
            analytics = dependencies.analytics,
            allProducts = allProducts,
            now = dependencies.clock.now()
        )
    }
    val state by model.state.collectAsState()
    var toast by remember { mutableStateOf<ActionToast?>(null) }
    var confirmCookIdea by remember { mutableStateOf<RecipeIdea?>(null) }

    LaunchedEffect(Unit) {
        model.load()
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        title = {
                            Text(
                                text = stringResource(R.string.recipes_title),
                                style = PantryTheme.Typography.sectionHeading,
                                color = colors.textPrimary
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.done), tint = colors.textPrimary)
                            }
                        }
                    )
                }
            ) { innerPadding ->
                when (val s = state) {
                    RecipesModel.State.Idle, RecipesModel.State.Loading -> {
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
                                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(34.dp))
                                    Text(
                                        text = stringResource(R.string.recipes_thinking),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    RecipesModel.State.Failed -> {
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
                                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = colors.accent, modifier = Modifier.size(40.dp))
                                    Text(
                                        text = stringResource(R.string.recipes_failed_title),
                                        style = PantryTheme.Typography.sectionHeading,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.recipes_failed_subtitle),
                                        style = PantryTheme.Typography.body,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.retry),
                                        kind = PastelButtonKind.PRIMARY,
                                        onClick = { scope.launch { model.load() } }
                                    )
                                }
                            }
                        }
                    }

                    is RecipesModel.State.Loaded -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentPadding = PaddingValues(PantryTheme.Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                        ) {
                            if (model.ingredients.isNotEmpty()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
                                        Text(
                                            text = stringResource(R.string.recipes_from_pantry),
                                            style = PantryTheme.Typography.labelCaps,
                                            color = colors.textMuted
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            model.ingredients.take(10).forEach { ing ->
                                                IngredientUrgencyChip(ingredient = ing)
                                            }
                                        }
                                    }
                                }
                            }

                            items(s.ideas, key = { it.id }) { idea ->
                                val used = remember(idea, categories) { model.usedProducts(idea) }
                                RecipeIdeaCard(
                                    idea = idea,
                                    usedIngredients = idea.usedIngredients(model.ingredients),
                                    hasCookable = used.isNotEmpty(),
                                    onAddMissing = {
                                        scope.launch {
                                            val listName = model.addMissing(idea)
                                            if (listName != null) {
                                                Haptics.perform(view, Haptics.SUCCESS)
                                                toast = ActionToast(
                                                    message = context.getString(R.string.recipes_added_to_list, listName)
                                                )
                                            }
                                        }
                                    },
                                    onCook = {
                                        if (used.size == 1) {
                                            scope.launch {
                                                val count = model.cook(idea)
                                                Haptics.perform(view, Haptics.STAMP)
                                                toast = ActionToast(
                                                    message = if (count == 1) {
                                                        context.getString(R.string.recipes_cooked_one)
                                                    } else {
                                                        context.getString(R.string.recipes_cooked, count)
                                                    }
                                                )
                                            }
                                        } else {
                                            confirmCookIdea = idea
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            ActionToastOverlay(
                toast = toast,
                onDismiss = { toast = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }

    val ideaToConfirm = confirmCookIdea
    if (ideaToConfirm != null) {
        val remaining = model.usedProducts(ideaToConfirm)
        AlertDialog(
            onDismissRequest = { confirmCookIdea = null },
            title = { Text(stringResource(R.string.recipes_cook_title)) },
            text = {
                Text(remaining.joinToString(", ") { it.name })
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmCookIdea = null
                    scope.launch {
                        val count = model.cook(ideaToConfirm)
                        Haptics.perform(view, Haptics.STAMP)
                        toast = ActionToast(
                            message = if (count == 1) {
                                context.getString(R.string.recipes_cooked_one)
                            } else {
                                context.getString(R.string.recipes_cooked, count)
                            }
                        )
                    }
                }) {
                    Text(stringResource(R.string.recipes_cook_confirm), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCookIdea = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun IngredientUrgencyChip(ingredient: RecipeIngredient) {
    val colors = PantryTheme.colors
    val tint = when {
        ingredient.daysLeft <= 1 -> colors.expired
        ingredient.daysLeft <= 3 -> colors.expiring
        else -> colors.fresh
    }
    val dayLabel = when (ingredient.daysLeft) {
        0 -> stringResource(R.string.recipes_days_today)
        1 -> stringResource(R.string.recipes_days_tomorrow)
        else -> stringResource(R.string.recipes_days_short, ingredient.daysLeft)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(PantryTheme.Radius.chip))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(PantryTheme.Radius.chip))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = ingredient.name, style = PantryTheme.Typography.caption, color = colors.textPrimary)
        Text(text = "· $dayLabel", style = PantryTheme.Typography.caption, color = tint, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeIdeaCard(
    idea: RecipeIdea,
    usedIngredients: List<RecipeIngredient>,
    hasCookable: Boolean,
    onAddMissing: () -> Unit,
    onCook: () -> Unit
) {
    val colors = PantryTheme.colors
    var expandedSteps by remember { mutableStateOf(false) }

    LabelCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.animateContentSize(PantryTheme.Animation.smooth()),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = idea.title,
                    style = PantryTheme.Typography.sectionHeading,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                InfoTag(
                    text = stringResource(R.string.recipes_minutes, idea.minutes),
                    icon = Icons.Rounded.Schedule
                )
            }

            if (usedIngredients.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    usedIngredients.forEach { ing ->
                        IngredientUrgencyChip(ing)
                    }
                }
            }

            if (idea.missing.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.recipes_missing, idea.missing.joinToString(", ")),
                    style = PantryTheme.Typography.caption,
                    color = colors.textSecondary
                )
            }

            if (idea.steps.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                        .clickable { expandedSteps = !expandedSteps }
                        .padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (expandedSteps) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.recipes_steps),
                        style = PantryTheme.Typography.bodySemibold,
                        color = colors.accent
                    )
                }

                AnimatedVisibility(visible = expandedSteps) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        idea.steps.forEachIndexed { idx, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.accent
                                )
                                Text(
                                    text = step,
                                    style = PantryTheme.Typography.body,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                if (idea.missing.isNotEmpty()) {
                    PastelButton(
                        title = stringResource(R.string.recipes_add_missing),
                        kind = PastelButtonKind.SECONDARY,
                        icon = Icons.Rounded.ShoppingCart,
                        modifier = Modifier.weight(1f),
                        onClick = onAddMissing
                    )
                }
                if (hasCookable) {
                    PastelButton(
                        title = stringResource(R.string.recipes_cook),
                        kind = PastelButtonKind.PRIMARY,
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f),
                        onClick = onCook
                    )
                }
            }
        }
    }
}
