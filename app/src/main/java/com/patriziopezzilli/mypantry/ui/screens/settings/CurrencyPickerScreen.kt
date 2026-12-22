package com.patriziopezzilli.mypantry.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.CurrencySettings
import com.patriziopezzilli.mypantry.core.Money
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPickerScreen(
    currencySettings: CurrencySettings,
    onBack: () -> Unit
) {
    val colors = PantryTheme.colors
    val view = LocalView.current
    val chosen by currencySettings.chosenCodeFlow.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            CurrencySettings.offeredCodes
        } else {
            CurrencySettings.offeredCodes.filter { code ->
                code.lowercase().contains(q) || CurrencySettings.displayName(code).lowercase().contains(q)
            }
        }
    }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.currency),
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(PantryTheme.Spacing.md),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.currency_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.currency_footer),
                        style = PantryTheme.Typography.caption,
                        color = colors.textSecondary
                    )
                }

                if (query.isBlank()) {
                    item {
                        LabelCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Haptics.perform(view, Haptics.SELECT)
                                    currencySettings.choose(null)
                                    onBack()
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.currency_automatic_value, Money.symbol(Money.regionCode)),
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.textPrimary
                                )
                                if (chosen == null) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                                }
                            }
                        }
                    }
                }

                items(filtered, key = { it }) { code ->
                    LabelCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Haptics.perform(view, Haptics.SELECT)
                                currencySettings.choose(code)
                                onBack()
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "$code · ${Money.symbol(code)}",
                                    style = PantryTheme.Typography.bodySemibold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = CurrencySettings.displayName(code),
                                    style = PantryTheme.Typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                            if (chosen == code) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}
