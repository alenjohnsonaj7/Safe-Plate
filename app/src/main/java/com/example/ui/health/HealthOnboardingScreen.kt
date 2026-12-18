package com.example.ui.health

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.data.repository.HealthProfileInput
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SafePlateBrandMark
import com.example.ui.components.SafePlateCard

private const val TOTAL_STEPS = 3

@Composable
fun HealthOnboardingScreen(
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onSave: (HealthProfileInput) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    isSnackbarError: Boolean = false,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var consentChecked by rememberSaveable { mutableStateOf(false) }
    var showConsentError by remember { mutableStateOf(false) }
    var selectedConditions by remember { mutableStateOf(emptySet<Condition>()) }
    var selectedAllergies by remember { mutableStateOf(emptySet<Allergen>()) }
    var selectedDiets by remember { mutableStateOf(emptySet<Diet>()) }
    var avoidIngredients by remember { mutableStateOf(emptyList<String>()) }

    BackHandler(enabled = step > 0 && !isSaving) {
        step -= 1
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isSnackbarError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.inverseSurface
                    },
                    contentColor = if (isSnackbarError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.inverseOnSurface
                    },
                )
            }
        },
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SafePlateBrandMark(size = 28.dp)
                            Text(
                                text = stringResource(R.string.onboarding_step_label, step + 1, TOTAL_STEPS),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = onSkip,
                            enabled = !isSaving,
                            modifier = Modifier.testTag("onboarding_skip_button"),
                        ) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (step + 1).toFloat() / TOTAL_STEPS.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = { step -= 1 },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("onboarding_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.onboarding_back))
                            }
                        }
                        Button(
                            onClick = {
                                when (step) {
                                    0 -> {
                                        if (!consentChecked) {
                                            showConsentError = true
                                        } else {
                                            showConsentError = false
                                            step = 1
                                        }
                                    }
                                    1 -> step = 2
                                    2 -> {
                                        if (!consentChecked) {
                                            showConsentError = true
                                            step = 0
                                        } else {
                                            onSave(
                                                HealthProfileInput(
                                                    conditions = selectedConditions,
                                                    allergies = selectedAllergies,
                                                    diets = selectedDiets,
                                                    avoidIngredients = avoidIngredients,
                                                    consentGranted = true,
                                                    existingConsentAt = null,
                                                ),
                                            )
                                        }
                                    }
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(
                                    if (step == TOTAL_STEPS - 1) "onboarding_save_button" else "onboarding_next_button",
                                ),
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = stringResource(
                                    if (step == TOTAL_STEPS - 1) R.string.onboarding_finish else R.string.onboarding_next,
                                ),
                            )
                            if (step < TOTAL_STEPS - 1) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (!isSaving) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    0 -> {
                        item(key = "welcome_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.onboarding_welcome_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_welcome_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        item(key = "pillars") {
                            SafePlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OnboardingPillarRow(
                                        icon = Icons.Rounded.Lock,
                                        text = stringResource(R.string.onboarding_pillar_private),
                                    )
                                    OnboardingPillarRow(
                                        icon = Icons.Rounded.Shield,
                                        text = stringResource(R.string.onboarding_pillar_rules),
                                    )
                                    OnboardingPillarRow(
                                        icon = Icons.Rounded.DeleteOutline,
                                        text = stringResource(R.string.onboarding_pillar_control),
                                    )
                                }
                            }
                        }
                        item(key = "consent") {
                            HealthConsentCard(
                                checked = consentChecked,
                                onCheckedChange = {
                                    consentChecked = it
                                    if (it) showConsentError = false
                                },
                                enabled = !isSaving,
                                existingConsentAt = null,
                                showRequiredError = showConsentError,
                            )
                        }
                        item(key = "skip_note") {
                            Text(
                                text = stringResource(R.string.onboarding_skip_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    1 -> {
                        item(key = "step2_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.onboarding_step2_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_step2_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        item(key = "conditions") {
                            ConditionsSelectorCard(
                                selected = selectedConditions,
                                onToggle = { c ->
                                    selectedConditions = if (c in selectedConditions) {
                                        selectedConditions - c
                                    } else {
                                        selectedConditions + c
                                    }
                                },
                                enabled = !isSaving,
                            )
                        }
                        item(key = "allergies") {
                            AllergiesSelectorCard(
                                selected = selectedAllergies,
                                onToggle = { a ->
                                    selectedAllergies = if (a in selectedAllergies) {
                                        selectedAllergies - a
                                    } else {
                                        selectedAllergies + a
                                    }
                                },
                                enabled = !isSaving,
                            )
                        }
                    }
                    2 -> {
                        item(key = "step3_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.onboarding_step3_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = stringResource(R.string.onboarding_step3_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        item(key = "diets") {
                            DietsSelectorCard(
                                selected = selectedDiets,
                                onToggle = { d ->
                                    selectedDiets = if (d in selectedDiets) {
                                        selectedDiets - d
                                    } else {
                                        selectedDiets + d
                                    }
                                },
                                enabled = !isSaving,
                            )
                        }
                        item(key = "avoid") {
                            AvoidIngredientsCard(
                                items = avoidIngredients,
                                onAdd = { avoidIngredients = avoidIngredients + it },
                                onRemove = { term -> avoidIngredients = avoidIngredients.filterNot { it == term } },
                                enabled = !isSaving,
                            )
                        }
                        item(key = "review_note") {
                            SafePlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Text(
                                    text = stringResource(
                                        R.string.onboarding_review_note,
                                        selectedConditions.size,
                                        selectedAllergies.size,
                                        selectedDiets.size,
                                        avoidIngredients.size,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                item(key = "disclaimer") {
                    MedicalDisclaimerBanner()
                }
            }
        }
    }
}

@Composable
private fun OnboardingPillarRow(
    icon: ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
