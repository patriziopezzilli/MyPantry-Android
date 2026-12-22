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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.NicknameValidator
import com.patriziopezzilli.mypantry.services.LeaderboardService
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.components.PaperBackground
import com.patriziopezzilli.mypantry.ui.components.PastelButton
import com.patriziopezzilli.mypantry.ui.components.PastelButtonKind
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardOptInSheet(
    service: LeaderboardService,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = PantryTheme.colors
    val scope = rememberCoroutineScope()
    val team by service.teamFlow.collectAsState()

    var nickname by remember(team.nickname) { mutableStateOf(team.nickname) }
    var problem by remember { mutableStateOf<NicknameValidator.Problem?>(null) }

    PaperBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Text(
                            text = stringResource(R.string.leaderboard_opt_in_title),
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
                    .verticalScroll(rememberScrollState())
                    .padding(PantryTheme.Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.md)
            ) {
                LabelCard {
                    Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                        Text(
                            text = stringResource(R.string.leaderboard_opt_in_message),
                            style = PantryTheme.Typography.body,
                            color = colors.textSecondary
                        )
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = {
                                problem = null
                                nickname = it.take(NicknameValidator.MAX_LENGTH)
                            },
                            label = { Text(stringResource(R.string.team_name)) },
                            placeholder = { Text(stringResource(R.string.team_name_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        problem?.let { p ->
                            val msg = when (p) {
                                NicknameValidator.Problem.TOO_SHORT -> stringResource(R.string.nickname_too_short)
                                NicknameValidator.Problem.TOO_LONG -> stringResource(R.string.nickname_too_long)
                                NicknameValidator.Problem.INVALID_CHARACTERS -> stringResource(R.string.nickname_invalid_characters)
                                NicknameValidator.Problem.NOT_ALLOWED -> stringResource(R.string.nickname_not_allowed)
                                NicknameValidator.Problem.LOOKS_LIKE_CODE -> stringResource(R.string.nickname_looks_like_code)
                            }
                            Text(text = msg, style = PantryTheme.Typography.caption, color = colors.expired)
                        }
                    }
                }

                PastelButton(
                    title = stringResource(if (team.optedIn) R.string.save_team_name else R.string.join_leaderboard),
                    kind = PastelButtonKind.PRIMARY,
                    enabled = nickname.trim().length >= NicknameValidator.MIN_LENGTH,
                    onClick = {
                        scope.launch {
                            val err = service.optIn(nickname)
                            if (err != null) {
                                problem = err
                            } else {
                                onDismiss()
                            }
                        }
                    }
                )

                if (team.optedIn) {
                    PastelButton(
                        title = stringResource(R.string.leave_leaderboard),
                        kind = PastelButtonKind.DESTRUCTIVE,
                        onClick = {
                            scope.launch {
                                service.optOut()
                                onDismiss()
                            }
                        }
                    )
                }
            }
        }
    }
}
