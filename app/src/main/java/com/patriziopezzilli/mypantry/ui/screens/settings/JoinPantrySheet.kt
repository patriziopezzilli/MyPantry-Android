package com.patriziopezzilli.mypantry.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.PantryCode
import com.patriziopezzilli.mypantry.services.PantrySharingModel
import com.patriziopezzilli.mypantry.services.SyncEngine
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinPantrySheet(
    sharing: PantrySharingModel,
    initialCode: String = "",
    via: String = "code",
    onDismiss: () -> Unit
) {
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()

    var codeText by remember(initialCode) { mutableStateOf(initialCode) }
    val isBusy by sharing.isBusy.collectAsState()
    val errorMessage by sharing.errorMessage.collectAsState()
    var showModeChoice by remember { mutableStateOf(false) }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.join_pantry_title),
                            style = PantryTheme.Typography.sectionHeading,
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            sharing.clearError()
                            onDismiss()
                        }) {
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
                    .verticalScroll(rememberScrollState())
                    .padding(PantryTheme.Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                LabelCard {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                        Text(
                            text = stringResource(R.string.join_pantry_instruction),
                            style = PantryTheme.Typography.body,
                            color = colors.textSecondary
                        )
                        OutlinedTextField(
                            value = codeText,
                            onValueChange = {
                                sharing.clearError()
                                codeText = PantryCode.normalize(it).take(PantryCode.LENGTH)
                            },
                            placeholder = { Text(stringResource(R.string.pantry_code_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                style = PantryTheme.Typography.caption,
                                color = colors.expired
                            )
                        }
                    }
                }

                PastelButton(
                    title = stringResource(R.string.join_short),
                    kind = PastelButtonKind.PRIMARY,
                    enabled = PantryCode.isValid(PantryCode.normalize(codeText)),
                    isLoading = isBusy,
                    onClick = {
                        scope.launch {
                            if (sharing.hasLocalData()) {
                                showModeChoice = true
                            } else {
                                if (sharing.joinPantry(codeText, SyncEngine.JoinMode.MERGE, via)) {
                                    onDismiss()
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showModeChoice) {
        AlertDialog(
            onDismissRequest = { showModeChoice = false },
            title = { Text(stringResource(R.string.join_choice_title)) },
            text = { Text(stringResource(R.string.join_choice_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showModeChoice = false
                    scope.launch {
                        if (sharing.joinPantry(codeText, SyncEngine.JoinMode.MERGE, via)) onDismiss()
                    }
                }) {
                    Text(stringResource(R.string.join_merge), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showModeChoice = false
                    scope.launch {
                        if (sharing.joinPantry(codeText, SyncEngine.JoinMode.REPLACE, via)) onDismiss()
                    }
                }) {
                    Text(stringResource(R.string.join_replace), color = colors.expired)
                }
            }
        )
    }
}
