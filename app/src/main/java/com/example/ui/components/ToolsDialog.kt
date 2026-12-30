package com.example.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.drive.GoogleDriveBackupManager
import com.example.data.repository.BillRepository
import com.example.ui.BillUiState
import com.example.ui.DriveBackupUiState
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ToolsTabContent(
    state: BillUiState,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onGetExcelCsv: () -> String,
    onGetJsonBackup: () -> String,
    onGetJsonBackupFromDb: (suspend () -> String)? = null,
    onRestoreJson: (String) -> Unit,
    onFactoryReset: () -> Unit,
    driveState: DriveBackupUiState = DriveBackupUiState(),
    onConnectGoogleDrive: (Activity?, (IntentSender) -> Unit) -> Unit = { _, _ -> },
    onDriveConsentResult: (Activity?, Intent?) -> Unit = { _, _ -> },
    onDriveConsentCancelled: () -> Unit = {},
    onDisconnectGoogleDrive: () -> Unit = {},
    onToggleDriveAutoSync: () -> Unit = {},
    onSyncDriveNow: (Activity?, (IntentSender) -> Unit) -> Unit = { _, _ -> },
    onFetchDriveRestore: (Activity?, (IntentSender) -> Unit) -> Unit = { _, _ -> },
    onPrepareRestoreChoiceFromJson: (String, String) -> Unit = { _, _ -> },
    onConfirmDriveRestore: (BillRepository.RestoreMode) -> Unit = {},
    onDismissDriveRestoreDialog: () -> Unit = {},
    showGoogleDriveSection: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    var showResetConfirm by remember { mutableStateOf(false) }
    var showBackupOptionsDialog by remember { mutableStateOf(false) }
    var showPasteJsonDialog by remember { mutableStateOf(false) }
    var pastedJsonText by remember { mutableStateOf("") }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onDriveConsentResult(activity, result.data)
        } else {
            onDriveConsentCancelled()
        }
    }

    val launchDriveConsent: (IntentSender) -> Unit = { sender ->
        driveConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        onGetJsonBackupFromDb?.invoke() ?: onGetJsonBackup()
                    }
                    if (json.isBlank()) {
                        Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    writeUtf8ToUri(context, uri, json)
                    Toast.makeText(context, strings.backupSavedToast, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Save failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val drivePickerRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val (fileName, content) = withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri) ?: "Device / Google Drive File"
                        name to readTextSmartFromUri(context, uri)
                    }
                    if (content.isNotBlank()) {
                        onPrepareRestoreChoiceFromJson(content, fileName)
                    } else {
                        Toast.makeText(context, strings.restoreEmptyFileToast, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Error reading file: ${e.localizedMessage ?: e.javaClass.simpleName}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val (fileName, content) = withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri) ?: "Backup JSON File"
                        name to readTextSmartFromUri(context, uri)
                    }
                    if (content.isNotBlank()) {
                        if (showGoogleDriveSection) {
                            onPrepareRestoreChoiceFromJson(content, fileName)
                        } else {
                            onRestoreJson(content)
                        }
                    } else {
                        Toast.makeText(context, strings.restoreEmptyFileToast, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Error reading file: ${e.localizedMessage ?: e.javaClass.simpleName}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tools_tab_content")
    ) {
        // Grouped Appearance & Language Settings Card
        FintechCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = 0.dp
        ) {
            // Theme Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = if (isDark) R.drawable.ic_dark_mode else R.drawable.ic_light_mode),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isDark) strings.themeModeDarkTitle else strings.themeModeLightTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.themeModeDesc,
                            fontSize = 11.sp,
                            color = appColors.textSecondary
                        )
                    }
                }

                Switch(
                    checked = isDark,
                    onCheckedChange = { onToggleTheme() },
                    modifier = Modifier.testTag("tools_theme_switch")
                )
            }

            HorizontalDivider(thickness = 1.dp, color = appColors.rowDivider)

            // Language Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (strings.language == AppLanguage.BN) "বাং" else "EN",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.languageCardTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.languageCardDesc,
                            fontSize = 11.sp,
                            color = appColors.textSecondary
                        )
                    }
                }

                OutlinedButton(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("tools_language_button")
                ) {
                    Text(
                        text = strings.languageToggleToLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (showGoogleDriveSection) {
            GoogleDriveBackupCard(
                driveState = driveState,
                storedBillsCount = state.allStoredBills.size,
                onConnectClick = { onConnectGoogleDrive(activity, launchDriveConsent) },
                onSwitchAccountClick = { onConnectGoogleDrive(activity, launchDriveConsent) },
                onDisconnectClick = onDisconnectGoogleDrive,
                onToggleAutoSync = onToggleDriveAutoSync,
                onBackupNowClick = {
                    if (state.allStoredBills.isEmpty()) {
                        Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                    } else {
                        onSyncDriveNow(activity, launchDriveConsent)
                    }
                },
                onRestoreFromDriveClick = { onFetchDriveRestore(activity, launchDriveConsent) },
                onDevicePickerSaveClick = {
                    if (state.allStoredBills.isEmpty()) {
                        Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                    } else {
                        saveJsonLauncher.launch(GoogleDriveBackupManager.BACKUP_FILE_NAME)
                    }
                },
                onDevicePickerRestoreClick = {
                    drivePickerRestoreLauncher.launch(
                        arrayOf("application/json", "text/json", "text/plain", "application/octet-stream", "*/*")
                    )
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Data & Backup Card
        FintechCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = 16.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = strings.toolsTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.toolsSubtitle,
                        fontSize = 11.sp,
                        color = appColors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Excel / CSV
            ToolActionCard(
                title = strings.excelCardTitle,
                desc = strings.excelCardDesc,
                iconResId = R.drawable.ic_table_chart,
                accentColor = appColors.emeraldAccent,
                bgContainer = appColors.emeraldContainer,
                onClick = {
                    val csv = onGetExcelCsv()
                    if (csv.isEmpty() || state.totalBillsCount == 0) {
                        Toast.makeText(context, strings.noExportDataToast, Toast.LENGTH_SHORT).show()
                    } else {
                        shareTextFile(context, "Daily_Report.csv", csv, "text/csv")
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2. JSON Backup
            ToolActionCard(
                title = strings.jsonBackupTitle,
                desc = strings.jsonBackupDesc,
                iconResId = R.drawable.ic_file_upload,
                accentColor = appColors.amberAccent,
                bgContainer = appColors.amberContainer,
                onClick = {
                    if (state.allStoredBills.isEmpty()) {
                        Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                    } else {
                        showBackupOptionsDialog = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Restore JSON
            ToolActionCard(
                title = strings.jsonRestoreTitle,
                desc = strings.jsonRestoreDesc,
                iconResId = R.drawable.ic_backup_restore,
                accentColor = MaterialTheme.colorScheme.primary,
                bgContainer = MaterialTheme.colorScheme.primaryContainer,
                onClick = { showPasteJsonDialog = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Factory Reset / New Month
            Button(
                onClick = { showResetConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("factory_reset_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                )
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.factoryResetBtn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(strings.factoryResetDialogTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            text = { Text(strings.factoryResetDialogBody) },
            confirmButton = {
                Button(
                    onClick = {
                        onFactoryReset()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.factoryResetConfirmBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    if (showBackupOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showBackupOptionsDialog = false },
            title = { Text(strings.backupDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.backupDialogSubtitle, fontSize = 13.sp, color = appColors.textSecondary)

                    Button(
                        onClick = {
                            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            showBackupOptionsDialog = false
                            saveJsonLauncher.launch("bill_backup_$dateStamp.json")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("backup_save_device_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = appColors.emeraldAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_file_download), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupSaveFileBtn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            showBackupOptionsDialog = false
                            coroutineScope.launch {
                                try {
                                    val json = withContext(Dispatchers.IO) {
                                        onGetJsonBackupFromDb?.invoke() ?: onGetJsonBackup()
                                    }
                                    if (json.isNotBlank()) {
                                        shareTextFileAsync(
                                            context = context,
                                            fileName = "bill_backup_$dateStamp.json",
                                            content = json,
                                            mimeType = "application/json",
                                            tooLargeMessage = strings.backupCopyTooLargeToast
                                        )
                                    } else {
                                        Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Share failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("backup_share_file_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, appColors.cardBorder)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_file_upload), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupShareFileBtn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            showBackupOptionsDialog = false
                            coroutineScope.launch {
                                try {
                                    val json = withContext(Dispatchers.IO) {
                                        onGetJsonBackupFromDb?.invoke() ?: onGetJsonBackup()
                                    }
                                    when {
                                        json.isBlank() -> {
                                            Toast.makeText(context, strings.noBackupDataToast, Toast.LENGTH_SHORT).show()
                                        }
                                        json.toByteArray(Charsets.UTF_8).size > MAX_CLIPBOARD_JSON_BYTES -> {
                                            Toast.makeText(context, strings.backupCopyTooLargeToast, Toast.LENGTH_LONG).show()
                                        }
                                        else -> {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("bill_backup.json", json))
                                            Toast.makeText(context, strings.backupCopiedToast, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } catch (_: Exception) {
                                    Toast.makeText(context, strings.backupCopyTooLargeToast, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("backup_copy_text_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, appColors.cardBorder)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_content_copy), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupCopyTextBtn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBackupOptionsDialog = false }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    if (showPasteJsonDialog) {
        AlertDialog(
            onDismissRequest = { showPasteJsonDialog = false },
            title = { Text(strings.restoreDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(strings.restoreDialogSubtitle, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf("application/json", "text/json", "text/plain", "application/octet-stream", "*/*")
                            )
                            showPasteJsonDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_file_download), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.restorePickFileBtn)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(strings.restoreOrPasteLabel, fontSize = 12.sp, color = appColors.textSecondary)
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = pastedJsonText,
                        onValueChange = { pastedJsonText = it },
                        placeholder = { Text("[{\"acc\": \"1234567890123\", \"amount\": 500, ...}]") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        shape = RoundedCornerShape(10.dp),
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pastedJsonText.isNotBlank()) {
                            val payload = pastedJsonText
                            pastedJsonText = ""
                            showPasteJsonDialog = false
                            if (showGoogleDriveSection) {
                                onPrepareRestoreChoiceFromJson(payload, "Pasted JSON Text")
                            } else {
                                onRestoreJson(payload)
                            }
                        } else {
                            Toast.makeText(context, strings.pasteJsonToast, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text(strings.restoreImportBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteJsonDialog = false }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    driveState.pendingRestorePreview?.let { preview ->
        DriveRestoreChoiceDialog(
            preview = preview,
            isApplying = driveState.isApplyingRestore,
            onConfirm = onConfirmDriveRestore,
            onDismiss = onDismissDriveRestoreDialog
        )
    }
}

@Composable
fun ToolsDialog(
    state: BillUiState,
    onGetExcelCsv: () -> String,
    onGetJsonBackup: () -> String,
    onRestoreJson: (String) -> Unit,
    onFactoryReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val appColors = MaterialTheme.appColors
    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag("tools_dialog"),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }
            ToolsTabContent(
                state = state,
                isDark = appColors.isDark,
                onToggleTheme = {},
                onToggleLanguage = {},
                onGetExcelCsv = onGetExcelCsv,
                onGetJsonBackup = onGetJsonBackup,
                onRestoreJson = {
                    onRestoreJson(it)
                    onDismiss()
                },
                onFactoryReset = {
                    onFactoryReset()
                    onDismiss()
                },
                showGoogleDriveSection = false
            )
        }
    }
}

@Composable
private fun ToolActionCard(
    title: String,
    desc: String,
    iconResId: Int,
    accentColor: Color,
    bgContainer: Color,
    onClick: () -> Unit
) {
    val appColors = MaterialTheme.appColors
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(appColors.subtleSurface)
            .border(BorderStroke(1.dp, appColors.cardBorder), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconResId),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = desc,
                    fontSize = 11.sp,
                    color = appColors.textSecondary
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = appColors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private const val MAX_CLIPBOARD_JSON_BYTES = 250_000

private suspend fun writeUtf8ToUri(context: Context, uri: Uri, content: String) =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bytes = content.toByteArray(Charsets.UTF_8)
        val modes = listOf("wt", "w", null)
        var lastError: Exception? = null
        for (mode in modes) {
            try {
                val stream = if (mode != null) {
                    resolver.openOutputStream(uri, mode)
                } else {
                    resolver.openOutputStream(uri)
                }
                if (stream != null) {
                    stream.use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    return@withContext
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to write to the selected file location")
    }

private suspend fun readTextSmartFromUri(context: Context, uri: Uri): String =
    withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to open the selected file")
        if (bytes.isEmpty()) return@withContext ""
        return@withContext when {
            bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
    }

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

private suspend fun shareTextFileAsync(
    context: Context,
    fileName: String,
    content: String,
    mimeType: String,
    tooLargeMessage: String
) {
    val uri = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    try {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val shareIntent = Intent.createChooser(sendIntent, "Export $fileName").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(shareIntent)
    } catch (_: Exception) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                clipData = ClipData.newRawUri(fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Export $fileName").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(shareIntent)
        } catch (_: Exception) {
            if (content.toByteArray(Charsets.UTF_8).size > MAX_CLIPBOARD_JSON_BYTES) {
                Toast.makeText(context, tooLargeMessage, Toast.LENGTH_LONG).show()
            } else {
                try {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(fileName, content))
                    Toast.makeText(context, "$fileName copied to clipboard", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(context, tooLargeMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}

private fun shareTextFile(context: Context, fileName: String, content: String, mimeType: String) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val shareIntent = Intent.createChooser(sendIntent, "Export $fileName").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(shareIntent)
    } catch (_: Exception) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                putExtra(Intent.EXTRA_TEXT, content)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Export $fileName"))
        } catch (_: Exception) {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(fileName, content))
                Toast.makeText(context, "$fileName copied to clipboard", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to share $fileName", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
