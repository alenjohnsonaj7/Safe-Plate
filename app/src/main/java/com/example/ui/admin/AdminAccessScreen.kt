package com.example.ui.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.auth.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.AdminRecord
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard

private val UID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

@Composable
fun AdminAccessScreen(
    currentUserId: String,
    adminsState: UiState<List<AdminRecord>>,
    isMutating: Boolean,
    onRetry: () -> Unit,
    onGrantAdmin: (uid: String, email: String, label: String, onDone: () -> Unit) -> Unit,
    onRevokeAdmin: (uid: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showGrantDialog by remember { mutableStateOf(false) }
    var pendingRevoke by remember { mutableStateOf<AdminRecord?>(null) }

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
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.admin_header_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.admin_header_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "privacy_banner") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.admin_privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.admin_privacy_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            item(key = "directory_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.admin_directory_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { showGrantDialog = true },
                        enabled = !isMutating,
                        modifier = Modifier.testTag("grant_admin_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.admin_add_button))
                    }
                }
            }

            item(key = "bootstrap_admin") {
                SafePlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = BOOTSTRAP_ADMIN_EMAIL,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.role_bootstrap_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.admin_primary_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            when (adminsState) {
                is UiState.Loading -> {
                    item(key = "admins_loading") {
                        SectionLoadingCard(message = stringResource(R.string.admin_loading))
                    }
                }
                is UiState.Error -> {
                    item(key = "admins_error") {
                        SectionErrorCard(
                            title = stringResource(R.string.admin_error_title),
                            message = adminsState.message,
                            onRetry = onRetry,
                        )
                    }
                }
                is UiState.Success -> {
                    val records = adminsState.data
                    if (records.isEmpty()) {
                        item(key = "admins_empty") {
                            SectionEmptyCard(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = stringResource(R.string.admin_empty_title),
                                body = stringResource(R.string.admin_empty_body),
                            )
                        }
                    } else {
                        items(records, key = { it.id.ifBlank { it.userId } }) { record ->
                            val targetId = record.id.ifBlank { record.userId }
                            val isSelf = targetId == currentUserId
                            SafePlateCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = record.email,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (record.label.isNotBlank()) {
                                            Text(
                                                text = record.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = targetId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!isSelf) {
                                        IconButton(
                                            onClick = { pendingRevoke = record },
                                            enabled = !isMutating,
                                            modifier = Modifier.testTag("revoke_admin_$targetId"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(
                                                    R.string.admin_revoke_cd,
                                                    record.email,
                                                ),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp),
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

    if (showGrantDialog) {
        GrantAdminDialog(
            isMutating = isMutating,
            onDismiss = { if (!isMutating) showGrantDialog = false },
            onConfirm = { uid, email, label ->
                onGrantAdmin(uid, email, label) {
                    showGrantDialog = false
                }
            },
        )
    }

    pendingRevoke?.let { record ->
        val targetId = record.id.ifBlank { record.userId }
        AlertDialog(
            onDismissRequest = { pendingRevoke = null },
            title = { Text(stringResource(R.string.admin_revoke_title)) },
            text = { Text(stringResource(R.string.admin_revoke_body, record.email)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRevoke = null
                        onRevokeAdmin(targetId)
                    },
                    modifier = Modifier.testTag("confirm_revoke_admin_button"),
                ) {
                    Text(
                        text = stringResource(R.string.admin_revoke_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevoke = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun GrantAdminDialog(
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (uid: String, email: String, label: String) -> Unit,
) {
    var uidInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var labelInput by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }

    val uidTrimmed = uidInput.trim()
    val emailTrimmed = emailInput.trim()
    val labelTrimmed = labelInput.trim()

    val uidValid = UID_REGEX.matches(uidTrimmed)
    val emailValid = emailTrimmed.length in 3..254 && EMAIL_REGEX.matches(emailTrimmed)
    val labelValid = labelTrimmed.length <= 120

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_grant_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = uidInput,
                    onValueChange = { uidInput = it },
                    label = { Text(stringResource(R.string.admin_grant_uid_label)) },
                    placeholder = { Text(stringResource(R.string.admin_grant_uid_hint)) },
                    singleLine = true,
                    isError = attempted && !uidValid,
                    supportingText = if (attempted && !uidValid) {
                        { Text(stringResource(R.string.admin_grant_uid_error)) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_admin_uid_input"),
                )
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text(stringResource(R.string.admin_grant_email_label)) },
                    singleLine = true,
                    isError = attempted && !emailValid,
                    supportingText = if (attempted && !emailValid) {
                        { Text(stringResource(R.string.admin_grant_email_error)) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_admin_email_input"),
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text(stringResource(R.string.admin_grant_label_label)) },
                    singleLine = true,
                    isError = attempted && !labelValid,
                    supportingText = if (attempted && !labelValid) {
                        { Text(stringResource(R.string.admin_grant_label_error)) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_admin_label_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isMutating,
                onClick = {
                    attempted = true
                    if (uidValid && emailValid && labelValid) {
                        onConfirm(uidTrimmed, emailTrimmed, labelTrimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_grant_admin_button"),
            ) {
                Text(stringResource(R.string.admin_grant_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isMutating) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
