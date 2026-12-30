package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.viewmodel.ApsaRoxViewModel

private enum class DrivePassphraseMode {
    BACKUP_NEW,
    RESTORE_PICKED,
    RESTORE_LINKED
}

@Composable
fun GoogleDriveBackupSection(viewModel: ApsaRoxViewModel) {
    val driveUri by viewModel.driveBackupUri.collectAsState()
    val driveFileName by viewModel.driveBackupName.collectAsState()
    val autoBackupEnabled by viewModel.driveAutoBackupEnabled.collectAsState()
    val autoRestoreEnabled by viewModel.driveAutoRestoreEnabled.collectAsState()
    val lastBackupTime by viewModel.driveLastBackupTime.collectAsState()
    val isSyncing by viewModel.isDriveSyncing.collectAsState()
    val hasSavedPassphrase by viewModel.hasSavedDrivePassphrase.collectAsState()

    val isLinked = !driveUri.isNullOrEmpty()

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var passphraseMode by remember { mutableStateOf<DrivePassphraseMode?>(null) }
    var passphraseInput by remember { mutableStateOf("") }
    var showPassphraseText by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphraseInput = ""
            showPassphraseText = false
            passphraseMode = DrivePassphraseMode.BACKUP_NEW
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            passphraseInput = ""
            showPassphraseText = false
            passphraseMode = DrivePassphraseMode.RESTORE_PICKED
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("google_drive_backup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = "Google Drive Backup",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Google Drive Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Encrypted sync & auto-restore",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (isLinked) StatusGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isLinked) StatusGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Text(
                        text = if (isLinked) "LINKED" else "NOT LINKED",
                        color = if (isLinked) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Status strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Backup File", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (isLinked) driveFileName else "Select Google Drive location",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Last Backup", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = lastBackupTime,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = StatusGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Android Auto Backup active for reinstall restore",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary actions: Back Up / Restore
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        createBackupLauncher.launch("ApsaRox_Backup.apsarox.enc")
                    },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_backup_button")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back Up", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drive_restore_button")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Linked quick actions: Sync Now, Restore Linked, Unlink
            if (isLinked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (hasSavedPassphrase) {
                                viewModel.syncNowToDrive()
                            } else {
                                val currentUri = driveUri
                                if (currentUri != null) {
                                    passphraseInput = ""
                                    showPassphraseText = false
                                    passphraseMode = DrivePassphraseMode.BACKUP_NEW
                                    pendingUri = currentUri.toUri()
                                }
                            }
                        },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drive_sync_now_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSyncing) "Syncing..." else "Sync Now", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasSavedPassphrase) {
                                viewModel.restoreFromLinkedDrive()
                            } else {
                                passphraseInput = ""
                                showPassphraseText = false
                                passphraseMode = DrivePassphraseMode.RESTORE_LINKED
                            }
                        },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("drive_restore_linked_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pull", fontSize = 12.sp)
                    }

                    IconButton(
                        onClick = { viewModel.unlinkGoogleDrive() },
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("drive_unlink_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = "Unlink Google Drive",
                            tint = StatusRed
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Auto-Backup toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Auto-Backup on Changes", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        text = if (isLinked && hasSavedPassphrase) {
                            "Automatically update your linked Drive file after edits"
                        } else {
                            "Link a Drive backup file first to enable automatic sync"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoBackupEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && (!isLinked || !hasSavedPassphrase)) {
                            createBackupLauncher.launch("ApsaRox_Backup.apsarox.enc")
                        } else {
                            viewModel.setDriveAutoBackupEnabled(enabled)
                        }
                    },
                    modifier = Modifier.testTag("drive_auto_backup_switch")
                )
            }

            // Auto-Restore toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Auto-Restore on Launch", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        text = "Restore automatically if the database is empty or Drive has a newer backup",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoRestoreEnabled,
                    onCheckedChange = { viewModel.setDriveAutoRestoreEnabled(it) },
                    modifier = Modifier.testTag("drive_auto_restore_switch")
                )
            }

            Text(
                text = "Tip: Pick 'Google Drive' inside the file picker to store your encrypted .apsarox.enc backup directly in your Drive account.",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Passphrase Dialog
    val activeMode = passphraseMode
    if (activeMode != null) {
        val isBackup = activeMode == DrivePassphraseMode.BACKUP_NEW
        AlertDialog(
            onDismissRequest = {
                passphraseMode = null
                pendingUri = null
            },
            title = {
                Text(
                    text = if (isBackup) "Encrypt Drive Backup" else "Decrypt Drive Backup",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isBackup) {
                            "Choose a passphrase (at least 4 characters). It protects your backup in Google Drive and is stored securely on this device for Auto-Backup & Auto-Restore."
                        } else {
                            "Enter the passphrase used when creating this Google Drive backup file."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = { passphraseInput = it },
                        label = { Text("Backup Passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPassphraseText) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassphraseText = !showPassphraseText }) {
                                Icon(
                                    imageVector = if (showPassphraseText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassphraseText) "Hide Passphrase" else "Show Passphrase"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drive_passphrase_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetUri = pendingUri
                        val pass = passphraseInput
                        passphraseMode = null
                        pendingUri = null
                        when (activeMode) {
                            DrivePassphraseMode.BACKUP_NEW -> {
                                if (targetUri != null) {
                                    viewModel.linkAndBackupToDrive(targetUri, pass)
                                }
                            }
                            DrivePassphraseMode.RESTORE_PICKED -> {
                                if (targetUri != null) {
                                    viewModel.restoreFromDriveUri(targetUri, pass, rememberAsLinked = true)
                                }
                            }
                            DrivePassphraseMode.RESTORE_LINKED -> {
                                viewModel.restoreFromLinkedDrive(passphraseOverride = pass)
                            }
                        }
                    },
                    enabled = if (isBackup) passphraseInput.length >= 4 else passphraseInput.isNotEmpty(),
                    modifier = Modifier.testTag("drive_passphrase_confirm_button")
                ) {
                    Text(if (isBackup) "Save & Back Up" else "Restore Now")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        passphraseMode = null
                        pendingUri = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
