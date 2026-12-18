package com.example.ui.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.RoleBadge
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.theme.LocalSafePlateColors
import com.google.firebase.Timestamp
import java.text.DateFormat
import java.util.Date

private enum class PhaseStatus { DONE, ACTIVE, UPCOMING }

private data class RoadmapPhase(val labelRes: Int, val status: PhaseStatus)

private val BUILD_PHASES = listOf(
    RoadmapPhase(R.string.phase_1_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_2_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_3_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_4_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_5_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_6_label, PhaseStatus.DONE),
    RoadmapPhase(R.string.phase_7_label, PhaseStatus.DONE),
)

@Composable
fun AccountScreen(
    userId: String,
    fallbackEmail: String,
    emailVerified: Boolean,
    isAdmin: Boolean,
    isBootstrapAdmin: Boolean,
    profileState: UiState<UserProfile?>,
    isMutating: Boolean,
    onRetry: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUidCopied: () -> Unit,
    onOpenHealthProfile: () -> Unit,
    onOpenSafety: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var showEditNameDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "identity") {
                when (profileState) {
                    is UiState.Loading -> SectionLoadingCard(
                        message = stringResource(R.string.account_loading),
                    )
                    is UiState.Error -> SectionErrorCard(
                        title = stringResource(R.string.account_error_title),
                        message = profileState.message,
                        onRetry = onRetry,
                    )
                    is UiState.Success -> {
                        val profile = profileState.data
                        if (profile == null) {
                            SectionEmptyCard(
                                icon = Icons.Rounded.PersonOff,
                                title = stringResource(R.string.account_empty_title),
                                body = stringResource(R.string.account_empty_body),
                                action = {
                                    Button(onClick = onRetry) {
                                        Text(stringResource(R.string.action_retry))
                                    }
                                },
                            )
                        } else {
                            IdentityCard(
                                profile = profile,
                                userId = userId,
                                fallbackEmail = fallbackEmail,
                                emailVerified = emailVerified,
                                isAdmin = isAdmin,
                                isBootstrapAdmin = isBootstrapAdmin,
                                isMutating = isMutating,
                                onEditName = { showEditNameDialog = true },
                                onCopyUid = {
                                    clipboard.setText(AnnotatedString(userId))
                                    onUidCopied()
                                },
                            )
                        }
                    }
                }
            }

            if (profileState is UiState.Success && profileState.data != null) {
                item(key = "health_status") {
                    HealthStatusCard(
                        profile = profileState.data,
                        onOpenHealthProfile = onOpenHealthProfile,
                    )
                }
            }

            item(key = "safety_standards") {
                Surface(
                    onClick = onOpenSafety,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_open_safety_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.account_safety_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.account_safety_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            item(key = "roadmap_header") {
                SafePlateCard {
                    Text(
                        text = stringResource(R.string.account_section_roadmap),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.account_roadmap_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BUILD_PHASES.forEach { phase ->
                            RoadmapRow(phase = phase)
                        }
                    }
                }
            }

            item(key = "disclaimer") {
                MedicalDisclaimerBanner()
            }
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    if (showEditNameDialog && currentProfile != null) {
        EditDisplayNameDialog(
            initialName = currentProfile.name,
            onDismiss = { showEditNameDialog = false },
            onConfirm = { trimmed ->
                showEditNameDialog = false
                onUpdateName(trimmed)
            },
        )
    }
}

@Composable
private fun IdentityCard(
    profile: UserProfile,
    userId: String,
    fallbackEmail: String,
    emailVerified: Boolean,
    isAdmin: Boolean,
    isBootstrapAdmin: Boolean,
    isMutating: Boolean,
    onEditName: () -> Unit,
    onCopyUid: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    val initials = remember(profile.name) {
        profile.name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "SP" }
    }
    val syncedText = remember(profile.updatedAt, profile.createdAt) {
        val ts = profile.updatedAt ?: profile.createdAt ?: Timestamp.now()
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ts.seconds * 1000L))
    }

    SafePlateCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = profile.email.ifBlank { fallbackEmail },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onEditName,
                enabled = !isMutating,
                modifier = Modifier.testTag("edit_display_name_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.account_edit_name),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoleBadge(isAdmin = isAdmin)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (emailVerified) palette.safeContainer else palette.unverifiedContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (emailVerified) Icons.Rounded.Verified else Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (emailVerified) palette.safeContent else palette.unverifiedContent,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            if (emailVerified) R.string.account_verified_email else R.string.account_unverified_email,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (emailVerified) palette.safeContent else palette.unverifiedContent,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(
                when {
                    isBootstrapAdmin -> R.string.role_bootstrap_note
                    isAdmin -> R.string.role_granted_note
                    else -> R.string.role_customer_note
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.account_uid_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = userId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onCopyUid,
                modifier = Modifier.testTag("copy_uid_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.account_copy_uid),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = stringResource(R.string.account_last_updated, syncedText),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HealthStatusCard(
    profile: UserProfile,
    onOpenHealthProfile: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    val hasConsent = profile.consentAt != null

    SafePlateCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.account_section_health),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (hasConsent) palette.safeContainer else palette.unverifiedContainer,
            ) {
                Text(
                    text = stringResource(
                        if (hasConsent) R.string.account_consent_recorded else R.string.account_consent_pending,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasConsent) palette.safeContent else palette.unverifiedContent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = if (profile.hasAnyHealthData()) {
                stringResource(
                    R.string.account_health_summary_counts,
                    profile.conditions.size,
                    profile.allergies.size,
                    profile.diets.size,
                    profile.avoidIngredients.size,
                )
            } else {
                stringResource(R.string.account_health_summary_empty)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.account_health_phase_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(14.dp))

        FilledTonalButton(
            onClick = onOpenHealthProfile,
            modifier = Modifier.testTag("account_open_health_profile_button"),
        ) {
            Icon(
                imageVector = if (hasConsent) Icons.Rounded.Edit else Icons.Rounded.HealthAndSafety,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (hasConsent) R.string.account_health_edit_button else R.string.account_health_setup_button,
                ),
            )
        }
    }
}

@Composable
private fun RoadmapRow(phase: RoadmapPhase) {
    val palette = LocalSafePlateColors.current
    val highlighted = phase.status != PhaseStatus.UPCOMING
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (highlighted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = when (phase.status) {
                PhaseStatus.DONE -> palette.safeContent
                PhaseStatus.ACTIVE -> MaterialTheme.colorScheme.primary
                PhaseStatus.UPCOMING -> MaterialTheme.colorScheme.outline
            },
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(phase.labelRes),
            style = if (highlighted) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            color = if (highlighted) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f),
        )
        if (highlighted) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (phase.status == PhaseStatus.DONE) {
                    palette.safeContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            ) {
                Text(
                    text = stringResource(
                        if (phase.status == PhaseStatus.DONE) R.string.phase_status_done else R.string.phase_status_active,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (phase.status == PhaseStatus.DONE) {
                        palette.safeContent
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun EditDisplayNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var attemptedSubmit by remember { mutableStateOf(false) }
    val trimmed = nameInput.trim()
    val isValid = trimmed.length in 1..120

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_edit_name_title)) },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text(stringResource(R.string.account_edit_name_label)) },
                singleLine = true,
                isError = attemptedSubmit && !isValid,
                supportingText = if (attemptedSubmit && !isValid) {
                    { Text(stringResource(R.string.account_edit_name_error)) }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_name_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    attemptedSubmit = true
                    if (isValid) onConfirm(trimmed)
                },
                modifier = Modifier.testTag("save_display_name_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
