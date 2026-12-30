package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.example.data.drive.GoogleDriveBackupManager
import com.example.data.model.BillEntity
import com.example.data.repository.BillRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val KEY_DRIVE_CONNECTED = "drive_connected"
private const val KEY_DRIVE_EMAIL = "drive_connected_email"
private const val KEY_DRIVE_FILE_ID = "drive_file_id"
private const val KEY_DRIVE_AUTO_SYNC = "drive_auto_sync"
private const val KEY_DRIVE_LAST_SYNC = "drive_last_sync_at"
private const val KEY_DRIVE_REMOTE_MODIFIED = "drive_remote_modified"
private const val KEY_DRIVE_DIRTY_PENDING = "drive_dirty_pending"
private const val AUTO_SYNC_DEBOUNCE_MS = 2500L

enum class DriveSyncStatus {
    DISCONNECTED,
    IDLE,
    AUTHORIZING,
    SYNCING,
    RESTORING,
    SYNCED,
    OFFLINE_PENDING,
    ERROR
}

@Immutable
data class DriveRestorePreviewUi(
    val sourceLabel: String,
    val modifiedTimeDisplay: String?,
    val paidCount: Int,
    val pendingCount: Int,
    val totalPaidAmount: Double,
    val totalPendingAmount: Double,
    val bills: List<BillEntity>
)

@Immutable
data class DriveBackupUiState(
    val isConnected: Boolean = false,
    val connectedEmail: String = "",
    val autoSyncEnabled: Boolean = true,
    val status: DriveSyncStatus = DriveSyncStatus.DISCONNECTED,
    val lastSyncedAtMillis: Long = 0L,
    val remoteModifiedTime: String? = null,
    val driveFileId: String? = null,
    val hasPendingLocalChanges: Boolean = false,
    val errorMessage: String? = null,
    val showConfigHint: Boolean = false,
    val pendingRestorePreview: DriveRestorePreviewUi? = null,
    val isApplyingRestore: Boolean = false
)

private enum class PendingDriveAuthAction {
    CONNECT,
    SYNC_NOW,
    RESTORE
}

class DriveSyncCoordinator(
    private val application: Application,
    private val prefs: SharedPreferences,
    private val repository: BillRepository,
    private val scope: CoroutineScope,
    private val isEnProvider: () -> Boolean,
    private val onMessage: (String) -> Unit
) {
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<DriveBackupUiState> = _state.asStateFlow()

    private var autoSyncJob: Job? = null
    private var pendingAuthAction: PendingDriveAuthAction = PendingDriveAuthAction.CONNECT
    private var pendingPickedEmail: String? = null

    private val isEn: Boolean
        get() = isEnProvider()

    private fun loadInitialState(): DriveBackupUiState {
        val connected = prefs.getBoolean(KEY_DRIVE_CONNECTED, false)
        val email = prefs.getString(KEY_DRIVE_EMAIL, "").orEmpty()
        val fileId = prefs.getString(KEY_DRIVE_FILE_ID, null)
        val autoSync = prefs.getBoolean(KEY_DRIVE_AUTO_SYNC, true)
        val lastSync = prefs.getLong(KEY_DRIVE_LAST_SYNC, 0L)
        val remoteModified = prefs.getString(KEY_DRIVE_REMOTE_MODIFIED, null)
        val dirty = prefs.getBoolean(KEY_DRIVE_DIRTY_PENDING, false)

        val initialStatus = when {
            !connected -> DriveSyncStatus.DISCONNECTED
            dirty -> DriveSyncStatus.OFFLINE_PENDING
            lastSync > 0L -> DriveSyncStatus.SYNCED
            else -> DriveSyncStatus.IDLE
        }

        return DriveBackupUiState(
            isConnected = connected,
            connectedEmail = email,
            autoSyncEnabled = autoSync,
            status = initialStatus,
            lastSyncedAtMillis = lastSync,
            remoteModifiedTime = remoteModified,
            driveFileId = fileId,
            hasPendingLocalChanges = dirty
        )
    }

    fun flushPendingIfReady() {
        val current = _state.value
        if (current.isConnected && current.autoSyncEnabled && current.hasPendingLocalChanges) {
            scheduleDebouncedAutoSync(delayMs = 800L)
        }
    }

    fun markDirtyAndScheduleAutoSync() {
        prefs.edit().putBoolean(KEY_DRIVE_DIRTY_PENDING, true).apply()
        val current = _state.value
        if (!current.isConnected) {
            _state.update { it.copy(hasPendingLocalChanges = true) }
            return
        }
        _state.update {
            it.copy(
                hasPendingLocalChanges = true,
                status = if (it.autoSyncEnabled) DriveSyncStatus.IDLE else it.status
            )
        }
        if (current.autoSyncEnabled) {
            scheduleDebouncedAutoSync(delayMs = AUTO_SYNC_DEBOUNCE_MS)
        }
    }

    private fun scheduleDebouncedAutoSync(delayMs: Long) {
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(delayMs)
            val current = _state.value
            if (!current.isConnected || !current.autoSyncEnabled) return@launch
            if (!GoogleDriveBackupManager.isOnline(application)) {
                _state.update { it.copy(status = DriveSyncStatus.OFFLINE_PENDING) }
                return@launch
            }
            executeUpload(activity = null, silentBackground = true, onNeedConsentIntent = null)
        }
    }

    fun toggleAutoSync() {
        val next = !_state.value.autoSyncEnabled
        prefs.edit().putBoolean(KEY_DRIVE_AUTO_SYNC, next).apply()
        _state.update { it.copy(autoSyncEnabled = next) }
        if (next && _state.value.isConnected && _state.value.hasPendingLocalChanges) {
            scheduleDebouncedAutoSync(delayMs = 500L)
        }
    }

    fun connectGoogleDrive(
        activity: Activity?,
        onNeedConsentIntent: (IntentSender) -> Unit
    ) {
        pendingAuthAction = PendingDriveAuthAction.CONNECT
        pendingPickedEmail = null
        scope.launch {
            _state.update {
                it.copy(
                    status = DriveSyncStatus.AUTHORIZING,
                    errorMessage = null,
                    showConfigHint = false
                )
            }

            if (activity != null) {
                when (val pick = GoogleDriveBackupManager.signInWithGoogleAccount(activity)) {
                    is GoogleDriveBackupManager.GoogleAccountPickResult.Selected -> {
                        pendingPickedEmail = pick.email
                    }
                    is GoogleDriveBackupManager.GoogleAccountPickResult.Cancelled -> {
                        pendingPickedEmail = null
                        _state.update {
                            it.copy(
                                status = if (it.isConnected) {
                                    if (it.lastSyncedAtMillis > 0L) DriveSyncStatus.SYNCED else DriveSyncStatus.IDLE
                                } else {
                                    DriveSyncStatus.DISCONNECTED
                                },
                                errorMessage = null,
                                showConfigHint = false
                            )
                        }
                        return@launch
                    }
                    is GoogleDriveBackupManager.GoogleAccountPickResult.FallbackToAuthClient -> {
                        // Proceed directly to AuthorizationClient (handles devices without Credential Manager accounts)
                    }
                }
            }

            val authContext = activity ?: application
            when (
                val auth = GoogleDriveBackupManager.checkOrRequestAuthorization(
                    context = authContext,
                    targetAccountEmail = pendingPickedEmail,
                    fallbackEmail = pendingPickedEmail
                )
            ) {
                is GoogleDriveBackupManager.DriveAuthCheckResult.Authorized -> {
                    val resolved = auth.email ?: pendingPickedEmail
                    pendingPickedEmail = null
                    handleAuthorizedSuccess(auth.accessToken, resolved, PendingDriveAuthAction.CONNECT)
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.NeedsResolution -> {
                    onNeedConsentIntent(auth.intentSender)
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.Error -> {
                    pendingPickedEmail = null
                    _state.update {
                        it.copy(
                            status = if (it.isConnected) DriveSyncStatus.ERROR else DriveSyncStatus.DISCONNECTED,
                            errorMessage = auth.message,
                            showConfigHint = auth.isDeveloperConfigError
                        )
                    }
                    onMessage(auth.message)
                }
            }
        }
    }

    fun handleConsentResult(activity: Activity?, data: Intent?) {
        val fallbackEmail = pendingPickedEmail
        pendingPickedEmail = null
        scope.launch {
            val authContext = activity ?: application
            when (
                val result = GoogleDriveBackupManager.parseAuthorizationResultFromIntent(
                    context = authContext,
                    data = data,
                    fallbackEmail = fallbackEmail
                )
            ) {
                is GoogleDriveBackupManager.DriveAuthCheckResult.Authorized -> {
                    handleAuthorizedSuccess(result.accessToken, result.email, pendingAuthAction)
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.NeedsResolution -> {
                    _state.update {
                        it.copy(
                            status = if (it.isConnected) DriveSyncStatus.ERROR else DriveSyncStatus.DISCONNECTED,
                            errorMessage = if (isEn) "Additional Google consent required." else "অতিরিক্ত Google অনুমতি প্রয়োজন।"
                        )
                    }
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.Error -> {
                    _state.update {
                        it.copy(
                            status = if (it.isConnected) DriveSyncStatus.ERROR else DriveSyncStatus.DISCONNECTED,
                            errorMessage = result.message,
                            showConfigHint = result.isDeveloperConfigError
                        )
                    }
                    onMessage(result.message)
                }
            }
        }
    }

    fun handleConsentCancelled() {
        val attemptedEmail = pendingPickedEmail?.takeIf { it.isNotBlank() }
        pendingPickedEmail = null
        val hintMessage = if (attemptedEmail != null) {
            if (isEn) {
                "Could not authorize $attemptedEmail. While OAuth is in Testing mode, add other Gmail accounts under OAuth Test Users in Google Cloud, or use the Phone's Drive buttons below."
            } else {
                "$attemptedEmail যুক্ত করা যায়নি। OAuth Testing মোডে থাকলে অন্য Gmail যোগ করতে Google Cloud-এ Test User দিন, অথবা নিচের 'ফোনের Drive' বাটন ব্যবহার করুন।"
            }
        } else {
            null
        }
        _state.update {
            it.copy(
                status = if (it.isConnected) {
                    if (it.lastSyncedAtMillis > 0L) DriveSyncStatus.SYNCED else DriveSyncStatus.IDLE
                } else {
                    DriveSyncStatus.DISCONNECTED
                },
                errorMessage = hintMessage
            )
        }
    }

    private suspend fun handleAuthorizedSuccess(
        accessToken: String,
        email: String?,
        action: PendingDriveAuthAction
    ) {
        val previousEmail = _state.value.connectedEmail
        val resolvedEmail = email?.takeIf { it.isNotBlank() } ?: previousEmail
        val switchedAccount = previousEmail.isNotBlank() &&
            resolvedEmail.isNotBlank() &&
            !previousEmail.equals(resolvedEmail, ignoreCase = true)

        prefs.edit().apply {
            putBoolean(KEY_DRIVE_CONNECTED, true)
            putString(KEY_DRIVE_EMAIL, resolvedEmail)
            if (switchedAccount) {
                remove(KEY_DRIVE_FILE_ID)
                remove(KEY_DRIVE_REMOTE_MODIFIED)
                remove(KEY_DRIVE_LAST_SYNC)
            }
        }.apply()

        _state.update {
            it.copy(
                isConnected = true,
                connectedEmail = resolvedEmail,
                driveFileId = if (switchedAccount) null else it.driveFileId,
                remoteModifiedTime = if (switchedAccount) null else it.remoteModifiedTime,
                lastSyncedAtMillis = if (switchedAccount) 0L else it.lastSyncedAtMillis,
                status = DriveSyncStatus.IDLE,
                errorMessage = null,
                showConfigHint = false
            )
        }

        when (action) {
            PendingDriveAuthAction.CONNECT -> {
                onMessage(
                    if (isEn) "Google Drive connected!" else "Google Drive সফলভাবে যুক্ত হয়েছে!"
                )
                val snapshot = withContext(Dispatchers.IO) { repository.getAllBillsSnapshot() }
                if (snapshot.isNotEmpty()) {
                    executeUploadWithToken(accessToken, snapshot, silentBackground = false)
                } else {
                    // Fresh phone? Check if an existing single backup exists on Drive!
                    val existing = runCatching {
                        GoogleDriveBackupManager.findSingleBackupFile(accessToken)
                    }.getOrNull()
                    if (existing != null) {
                        prefs.edit()
                            .putString(KEY_DRIVE_FILE_ID, existing.fileId)
                            .putString(KEY_DRIVE_REMOTE_MODIFIED, existing.modifiedTime)
                            .apply()
                        _state.update {
                            it.copy(
                                driveFileId = existing.fileId,
                                remoteModifiedTime = existing.modifiedTime,
                                status = DriveSyncStatus.SYNCED
                            )
                        }
                    }
                }
            }
            PendingDriveAuthAction.SYNC_NOW -> {
                val snapshot = withContext(Dispatchers.IO) { repository.getAllBillsSnapshot() }
                executeUploadWithToken(accessToken, snapshot, silentBackground = false)
            }
            PendingDriveAuthAction.RESTORE -> {
                executeDownloadWithToken(accessToken)
            }
        }
    }

    fun syncNow(
        activity: Activity?,
        onNeedConsentIntent: (IntentSender) -> Unit
    ) {
        pendingAuthAction = PendingDriveAuthAction.SYNC_NOW
        scope.launch {
            if (!GoogleDriveBackupManager.isOnline(application)) {
                _state.update { it.copy(status = DriveSyncStatus.OFFLINE_PENDING) }
                onMessage(
                    if (isEn) "No internet connection. Changes queued for sync."
                    else "ইন্টারনেট নেই। অনলাইন হলেই ড্রাইভে সিঙ্ক হয়ে যাবে।"
                )
                return@launch
            }
            executeUpload(
                activity = activity,
                silentBackground = false,
                onNeedConsentIntent = onNeedConsentIntent
            )
        }
    }

    private suspend fun executeUpload(
        activity: Activity?,
        silentBackground: Boolean,
        onNeedConsentIntent: ((IntentSender) -> Unit)?
    ) {
        _state.update { it.copy(status = DriveSyncStatus.SYNCING, errorMessage = null) }
        val authContext = activity ?: application
        val currentEmail = _state.value.connectedEmail.takeIf { it.isNotBlank() }
        when (
            val auth = GoogleDriveBackupManager.checkOrRequestAuthorization(
                context = authContext,
                targetAccountEmail = currentEmail,
                fallbackEmail = currentEmail
            )
        ) {
            is GoogleDriveBackupManager.DriveAuthCheckResult.Authorized -> {
                val email = auth.email?.takeIf { it.isNotBlank() } ?: _state.value.connectedEmail
                if (email != _state.value.connectedEmail) {
                    prefs.edit().putString(KEY_DRIVE_EMAIL, email).apply()
                    _state.update { it.copy(connectedEmail = email) }
                }
                val snapshot = withContext(Dispatchers.IO) { repository.getAllBillsSnapshot() }
                executeUploadWithToken(auth.accessToken, snapshot, silentBackground)
            }
            is GoogleDriveBackupManager.DriveAuthCheckResult.NeedsResolution -> {
                if (!silentBackground && onNeedConsentIntent != null) {
                    pendingAuthAction = PendingDriveAuthAction.SYNC_NOW
                    onNeedConsentIntent(auth.intentSender)
                } else {
                    _state.update {
                        it.copy(
                            status = DriveSyncStatus.ERROR,
                            errorMessage = if (isEn) {
                                "Google Drive re-authorization required."
                            } else {
                                "Google Drive পুনরায় অনুমোদন প্রয়োজন।"
                            }
                        )
                    }
                }
            }
            is GoogleDriveBackupManager.DriveAuthCheckResult.Error -> {
                _state.update {
                    it.copy(
                        status = if (GoogleDriveBackupManager.isOnline(application)) {
                            DriveSyncStatus.ERROR
                        } else {
                            DriveSyncStatus.OFFLINE_PENDING
                        },
                        errorMessage = auth.message,
                        showConfigHint = auth.isDeveloperConfigError
                    )
                }
                if (!silentBackground) {
                    onMessage(auth.message)
                }
            }
        }
    }

    private suspend fun executeUploadWithToken(
        accessToken: String,
        snapshot: List<BillEntity>,
        silentBackground: Boolean
    ) {
        try {
            _state.update { it.copy(status = DriveSyncStatus.SYNCING, errorMessage = null) }
            val json = withContext(Dispatchers.Default) {
                repository.exportToJson(snapshot)
            }
            val result = GoogleDriveBackupManager.uploadOrUpdateSingleBackup(
                accessToken = accessToken,
                existingFileId = _state.value.driveFileId,
                jsonContent = json
            )
            prefs.edit()
                .putString(KEY_DRIVE_FILE_ID, result.fileId)
                .putLong(KEY_DRIVE_LAST_SYNC, result.uploadedAtMillis)
                .putString(KEY_DRIVE_REMOTE_MODIFIED, result.modifiedTime)
                .putBoolean(KEY_DRIVE_DIRTY_PENDING, false)
                .apply()

            _state.update {
                it.copy(
                    driveFileId = result.fileId,
                    lastSyncedAtMillis = result.uploadedAtMillis,
                    remoteModifiedTime = result.modifiedTime,
                    hasPendingLocalChanges = false,
                    status = DriveSyncStatus.SYNCED,
                    errorMessage = null,
                    showConfigHint = false
                )
            }
            if (!silentBackground) {
                onMessage(
                    if (isEn) "Backed up ${snapshot.size} bills to Google Drive!"
                    else "Google Drive-এ ${snapshot.size} টি বিল সফলভাবে ব্যাকআপ হয়েছে!"
                )
            }
        } catch (e: Exception) {
            val isOffline = !GoogleDriveBackupManager.isOnline(application)
            _state.update {
                it.copy(
                    status = if (isOffline) DriveSyncStatus.OFFLINE_PENDING else DriveSyncStatus.ERROR,
                    errorMessage = if (isOffline) null else (e.localizedMessage ?: "Drive sync failed")
                )
            }
            if (!silentBackground) {
                onMessage(
                    e.localizedMessage ?: if (isEn) "Google Drive backup failed" else "Google Drive ব্যাকআপ ব্যর্থ হয়েছে"
                )
            }
        }
    }

    fun fetchDriveBackupForRestore(
        activity: Activity?,
        onNeedConsentIntent: (IntentSender) -> Unit
    ) {
        pendingAuthAction = PendingDriveAuthAction.RESTORE
        scope.launch {
            if (!GoogleDriveBackupManager.isOnline(application)) {
                onMessage(
                    if (isEn) "Internet connection required to restore from Drive."
                    else "ড্রাইভ থেকে রিস্টোর করতে ইন্টারনেট সংযোগ প্রয়োজন।"
                )
                return@launch
            }
            _state.update { it.copy(status = DriveSyncStatus.RESTORING, errorMessage = null) }
            val authContext = activity ?: application
            val currentEmail = _state.value.connectedEmail.takeIf { it.isNotBlank() }
            when (
                val auth = GoogleDriveBackupManager.checkOrRequestAuthorization(
                    context = authContext,
                    targetAccountEmail = currentEmail,
                    fallbackEmail = currentEmail
                )
            ) {
                is GoogleDriveBackupManager.DriveAuthCheckResult.Authorized -> {
                    executeDownloadWithToken(auth.accessToken)
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.NeedsResolution -> {
                    onNeedConsentIntent(auth.intentSender)
                }
                is GoogleDriveBackupManager.DriveAuthCheckResult.Error -> {
                    _state.update {
                        it.copy(
                            status = DriveSyncStatus.ERROR,
                            errorMessage = auth.message,
                            showConfigHint = auth.isDeveloperConfigError
                        )
                    }
                    onMessage(auth.message)
                }
            }
        }
    }

    private suspend fun executeDownloadWithToken(accessToken: String) {
        try {
            _state.update { it.copy(status = DriveSyncStatus.RESTORING, errorMessage = null) }
            val downloaded = GoogleDriveBackupManager.downloadBackupFile(
                accessToken = accessToken,
                cachedFileId = _state.value.driveFileId
            )
            if (downloaded == null) {
                _state.update {
                    it.copy(
                        status = if (it.lastSyncedAtMillis > 0L) DriveSyncStatus.SYNCED else DriveSyncStatus.IDLE
                    )
                }
                onMessage(
                    if (isEn) "No backup file found on Google Drive yet."
                    else "Google Drive-এ এখনো কোনো ব্যাকআপ ফাইল পাওয়া যায়নি।"
                )
                return
            }

            val (meta, rawJson) = downloaded
            prefs.edit()
                .putString(KEY_DRIVE_FILE_ID, meta.fileId)
                .putString(KEY_DRIVE_REMOTE_MODIFIED, meta.modifiedTime)
                .apply()

            val preview = withContext(Dispatchers.Default) {
                repository.previewJsonBackup(rawJson)
            }
            _state.update {
                it.copy(
                    driveFileId = meta.fileId,
                    remoteModifiedTime = meta.modifiedTime,
                    status = if (it.lastSyncedAtMillis > 0L) DriveSyncStatus.SYNCED else DriveSyncStatus.IDLE,
                    pendingRestorePreview = DriveRestorePreviewUi(
                        sourceLabel = "Google Drive (${meta.name})",
                        modifiedTimeDisplay = formatIsoTimestamp(meta.modifiedTime),
                        paidCount = preview.paidCount,
                        pendingCount = preview.pendingCount,
                        totalPaidAmount = preview.totalPaidAmount,
                        totalPendingAmount = preview.totalPendingAmount,
                        bills = preview.bills
                    )
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    status = DriveSyncStatus.ERROR,
                    errorMessage = e.localizedMessage ?: "Failed to read backup from Google Drive"
                )
            }
            onMessage(
                e.localizedMessage ?: if (isEn) "Restore download failed" else "ড্রাইভ থেকে ব্যাকআপ ডাউনলোড ব্যর্থ হয়েছে"
            )
        }
    }

    fun prepareRestoreChoiceFromJson(rawJson: String, sourceLabel: String) {
        scope.launch {
            try {
                val preview = withContext(Dispatchers.Default) {
                    repository.previewJsonBackup(rawJson)
                }
                _state.update {
                    it.copy(
                        pendingRestorePreview = DriveRestorePreviewUi(
                            sourceLabel = sourceLabel,
                            modifiedTimeDisplay = null,
                            paidCount = preview.paidCount,
                            pendingCount = preview.pendingCount,
                            totalPaidAmount = preview.totalPaidAmount,
                            totalPendingAmount = preview.totalPendingAmount,
                            bills = preview.bills
                        )
                    )
                }
            } catch (e: Exception) {
                onMessage(
                    if (isEn) "Invalid backup file: ${e.message}"
                    else "ব্যাকআপ ফাইলটি সঠিক নয়: ${e.message}"
                )
            }
        }
    }

    fun confirmRestore(mode: BillRepository.RestoreMode) {
        val preview = _state.value.pendingRestorePreview ?: return
        scope.launch {
            _state.update { it.copy(isApplyingRestore = true) }
            try {
                val result = withContext(Dispatchers.IO) {
                    repository.restoreParsedBackup(preview.bills, mode)
                }
                _state.update {
                    it.copy(
                        pendingRestorePreview = null,
                        isApplyingRestore = false
                    )
                }
                when (mode) {
                    BillRepository.RestoreMode.REPLACE_LOCAL -> {
                        onMessage(
                            if (isEn) {
                                "Replaced local data with ${result.importedCount} bills from backup!"
                            } else {
                                "লোকাল ডাটা পরিবর্তন করে ব্যাকআপের ${result.importedCount} টি বিল বসানো হয়েছে!"
                            }
                        )
                    }
                    BillRepository.RestoreMode.MERGE_NO_DUPLICATES -> {
                        onMessage(
                            when {
                                result.importedCount == 0 -> if (isEn) {
                                    "All bills from this backup are already in your ledger!"
                                } else {
                                    "এই ব্যাকআপের সব বিল আগে থেকেই আপনার ফোনে রয়েছে!"
                                }
                                isEn -> "Merged ${result.importedCount} new bills (${result.skippedDuplicates} duplicates skipped)!"
                                else -> "সফলভাবে ${result.importedCount} টি নতুন বিল মার্জ হয়েছে (${result.skippedDuplicates} টি ডুপ্লিকেট বাদ)!"
                            }
                        )
                        if (result.importedCount > 0) {
                            markDirtyAndScheduleAutoSync()
                        }
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isApplyingRestore = false,
                        pendingRestorePreview = null
                    )
                }
                onMessage(
                    if (isEn) "Restore failed: ${e.message}" else "রিস্টোর ব্যর্থ: ${e.message}"
                )
            }
        }
    }

    fun dismissRestoreDialog() {
        _state.update { it.copy(pendingRestorePreview = null, isApplyingRestore = false) }
    }

    fun disconnectGoogleDrive() {
        autoSyncJob?.cancel()
        scope.launch {
            GoogleDriveBackupManager.signOutDrive(application)
            prefs.edit()
                .remove(KEY_DRIVE_CONNECTED)
                .remove(KEY_DRIVE_EMAIL)
                .remove(KEY_DRIVE_FILE_ID)
                .remove(KEY_DRIVE_LAST_SYNC)
                .remove(KEY_DRIVE_REMOTE_MODIFIED)
                .remove(KEY_DRIVE_DIRTY_PENDING)
                .apply()

            _state.update {
                DriveBackupUiState(
                    isConnected = false,
                    connectedEmail = "",
                    autoSyncEnabled = it.autoSyncEnabled,
                    status = DriveSyncStatus.DISCONNECTED
                )
            }
            onMessage(
                if (isEn) "Google Drive disconnected. Local data remains safe."
                else "Google Drive বিচ্ছিন্ন হয়েছে। আপনার লোকাল ডাটা নিরাপদ রয়েছে।"
            )
        }
    }

    private fun formatIsoTimestamp(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(iso) ?: continue
                return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(parsed)
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return iso
    }
}
