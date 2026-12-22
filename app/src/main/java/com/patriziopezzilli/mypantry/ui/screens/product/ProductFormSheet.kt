package com.patriziopezzilli.mypantry.ui.screens.product

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.intake.FreezerShelfLife
import com.patriziopezzilli.mypantry.core.intake.OpenedShelfLife
import com.patriziopezzilli.mypantry.core.intake.ProductDraft
import com.patriziopezzilli.mypantry.core.intake.ShelfLifeEstimate
import com.patriziopezzilli.mypantry.core.intake.ShelfLifeEstimator
import com.patriziopezzilli.mypantry.data.db.ProductEntity
import com.patriziopezzilli.mypantry.data.model.CategoryWithContents
import com.patriziopezzilli.mypantry.data.model.ProductItem
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.ProductSource
import com.patriziopezzilli.mypantry.ui.components.InfoTag
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.screens.intake.LabelDateScannerScreen
import com.patriziopezzilli.mypantry.ui.screens.scanner.BarcodeScannerScreen
import com.patriziopezzilli.mypantry.ui.screens.scanner.ScanResult
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

sealed class ProductFormMode {
    data class Add(val category: CategoryWithContents, val preselectedSubcategoryId: String? = null) : ProductFormMode()
    data class Edit(val product: ProductItem, val category: CategoryWithContents) : ProductFormMode()
}

private val REMINDER_OPTIONS = listOf(0, 1, 3, 7)
private val QUICK_DAYS = listOf(3, 7, 14, 30)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormSheet(
    mode: ProductFormMode,
    dependencies: AppDependencies,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialProduct = (mode as? ProductFormMode.Edit)?.product
    val category = when (mode) {
        is ProductFormMode.Add -> mode.category
        is ProductFormMode.Edit -> mode.category
    }

    var name by remember(mode) { mutableStateOf(initialProduct?.name ?: "") }
    var expirationMillis by remember(mode) {
        mutableLongStateOf(
            initialProduct?.expirationDate ?: ExpirationPolicy.addDays(ExpirationPolicy.startOfDayMillis(System.currentTimeMillis()), 7)
        )
    }
    var quantity by remember(mode) { mutableStateOf(initialProduct?.quantity ?: "") }
    var priceText by remember(mode) { mutableStateOf(Money.editable(initialProduct?.price)) }
    var notes by remember(mode) { mutableStateOf(initialProduct?.notes ?: "") }
    var reminderDays by remember(mode) {
        mutableStateOf(
            if (initialProduct != null) initialProduct.enabledReminderDays.toSet()
            else dependencies.notificationSettings.defaultReminderDays.toSet()
        )
    }
    var subcategoryId by remember(mode) {
        mutableStateOf(
            when (mode) {
                is ProductFormMode.Add -> mode.preselectedSubcategoryId
                is ProductFormMode.Edit -> initialProduct?.entity?.subcategoryId
            }
        )
    }

    var productEntity by remember(mode) { mutableStateOf(initialProduct?.entity) }
    var dateTouched by remember { mutableStateOf(false) }
    var categoryTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var estimate by remember { mutableStateOf<ShelfLifeEstimate?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showLabelScanner by remember { mutableStateOf(false) }
    var showPositionMenu by remember { mutableStateOf(false) }

    val openedAt = remember { System.currentTimeMillis() }
    var finished by remember { mutableStateOf(false) }

    fun finishTracking(saved: Boolean) {
        if (finished) return
        finished = true
        val filled = listOf(name, quantity, priceText, notes).count { it.trim().isNotEmpty() } + if (dateTouched) 1 else 0
        dependencies.analytics.trackProductFormFinished(
            saved = saved,
            isEditing = mode is ProductFormMode.Edit,
            seconds = ((System.currentTimeMillis() - openedAt) / 1000L).toInt(),
            fieldsFilled = filled
        )
    }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.PRODUCT_FORM)
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!showLabelScanner && !showBarcodeScanner) finishTracking(false)
        }
    }

    LaunchedEffect(name, categoryTags) {
        if (mode !is ProductFormMode.Add) return@LaunchedEffect
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            estimate = null
            return@LaunchedEffect
        }
        val habit = dependencies.patterns.getPattern(trimmed)?.suggestedExpirationDays ?: 0
        val est = ShelfLifeEstimator.estimate(trimmed, habit, categoryTags)
        estimate = est
        if (!dateTouched) {
            expirationMillis = est.dateMillis(System.currentTimeMillis())
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerScreen(
            dependencies = dependencies,
            onResult = { res ->
                showBarcodeScanner = false
                if (res is ScanResult.Product) {
                    name = res.info.name
                    res.info.quantity?.let { quantity = it }
                    categoryTags = res.info.categories
                }
            },
            onDismiss = { showBarcodeScanner = false }
        )
        return
    }

    if (showLabelScanner) {
        LabelDateScannerScreen(
            dependencies = dependencies,
            onResult = { millis ->
                showLabelScanner = false
                expirationMillis = millis
                dateTouched = true
            },
            onDismiss = { showLabelScanner = false }
        )
        return
    }

    val allReminderOptions = remember(reminderDays) {
        (REMINDER_OPTIONS + reminderDays).distinct().sorted()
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
                .padding(horizontal = PantryTheme.Spacing.md)
                .padding(bottom = PantryTheme.Spacing.xl)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_action), tint = colors.textSecondary)
                }
                Text(
                    text = stringResource(if (mode is ProductFormMode.Add) R.string.new_product else R.string.edit_product),
                    style = PantryTheme.Typography.headline,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            FormCard(title = stringResource(R.string.product_name)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = colors.primary)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(stringResource(R.string.product_name_placeholder), color = colors.textTertiary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showBarcodeScanner = true }) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = stringResource(R.string.scan_barcode),
                            tint = colors.primary
                        )
                    }
                }
            }

            if (category.subcategories.isNotEmpty()) {
                FormCard(title = stringResource(R.string.position_label)) {
                    val currentSub = category.subcategory(subcategoryId)
                    val label = if (currentSub != null) "${currentSub.emoji} ${currentSub.name}"
                    else stringResource(R.string.directly_in, category.name)

                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPositionMenu = true }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = label, style = PantryTheme.Typography.body, color = colors.primary)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = colors.textTertiary)
                        }
                        DropdownMenu(
                            expanded = showPositionMenu,
                            onDismissRequest = { showPositionMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.directly_in, category.name)) },
                                onClick = {
                                    subcategoryId = null
                                    showPositionMenu = false
                                }
                            )
                            category.subcategories.forEach { sub ->
                                DropdownMenuItem(
                                    text = { Text("${sub.emoji} ${sub.name}") },
                                    onClick = {
                                        subcategoryId = sub.id
                                        showPositionMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            FormCard(title = stringResource(R.string.expiration_date)) {
                Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val est = estimate
                        if (est != null && !dateTouched) {
                            InfoTag(
                                text = est.explanation(context),
                                color = colors.primary,
                                icon = Icons.Default.Stars
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PantryTheme.Radius.small))
                                .clickable { showLabelScanner = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.read_from_package),
                                style = PantryTheme.Typography.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)
                    ) {
                        val todayStart = ExpirationPolicy.startOfDayMillis(System.currentTimeMillis())
                        val expDay = ExpirationPolicy.startOfDayMillis(expirationMillis)
                        QUICK_DAYS.forEach { days ->
                            val target = ExpirationPolicy.addDays(todayStart, days)
                            val selected = expDay == target
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                                    .clip(RoundedCornerShape(PantryTheme.Radius.small))
                                    .background(if (selected) colors.primary else colors.secondaryBackground)
                                    .clickable {
                                        Haptics.select()
                                        expirationMillis = target
                                        dateTouched = true
                                    }
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.quick_date_label, days),
                                    style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) colors.onPrimary else colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PantryTheme.Radius.small))
                            .background(colors.secondaryBackground)
                            .clickable { showDatePicker = true }
                            .padding(PantryTheme.Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = colors.primary)
                        Spacer(modifier = Modifier.size(PantryTheme.Spacing.sm))
                        Text(
                            text = formatLongDate(expirationMillis),
                            style = PantryTheme.Typography.headline,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showDatePicker) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textTertiary
                        )
                    }
                }
            }

            FormCard(title = stringResource(R.string.quantity_optional)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                ) {
                    Icon(Icons.Default.Numbers, contentDescription = null, tint = colors.textSecondary)
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        placeholder = { Text(stringResource(R.string.quantity_placeholder), color = colors.textTertiary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FormCard(title = stringResource(R.string.price_optional)) {
                PriceFieldRow(text = priceText, onTextChange = { priceText = it })
            }

            val currentEntity = productEntity
            if (mode is ProductFormMode.Edit && currentEntity != null && !currentEntity.isConsumed) {
                FormCard(title = stringResource(R.string.package_label)) {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                        val openedAtVal = currentEntity.openedAt
                        if (openedAtVal != null) {
                            Text(
                                text = stringResource(R.string.opened_on, formatAbbrevDate(openedAtVal)),
                                style = PantryTheme.Typography.body,
                                color = colors.textPrimary
                            )
                            currentEntity.originalExpirationDate?.let { orig ->
                                Text(
                                    text = stringResource(R.string.printed_expiration, formatAbbrevDate(orig)),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = stringResource(R.string.mark_unopened),
                                style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier
                                    .clickable {
                                        scope.launch {
                                            val upd = dependencies.store.markUnopened(currentEntity)
                                            productEntity = upd
                                            expirationMillis = upd.expirationDate
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.mark_opened_today),
                                style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier
                                    .clickable {
                                        Haptics.press()
                                        scope.launch {
                                            val upd = dependencies.store.markOpened(currentEntity)
                                            productEntity = upd
                                            expirationMillis = upd.expirationDate
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.opened_lasts_hint,
                                    ShelfLifeEstimate.durationText(context, OpenedShelfLife.days(name))
                                ),
                                style = PantryTheme.Typography.caption,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                FormCard(title = stringResource(R.string.freezer)) {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
                        val frozenAtVal = currentEntity.frozenAt
                        val thawedAtVal = currentEntity.thawedAt
                        if (frozenAtVal != null && currentEntity.isFrozen) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.AcUnit, contentDescription = null, tint = Color(0xFF00ACC1), modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.frozen_on, formatAbbrevDate(frozenAtVal)),
                                    style = PantryTheme.Typography.body,
                                    color = colors.textPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)) {
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            Haptics.press()
                                            scope.launch {
                                                val upd = dependencies.store.thaw(currentEntity)
                                                productEntity = upd
                                                expirationMillis = upd.expirationDate
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = stringResource(R.string.thaw),
                                        style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            Haptics.press()
                                            scope.launch {
                                                val upd = dependencies.store.unfreeze(currentEntity)
                                                productEntity = upd
                                                expirationMillis = upd.expirationDate
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = stringResource(R.string.unfreeze),
                                        style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                            }
                        } else if (thawedAtVal != null) {
                            Text(
                                text = stringResource(R.string.thawed_on, formatAbbrevDate(thawedAtVal)),
                                style = PantryTheme.Typography.body,
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.do_not_refreeze),
                                style = PantryTheme.Typography.caption,
                                color = colors.warningText
                            )
                        } else {
                            val freezeDays = FreezerShelfLife.days(name)
                            if (freezeDays != null && dependencies.store.canFreeze(currentEntity)) {
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            Haptics.press()
                                            scope.launch {
                                                val upd = dependencies.store.freeze(currentEntity)
                                                productEntity = upd
                                                expirationMillis = upd.expirationDate
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.AcUnit, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = stringResource(R.string.freeze),
                                        style = PantryTheme.Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.freeze_keeps_hint, ShelfLifeEstimate.durationText(context, freezeDays)),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.freeze_not_suitable),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            FormCard(title = stringResource(R.string.reminders)) {
                Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
                    allReminderOptions.forEach { days ->
                        val selected = days in reminderDays
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = PantryTheme.minTapTarget)
                                .clickable {
                                    Haptics.select()
                                    reminderDays = if (selected) reminderDays - days else reminderDays + days
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (selected) colors.primary else colors.textTertiary
                            )
                            Text(
                                text = reminderDisplayText(context, days),
                                style = PantryTheme.Typography.body,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            FormCard(title = stringResource(R.string.notes_optional)) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text(stringResource(R.string.notes_placeholder), color = colors.textTertiary) },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            PastelButton(
                title = stringResource(if (mode is ProductFormMode.Add) R.string.add else R.string.save),
                icon = Icons.Default.Check,
                kind = PastelButtonKind.PRIMARY,
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) return@PastelButton
                    Haptics.success()
                    finishTracking(true)
                    val draft = ProductDraft(
                        name = trimmed,
                        expirationDate = expirationMillis,
                        quantity = quantity,
                        notes = notes,
                        reminderDays = reminderDays.sorted(),
                        subcategoryId = subcategoryId,
                        price = Money.parse(priceText)
                    )
                    scope.launch {
                        when (mode) {
                            is ProductFormMode.Add -> dependencies.store.addProduct(draft, category.entity, ProductSource.MANUAL)
                            is ProductFormMode.Edit -> {
                                val target = productEntity ?: mode.product.entity
                                dependencies.store.updateProduct(target, draft)
                            }
                        }
                    }
                    onDismiss()
                }
            )
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = expirationMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        expirationMillis = ExpirationPolicy.startOfDayMillis(it)
                        dateTouched = true
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun FormCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = PantryTheme.colors
    val shape = RoundedCornerShape(PantryTheme.Radius.medium)
    val shadowColor = colors.textPrimary.copy(alpha = 0.08f)

    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
        Text(
            text = title.uppercase(),
            style = PantryTheme.Typography.label,
            color = colors.textTertiary,
            modifier = Modifier.padding(horizontal = PantryTheme.Spacing.xs)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 3.dp, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(shape)
                .background(colors.cardBackground)
                .padding(PantryTheme.Spacing.md)
        ) {
            content()
        }
    }
}

@Composable
fun PriceFieldRow(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PantryTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
    ) {
        Icon(Icons.Default.Payments, contentDescription = null, tint = colors.textSecondary)
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text(stringResource(R.string.price_placeholder), color = colors.textTertiary) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = Money.symbol,
            style = PantryTheme.Typography.body,
            color = colors.textSecondary
        )
    }
}

fun reminderDisplayText(context: Context, days: Int): String = when (days) {
    0 -> context.getString(R.string.reminder_on_expiration_day)
    1 -> context.getString(R.string.reminder_one_day_before)
    else -> context.getString(R.string.reminder_days_before, days)
}

fun formatLongDate(millis: Long): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.getDefault()))
}

fun formatAbbrevDate(millis: Long): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
}
