package com.patriziopezzilli.mypantry.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AppClock
import com.patriziopezzilli.mypantry.core.AppDependencies
import com.patriziopezzilli.mypantry.core.ExpirationPolicy
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.core.RestockAdvisor
import com.patriziopezzilli.mypantry.core.intake.PantryPlacement
import com.patriziopezzilli.mypantry.core.intake.ProductClassifier
import com.patriziopezzilli.mypantry.core.intake.ProductDraft
import com.patriziopezzilli.mypantry.core.intake.ShelfLifeEstimator
import com.patriziopezzilli.mypantry.services.AnalyticsService
import com.patriziopezzilli.mypantry.services.ProductSource
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PantryProgressBar
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.components.StampView
import com.patriziopezzilli.mypantry.ui.screens.intake.LabelDateScannerScreen
import com.patriziopezzilli.mypantry.ui.screens.product.PriceFieldRow
import com.patriziopezzilli.mypantry.ui.screens.product.formatLongDate
import com.patriziopezzilli.mypantry.ui.screens.scanner.ScanResult
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    dependencies: AppDependencies,
    onOpenBarcodeScanner: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onDismiss: () -> Unit,
    preselectedCategoryId: String? = null,
    preselectedSubcategoryId: String? = null,
    startWithScanner: Boolean = false,
    scannedResult: ScanResult? = null,
    onConsumeScannedResult: () -> Unit = {}
) {
    val view = LocalView.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()
    val categories by dependencies.store.categoriesFlow.collectAsState()
    val patterns by dependencies.store.patternsFlow.collectAsState()
    val habitMap = remember(patterns) { patterns.associate { RestockAdvisor.key(it.productName) to it.suggestedExpirationDays } }

    LaunchedEffect(Unit) {
        dependencies.analytics.trackScreen(AnalyticsService.Screen.QUICK_ADD)
    }

    var didAutoScan by remember { mutableStateOf(false) }
    LaunchedEffect(startWithScanner) {
        if (startWithScanner && !didAutoScan) {
            didAutoScan = true
            onOpenBarcodeScanner()
        }
    }

    var step by remember { mutableIntStateOf(0) } // 0: Name, 1: Category, 2: Expiration & Save, 3: Done
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var source by remember { mutableStateOf(ProductSource.MANUAL) }
    var selectedCategoryId by remember(preselectedCategoryId, categories) {
        mutableStateOf(preselectedCategoryId ?: categories.firstOrNull()?.id)
    }
    var selectedSubcategoryId by remember(preselectedSubcategoryId) {
        mutableStateOf(preselectedSubcategoryId)
    }
    var suggestedCategoryId by remember { mutableStateOf<String?>(null) }
    var expirationMillis by remember {
        mutableStateOf(
            ExpirationPolicy.addDays(ExpirationPolicy.startOfDayMillis(dependencies.clock.now()), 7)
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLabelScanner by remember { mutableStateOf(false) }

    BackHandler(enabled = showLabelScanner) { showLabelScanner = false }

    // Apply incoming scan result if delivered
    if (scannedResult != null) {
        when (scannedResult) {
            is ScanResult.Product -> {
                name = listOfNotNull(scannedResult.info.brand, scannedResult.info.name)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ")
                quantity = scannedResult.info.quantity.orEmpty()
                source = ProductSource.BARCODE_SCAN
            }
            is ScanResult.Manual -> {
                source = ProductSource.MANUAL
            }
        }
        val kind = ProductClassifier.kind(name)
        val placement = dependencies.categoryMatcher.placement(kind, categories)
        if (placement != null) {
            if (preselectedCategoryId == null) {
                selectedCategoryId = placement.category.id
                selectedSubcategoryId = placement.subcategory?.id
            }
            suggestedCategoryId = placement.category.id
        } else {
            suggestedCategoryId = null
        }
        val normalized = RestockAdvisor.key(name)
        val estimate = ShelfLifeEstimator.estimate(name, habitMap[normalized] ?: 0)
        expirationMillis = estimate.dateMillis(dependencies.clock.now())
        step = 1
        onConsumeScannedResult()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.quick_add),
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = colors.textPrimary)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = PantryTheme.Spacing.md)
            ) {
                if (step < 3) {
                    PantryProgressBar(
                        progress = (step + 1) / 3f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = PantryTheme.Spacing.sm)
                    )
                }

                val reduceMotion = PantryTheme.reduceMotion
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else if (targetState > initialState) {
                            (slideInHorizontally(PantryTheme.Animation.smooth()) { it / 2 } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                (slideOutHorizontally(PantryTheme.Animation.quick()) { -it / 3 } + fadeOut(PantryTheme.Animation.quick()))
                        } else {
                            (slideInHorizontally(PantryTheme.Animation.smooth()) { -it / 2 } + fadeIn(PantryTheme.Animation.quick())) togetherWith
                                (slideOutHorizontally(PantryTheme.Animation.quick()) { it / 3 } + fadeOut(PantryTheme.Animation.quick()))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "quickAddStep"
                ) { currentStep ->
                    when (currentStep) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                            ) {
                                LabelCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                        Text(
                                            text = stringResource(R.string.product_name),
                                            style = PantryTheme.Typography.labelCaps,
                                            color = colors.textMuted
                                        )
                                        OutlinedTextField(
                                            value = name,
                                            onValueChange = { name = it },
                                            label = { Text(stringResource(R.string.product_name)) },
                                            placeholder = { Text(stringResource(R.string.product_name_placeholder)) },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = colors.accent,
                                                focusedLabelColor = colors.accent
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = quantity,
                                            onValueChange = { quantity = it },
                                            label = { Text(stringResource(R.string.quantity_optional_short)) },
                                            placeholder = { Text(stringResource(R.string.quantity_placeholder)) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                    PastelButton(
                                        title = stringResource(R.string.scan_barcode),
                                        kind = PastelButtonKind.SECONDARY,
                                        icon = Icons.Rounded.QrCodeScanner,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            Haptics.perform(view, Haptics.TAP)
                                            onOpenBarcodeScanner()
                                        }
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.scan_receipt),
                                        kind = PastelButtonKind.SECONDARY,
                                        icon = Icons.Rounded.ReceiptLong,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            Haptics.perform(view, Haptics.TAP)
                                            onOpenReceiptScanner()
                                        }
                                    )
                                }

                                Spacer(Modifier.height(PantryTheme.Spacing.md))
                                PastelButton(
                                    title = stringResource(R.string.continue_text),
                                    kind = PastelButtonKind.PRIMARY,
                                    enabled = name.trim().isNotEmpty(),
                                    onClick = {
                                        Haptics.perform(view, Haptics.TAP)
                                        val kind = ProductClassifier.kind(name)
                                        val placement = dependencies.categoryMatcher.placement(kind, categories)
                                        if (placement != null) {
                                            if (preselectedCategoryId == null) {
                                                selectedCategoryId = placement.category.id
                                                selectedSubcategoryId = placement.subcategory?.id
                                            }
                                            suggestedCategoryId = placement.category.id
                                        } else {
                                            suggestedCategoryId = null
                                        }
                                        val normalized = RestockAdvisor.key(name)
                                        val estimate = ShelfLifeEstimator.estimate(name, habitMap[normalized] ?: 0)
                                        expirationMillis = estimate.dateMillis(dependencies.clock.now())
                                        step = 1
                                    }
                                )
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                            ) {
                                Text(
                                    text = stringResource(R.string.select),
                                    style = PantryTheme.Typography.sectionHeading,
                                    color = colors.textPrimary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    categories.forEach { cat ->
                                        val isSelected = selectedCategoryId == cat.id
                                        val isSuggested = suggestedCategoryId == cat.id
                                        LabelCard(
                                            tint = if (isSelected) colors.accentSoft else colors.bgElevated,
                                            modifier = Modifier
                                                .fillMaxWidth(0.48f)
                                                .clickable {
                                                    Haptics.perform(view, Haptics.SELECT)
                                                    selectedCategoryId = cat.id
                                                    selectedSubcategoryId = null
                                                }
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(cat.entity.emoji, fontSize = 26.sp)
                                                Text(
                                                    text = cat.entity.name,
                                                    style = PantryTheme.Typography.bodySemibold,
                                                    color = if (isSelected) colors.accent else colors.textPrimary
                                                )
                                                if (isSuggested) {
                                                    Text(
                                                        text = stringResource(R.string.suggested),
                                                        style = PantryTheme.Typography.labelCaps,
                                                        color = colors.fresh
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val currentCat = categories.firstOrNull { it.id == selectedCategoryId }
                                if (currentCat != null && currentCat.subcategories.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.subcategories_title),
                                        style = PantryTheme.Typography.labelCaps,
                                        color = colors.textMuted
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        currentCat.subcategories.forEach { sub ->
                                            val chosen = selectedSubcategoryId == sub.id
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                                    .background(if (chosen) colors.accentSoft else colors.bgSurface)
                                                    .border(
                                                        1.dp,
                                                        if (chosen) colors.accent else colors.border,
                                                        RoundedCornerShape(PantryTheme.Radius.chip)
                                                    )
                                                    .clickable {
                                                        Haptics.perform(view, Haptics.SELECT)
                                                        selectedSubcategoryId = if (chosen) null else sub.id
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = "${sub.entity.emoji} ${sub.entity.name}",
                                                    style = PantryTheme.Typography.caption,
                                                    color = if (chosen) colors.accent else colors.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                    PastelButton(
                                        title = stringResource(R.string.back_action),
                                        kind = PastelButtonKind.SECONDARY,
                                        modifier = Modifier.weight(1f),
                                        onClick = { step = 0 }
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.continue_text),
                                        kind = PastelButtonKind.PRIMARY,
                                        enabled = selectedCategoryId != null,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            Haptics.perform(view, Haptics.TAP)
                                            step = 2
                                        }
                                    )
                                }
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
                            ) {
                                LabelCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                        Text(
                                            text = stringResource(R.string.expiration_date),
                                            style = PantryTheme.Typography.labelCaps,
                                            color = colors.textMuted
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                                .clickable { showDatePicker = true }
                                                .padding(vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.accent)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatLongDate(expirationMillis),
                                                style = PantryTheme.Typography.sectionHeading,
                                                color = colors.textPrimary
                                            )
                                        }

                                        val startToday = ExpirationPolicy.startOfDayMillis(dependencies.clock.now())
                                        val currentDayStart = ExpirationPolicy.startOfDayMillis(expirationMillis)
                                        val quickPresets = listOf(
                                            3 to stringResource(R.string.three_days),
                                            7 to stringResource(R.string.one_week),
                                            14 to stringResource(R.string.two_weeks),
                                            30 to stringResource(R.string.one_month),
                                            90 to stringResource(R.string.quick_date_label, 90)
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            quickPresets.forEach { (days, label) ->
                                                val targetMillis = ExpirationPolicy.addDays(startToday, days)
                                                val selected = currentDayStart == targetMillis
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                                        .background(if (selected) colors.accentSoft else colors.bgSurface)
                                                        .border(
                                                            1.dp,
                                                            if (selected) colors.accent else colors.border,
                                                            RoundedCornerShape(PantryTheme.Radius.chip)
                                                        )
                                                        .clickable {
                                                            Haptics.perform(view, Haptics.SELECT)
                                                            expirationMillis = targetMillis
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = PantryTheme.Typography.caption,
                                                        color = if (selected) colors.accent else colors.textPrimary,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                }
                                            }
                                        }

                                        PastelButton(
                                            title = stringResource(R.string.read_from_package),
                                            kind = PastelButtonKind.SECONDARY,
                                            icon = Icons.Rounded.CameraAlt,
                                            onClick = {
                                                Haptics.perform(view, Haptics.TAP)
                                                showLabelScanner = true
                                            }
                                        )
                                    }
                                }

                                LabelCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                        PriceFieldRow(
                                            text = priceText,
                                            onTextChange = { priceText = it }
                                        )
                                        OutlinedTextField(
                                            value = notes,
                                            onValueChange = { notes = it },
                                            label = { Text(stringResource(R.string.notes_optional)) },
                                            placeholder = { Text(stringResource(R.string.notes_placeholder)) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                    PastelButton(
                                        title = stringResource(R.string.back_action),
                                        kind = PastelButtonKind.SECONDARY,
                                        modifier = Modifier.weight(1f),
                                        onClick = { step = 1 }
                                    )
                                    PastelButton(
                                        title = stringResource(R.string.add_to_pantry),
                                        kind = PastelButtonKind.PRIMARY,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val cat = categories.firstOrNull { it.id == selectedCategoryId } ?: return@PastelButton
                                            val draft = ProductDraft(
                                                name = name.trim(),
                                                expirationDate = expirationMillis,
                                                quantity = quantity.trim().ifEmpty { null },
                                                notes = notes.trim().ifEmpty { null },
                                                reminderDays = dependencies.notificationSettings.defaultReminderDays,
                                                subcategoryId = selectedSubcategoryId,
                                                price = Money.parse(priceText)
                                            )
                                            scope.launch {
                                                ProductClassifier.kind(draft.name)?.let { kind ->
                                                    dependencies.categoryMatcher.learn(
                                                        PantryPlacement(cat.entity, cat.subcategory(selectedSubcategoryId)?.entity),
                                                        kind
                                                    )
                                                }
                                                dependencies.store.addProduct(draft, cat.entity, source)
                                                Haptics.perform(view, Haptics.SUCCESS)
                                                step = 3
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                LabelCard {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StampView(text = stringResource(R.string.stamp_bravo), color = colors.fresh)
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = colors.fresh,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = name,
                                            style = PantryTheme.Typography.sectionHeading,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                                            PastelButton(
                                                title = stringResource(R.string.add_more),
                                                kind = PastelButtonKind.SECONDARY,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    name = ""
                                                    quantity = ""
                                                    priceText = ""
                                                    notes = ""
                                                    source = ProductSource.MANUAL
                                                    selectedCategoryId = preselectedCategoryId ?: categories.firstOrNull()?.id
                                                    selectedSubcategoryId = preselectedSubcategoryId
                                                    suggestedCategoryId = null
                                                    expirationMillis = ExpirationPolicy.addDays(
                                                        ExpirationPolicy.startOfDayMillis(dependencies.clock.now()),
                                                        7
                                                    )
                                                    step = 0
                                                }
                                            )
                                            PastelButton(
                                                title = stringResource(R.string.done),
                                                kind = PastelButtonKind.PRIMARY,
                                                modifier = Modifier.weight(1f),
                                                onClick = onDismiss
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showLabelScanner) {
        LabelDateScannerScreen(
            dependencies = dependencies,
            onResult = { millis ->
                expirationMillis = ExpirationPolicy.startOfDayMillis(millis)
                showLabelScanner = false
            },
            onDismiss = { showLabelScanner = false }
        )
    }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = expirationMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let {
                        expirationMillis = ExpirationPolicy.startOfDayMillis(it)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.done), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}
