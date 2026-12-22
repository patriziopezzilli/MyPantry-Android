package com.patriziopezzilli.mypantry.ui.screens.category

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.data.db.CategoryEntity
import com.patriziopezzilli.mypantry.data.db.SubcategoryEntity
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.pressScaleClickable
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

sealed class CategoryFormMode {
    data object Add : CategoryFormMode()
    data class Edit(val category: CategoryEntity) : CategoryFormMode()
    data class AddSubcategory(val categoryId: String) : CategoryFormMode()
    data class EditSubcategory(val subcategory: SubcategoryEntity) : CategoryFormMode()

    val isAdd: Boolean
        get() = this is Add || this is AddSubcategory

    val showsSuggestions: Boolean
        get() = this is Add
}

private val AVAILABLE_EMOJIS = listOf(
    "📦", "🧊", "❄️", "🏠", "🥬", "🍎", "🥩", "🧀", "🥤", "🍪",
    "🍷", "🥫", "🍞", "🥚", "🐟", "🍝", "🌶️", "🧈", "🍯", "☕️"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryFormSheet(
    mode: CategoryFormMode,
    analytics: AnalyticsService,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String) -> Unit
) {
    val colors = PantryTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(mode) {
        mutableStateOf(
            when (mode) {
                is CategoryFormMode.Edit -> mode.category.name
                is CategoryFormMode.EditSubcategory -> mode.subcategory.name
                else -> ""
            }
        )
    }
    var emoji by remember(mode) {
        mutableStateOf(
            when (mode) {
                is CategoryFormMode.Edit -> mode.category.emoji
                is CategoryFormMode.EditSubcategory -> mode.subcategory.emoji
                else -> "📦"
            }
        )
    }
    var showEmojiPicker by remember { mutableStateOf(false) }

    val title = when (mode) {
        CategoryFormMode.Add -> stringResource(R.string.new_category)
        is CategoryFormMode.Edit -> stringResource(R.string.edit_category)
        is CategoryFormMode.AddSubcategory -> stringResource(R.string.new_subcategory)
        is CategoryFormMode.EditSubcategory -> stringResource(R.string.edit_subcategory)
    }
    val buttonTitle = when (mode) {
        CategoryFormMode.Add -> stringResource(R.string.create_category)
        is CategoryFormMode.AddSubcategory -> stringResource(R.string.create_subcategory)
        else -> stringResource(R.string.save)
    }
    val placeholder = when (mode) {
        CategoryFormMode.Add, is CategoryFormMode.Edit -> stringResource(R.string.category_name_placeholder)
        else -> stringResource(R.string.subcategory_name_placeholder)
    }

    val suggestions = listOf(
        stringResource(R.string.fridge) to "🧊",
        stringResource(R.string.freezer) to "❄️",
        stringResource(R.string.pantry_category) to "🏠",
        stringResource(R.string.fruits_vegetables) to "🥬",
        stringResource(R.string.cellar) to "🍷",
        stringResource(R.string.other) to "📦"
    )

    LaunchedEffect(Unit) {
        analytics.trackScreen(AnalyticsService.Screen.CATEGORY_FORM)
    }

    fun submit() {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        onSave(trimmed, emoji)
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PantryTheme.Spacing.lg)
                .padding(bottom = PantryTheme.Spacing.xl)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    style = PantryTheme.Typography.body,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable { onDismiss() }
                )
                Text(
                    text = title,
                    style = PantryTheme.Typography.headline,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                modifier = Modifier.pressScaleClickable {
                    showEmojiPicker = !showEmojiPicker
                    Haptics.tap()
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(colors.primarySoft)
                        .border(3.dp, colors.primary.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 36.sp)
                }
                Text(
                    text = stringResource(R.string.tap_to_change_icon),
                    style = PantryTheme.Typography.caption,
                    color = colors.textTertiary
                )
            }

            AnimatedVisibility(visible = showEmojiPicker) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PantryTheme.Radius.medium))
                        .background(colors.cardBackground)
                        .padding(PantryTheme.Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    AVAILABLE_EMOJIS.forEach { item ->
                        val selected = item == emoji
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(PantryTheme.Radius.medium))
                                .background(if (selected) colors.primarySoft else colors.secondaryBackground)
                                .clickable {
                                    emoji = item
                                    showEmojiPicker = false
                                    Haptics.select()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = item, fontSize = 24.sp)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.name),
                    style = PantryTheme.Typography.caption,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { newVal ->
                        name = newVal
                        if (mode.isAdd) {
                            val suggested = CategoryEntity.suggestedEmoji(newVal)
                            if (suggested != "📦") emoji = suggested
                        }
                    },
                    placeholder = { Text(placeholder, color = colors.textTertiary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = RoundedCornerShape(PantryTheme.Radius.medium),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.cardBackground,
                        unfocusedContainerColor = colors.cardBackground,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (mode.showsSuggestions && name.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.suggestions),
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
                    ) {
                        suggestions.forEach { (sugName, sugEmoji) ->
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                                    .clip(CircleShape)
                                    .background(colors.secondaryBackground)
                                    .clickable {
                                        name = sugName
                                        emoji = sugEmoji
                                        Haptics.select()
                                    }
                                    .padding(horizontal = PantryTheme.Spacing.sm, vertical = PantryTheme.Spacing.xs),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$sugEmoji $sugName",
                                    style = PantryTheme.Typography.subheadline,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            PastelButton(
                title = buttonTitle,
                icon = Icons.Default.Check,
                kind = PastelButtonKind.PRIMARY,
                enabled = name.trim().isNotEmpty(),
                onClick = { submit() }
            )
        }
    }
}
