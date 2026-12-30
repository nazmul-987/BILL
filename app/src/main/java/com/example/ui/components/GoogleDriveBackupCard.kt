package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.drive.GoogleDriveBackupManager
import com.example.data.repository.BillRepository
import com.example.ui.DriveBackupUiState
import com.example.ui.DriveRestorePreviewUi
import com.example.ui.DriveSyncStatus
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveBackupCard(
    driveState: DriveBackupUiState,
    storedBillsCount: Int,
    onConnectClick: () -> Unit,
    onSwitchAccountClick: () -> Unit = onConnectClick,
    onDisconnectClick: () -> Unit,
    onToggleAutoSync: () -> Unit,
    onBackupNowClick: () -> Unit,
    onRestoreFromDriveClick: () -> Unit,
    onDevicePickerSaveClick: () -> Unit,
    onDevicePickerRestoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    val isBusy = driveState.status == DriveSyncStatus.AUTHORIZING ||
        driveState.status == DriveSyncStatus.SYNCING ||
        driveState.status == DriveSyncStatus.RESTORING

    val (badgeLabel, badgeTextColor, badgeBgColor) = when (driveState.status) {
        DriveSyncStatus.DISCONNECTED -> Triple(
            strings.driveBadgeDisconnected,
            appColors.textSecondary,
            appColors.subtleSurface
        )
        DriveSyncStatus.IDLE -> Triple(
            strings.driveBadgeSynced,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        DriveSyncStatus.AUTHORIZING,
        DriveSyncStatus.SYNCING -> Triple(
            strings.driveBadgeSyncing,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        DriveSyncStatus.RESTORING -> Triple(
            strings.driveBadgeRestoring,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        DriveSyncStatus.SYNCED -> Triple(
            strings.driveBadgeSynced,
            appColors.emeraldAccent,
            appColors.emeraldContainer
        )
        DriveSyncStatus.OFFLINE_PENDING -> Triple(
            strings.driveBadgeOfflinePending,
            appColors.amberAccent,
            appColors.amberContainer
        )
        DriveSyncStatus.ERROR -> Triple(
            strings.driveBadgeError,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer
        )
    }

    val headerIconRes = when (driveState.status) {
        DriveSyncStatus.DISCONNECTED,
        DriveSyncStatus.OFFLINE_PENDING,
        DriveSyncStatus.ERROR -> R.drawable.ic_cloud_off
        DriveSyncStatus.SYNCED -> R.drawable.ic_cloud_done
        else -> R.drawable.ic_cloud_sync
    }

    FintechCard(
        modifier = modifier.testTag("google_drive_backup_card"),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Compact Card Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = headerIconRes),
                            contentDescription = strings.driveCardTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = strings.driveCardTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.driveCardSubtitle,
                            fontSize = 11.sp,
                            color = appColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(badgeBgColor)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!driveState.isConnected) {
                // Disconnected State -> Sleek Primary Connect Button
                Button(
                    onClick = onConnectClick,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("drive_connect_button"),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    if (driveState.status == DriveSyncStatus.AUTHORIZING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_cloud_sync),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = strings.driveConnectBtn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                // Connected Account & Single Backup File Metadata Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(appColors.subtleSurface)
                        .border(BorderStroke(1.dp, appColors.cardBorder), RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = driveState.connectedEmail.ifBlank { "Google Account" },
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onSwitchAccountClick,
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("drive_switch_account_button")
                            ) {
                                Text(
                                    text = strings.driveSwitchAccountBtn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(
                                onClick = onDisconnectClick,
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("drive_disconnect_button")
                            ) {
                                Text(
                                    text = strings.driveDisconnectBtn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = appColors.rowDivider)

                    Text(
                        text = "$storedBillsCount ${strings.billsUnit} • ${strings.driveLastSyncedPrefix} ${formatSyncMillis(driveState.lastSyncedAtMillis, strings.driveNeverSyncedLabel)}",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 11.sp,
                        color = appColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Compact Auto-Sync Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = strings.driveAutoSyncTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.driveAutoSyncDesc,
                            fontSize = 11.sp,
                            color = appColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = driveState.autoSyncEnabled,
                        onCheckedChange = { onToggleAutoSync() },
                        modifier = Modifier.testTag("drive_auto_sync_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Primary Backup Now & Restore from Drive Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBackupNowClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drive_backup_now_button"),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        if (driveState.status == DriveSyncStatus.SYNCING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_file_upload),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = strings.driveBackupNowBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onRestoreFromDriveClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drive_restore_button"),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        if (driveState.status == DriveSyncStatus.RESTORING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_backup_restore),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = strings.driveRestoreBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!driveState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = driveState.errorMessage,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (driveState.showConfigHint) {
                        val sha1 = remember(context) { getAppSigningSha1(context) }
                        Text(
                            text = strings.driveConfigHintPrefix,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "Package: ${context.packageName}" + if (sha1 != null) "\nSHA-1: $sha1" else "",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(
                            onClick = {
                                val info = buildString {
                                    append("Package: ${context.packageName}")
                                    if (sha1 != null) append("\nSHA-1: $sha1")
                                }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("App OAuth Info", info))
                                Toast.makeText(context, strings.driveFingerprintCopiedToast, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.35f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("drive_copy_fingerprint_button")
                        ) {
                            Text(
                                text = strings.driveCopyFingerprintBtn,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // Sleek compact docked quick-action footer for Phone's Drive Picker
        HorizontalDivider(thickness = 1.dp, color = appColors.rowDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(appColors.subtleSurface),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onDevicePickerSaveClick)
                    .padding(horizontal = 10.dp)
                    .testTag("drive_device_save_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_file_upload),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.driveDevicePickerFallbackBtn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(appColors.rowDivider)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(onClick = onDevicePickerRestoreClick)
                    .padding(horizontal = 10.dp)
                    .testTag("drive_device_restore_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_backup_restore),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.driveDeviceRestoreFallbackBtn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DriveRestoreChoiceDialog(
    preview: DriveRestorePreviewUi,
    isApplying: Boolean,
    onConfirm: (BillRepository.RestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    var selectedMode by remember(preview) { mutableStateOf(BillRepository.RestoreMode.MERGE_NO_DUPLICATES) }

    AlertDialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        title = {
            Text(
                text = strings.driveRestoreChoiceTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.driveRestoreChoiceSubtitle,
                    fontSize = 12.sp,
                    color = appColors.textSecondary
                )

                // Cloud Backup Summary Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(appColors.subtleSurface)
                        .border(BorderStroke(1.dp, appColors.cardBorder), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = preview.sourceLabel,
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!preview.modifiedTimeDisplay.isNullOrBlank()) {
                        Text(
                            text = "${strings.driveLastSyncedPrefix} ${preview.modifiedTimeDisplay}",
                            fontSize = 11.sp,
                            color = appColors.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.driveRestorePreviewPaidLabel} ${preview.paidCount} (${"৳" + formatCurrency(preview.totalPaidAmount)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${strings.driveRestorePreviewPendingLabel} ${preview.pendingCount} (${"৳" + formatCurrency(preview.totalPendingAmount)})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = appColors.amberAccent
                    )
                }

                // Option 1: Merge without duplicates
                RestoreModeOptionCard(
                    title = strings.driveRestoreMergeTitle,
                    description = strings.driveRestoreMergeDesc,
                    selected = selectedMode == BillRepository.RestoreMode.MERGE_NO_DUPLICATES,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { if (!isApplying) selectedMode = BillRepository.RestoreMode.MERGE_NO_DUPLICATES },
                    testTag = "drive_restore_option_merge"
                )

                // Option 2: Replace local database
                RestoreModeOptionCard(
                    title = strings.driveRestoreReplaceTitle,
                    description = strings.driveRestoreReplaceDesc,
                    selected = selectedMode == BillRepository.RestoreMode.REPLACE_LOCAL,
                    accentColor = MaterialTheme.colorScheme.error,
                    onClick = { if (!isApplying) selectedMode = BillRepository.RestoreMode.REPLACE_LOCAL },
                    testTag = "drive_restore_option_replace"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                enabled = !isApplying,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("drive_restore_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedMode == BillRepository.RestoreMode.REPLACE_LOCAL) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isApplying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(strings.driveRestoreConfirmBtn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isApplying,
                modifier = Modifier.height(48.dp)
            ) {
                Text(strings.cancelBtn)
            }
        }
    )
}

@Composable
private fun RestoreModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val appColors = MaterialTheme.appColors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.08f) else appColors.subtleSurface)
            .border(
                BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else appColors.cardBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = appColors.textSecondary
            )
        }
    }
}

private fun formatSyncMillis(millis: Long, fallback: String): String {
    if (millis <= 0L) return fallback
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
}

@Suppress("DEPRECATION")
private fun getAppSigningSha1(context: Context): String? {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            val sig = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo.signingCertificateHistory.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    } catch (_: Exception) {
        null
    }
}
