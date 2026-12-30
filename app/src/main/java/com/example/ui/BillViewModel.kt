package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.model.BillEntity
import com.example.data.model.normalizeTrxId
import com.example.data.repository.BillRepository
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val PREFS_NAME = "bill_manager_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_APP_LANGUAGE = "app_language"
const val EXACT_BILL_NUMBER_LENGTH = 13
const val MIN_BILL_NUMBER_LENGTH = EXACT_BILL_NUMBER_LENGTH

@Immutable
data class BillFormState(
    val editingBillId: Long? = null,
    val account: String = "",
    val accountError: String? = null,
    val amount: String = "",
    val last: String = "",
    val trx: String = "",
    val date: String = getTodayDateFormatted(),
    val isDuplicate: Boolean = false,
    val matchedPendingBillId: Long? = null,
    val matchedPendingAmount: Double? = null,
    val matchedPendingCount: Int = 0,
    val isAmountAutoFilledFromPending: Boolean = false,
    val isLastPinned: Boolean = false,
    val isDatePinned: Boolean = false
)

@Immutable
data class PendingFormState(
    val editingBillId: Long? = null,
    val account: String = "",
    val accountError: String? = null,
    val amount: String = "",
    val isDuplicate: Boolean = false
)

@Immutable
data class BillUiState(
    val allBills: List<BillEntity> = emptyList(),
    val allStoredBills: List<BillEntity> = emptyList(),
    val filteredBills: List<BillEntity> = emptyList(),
    val groupedBills: Map<String, List<BillEntity>> = emptyMap(),
    val dailyTotals: Map<String, Double> = emptyMap(),
    val searchQuery: String = "",
    val expandedDates: Set<String> = emptySet(),
    val isBillListVisible: Boolean = false,
    val totalBillsCount: Int = 0,
    val totalAmountSum: Double = 0.0,
    val todayBillsCount: Int = 0,
    val todayAmountSum: Double = 0.0,
    val uniqueAccountsCount: Int = 0,
    val accCounts: Map<String, Int> = emptyMap(),
    val allAccCounts: Map<String, Int> = emptyMap(),
    // Pending / Unpaid Bills (isolated from paid metrics)
    val pendingBills: List<BillEntity> = emptyList(),
    val filteredPendingBills: List<BillEntity> = emptyList(),
    val pendingSearchQuery: String = "",
    val pendingCount: Int = 0,
    val pendingTotalSum: Double = 0.0,
    val recentLastNumbers: List<String> = emptyList(),
    // Dialog states
    val receiptBill: BillEntity? = null,
    val showToolsDialog: Boolean = false,
    val showAnalyticsDialog: Boolean = false,
    val userMessage: String? = null
)

fun getTodayDateFormatted(): String {
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
}

class BillViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BillRepository
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val driveSyncCoordinator: DriveSyncCoordinator
    val driveBackupState: StateFlow<DriveBackupUiState>

    private val _themeMode = MutableStateFlow(loadSavedThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _appLanguage = MutableStateFlow(loadSavedLanguage())
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = BillRepository(db.billDao())
        driveSyncCoordinator = DriveSyncCoordinator(
            application = application,
            prefs = prefs,
            repository = repository,
            scope = viewModelScope,
            isEnProvider = { isEn },
            onMessage = { msg -> _userMessage.value = msg }
        )
        driveBackupState = driveSyncCoordinator.state
        viewModelScope.launch(Dispatchers.IO) {
            repository.normalizeExistingTrxIds()
        }
        driveSyncCoordinator.flushPendingIfReady()
    }

    private fun loadSavedThemeMode(): ThemeMode {
        val saved = prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
        return try {
            ThemeMode.valueOf(saved ?: ThemeMode.LIGHT.name)
        } catch (_: Exception) {
            ThemeMode.LIGHT
        }
    }

    private fun loadSavedLanguage(): AppLanguage {
        val saved = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.BN.name)
        return try {
            AppLanguage.valueOf(saved ?: AppLanguage.BN.name)
        } catch (_: Exception) {
            AppLanguage.BN
        }
    }

    fun toggleTheme(isCurrentlyDark: Boolean) {
        val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        _themeMode.value = next
        prefs.edit().putString(KEY_THEME_MODE, next.name).apply()
    }

    fun toggleLanguage() {
        val next = if (_appLanguage.value == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
        _appLanguage.value = next
        prefs.edit().putString(KEY_APP_LANGUAGE, next.name).apply()
    }

    private val isEn: Boolean
        get() = _appLanguage.value == AppLanguage.EN

    // Reactive Form State (Separated from list filtering for instant 120fps typing)
    private val _formState = MutableStateFlow(BillFormState())
    val formState: StateFlow<BillFormState> = _formState.asStateFlow()

    private val _pendingFormState = MutableStateFlow(PendingFormState())
    val pendingFormState: StateFlow<PendingFormState> = _pendingFormState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _pendingSearchQuery = MutableStateFlow("")
    private val _expandedDates = MutableStateFlow<Set<String>>(emptySet())
    private val _isBillListVisible = MutableStateFlow(false)
    private val _receiptBill = MutableStateFlow<BillEntity?>(null)
    private val _showToolsDialog = MutableStateFlow(false)
    private val _showAnalyticsDialog = MutableStateFlow(false)
    private val _userMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BillUiState> = combine(
        repository.allBills,
        _searchQuery,
        _pendingSearchQuery,
        _expandedDates,
        _isBillListVisible,
        _receiptBill,
        _showToolsDialog,
        _showAnalyticsDialog,
        _userMessage
    ) { args: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val storedBills = args[0] as List<BillEntity>
        val query = args[1] as String
        val pendingQuery = args[2] as String
        @Suppress("UNCHECKED_CAST")
        val expandedDates = args[3] as Set<String>
        val isBillListVisible = args[4] as Boolean
        val receiptBill = args[5] as BillEntity?
        val showTools = args[6] as Boolean
        val showAnalytics = args[7] as Boolean
        val userMsg = args[8] as String?

        val todayStr = getTodayDateFormatted()

        // Partition strictly into Paid Bills vs Pending (Unpaid) Bills
        val paidBills = ArrayList<BillEntity>(storedBills.size)
        val pendingBills = ArrayList<BillEntity>()
        val paidAccCounts = HashMap<String, Int>(storedBills.size)
        val allAccCounts = HashMap<String, Int>(storedBills.size)
        val recentLastNumbers = ArrayList<String>(4)
        val seenLast = HashSet<String>(8)

        var totalPaidAmount = 0.0
        var todayBillsCount = 0
        var todayPaidAmount = 0.0
        var pendingTotalAmount = 0.0

        for (rawBill in storedBills) {
            val normalizedTrx = normalizeTrxId(rawBill.trx)
            val b = if (normalizedTrx != rawBill.trx) rawBill.copy(trx = normalizedTrx) else rawBill
            val trimmed = b.acc.trim()
            if (trimmed.isNotEmpty()) {
                allAccCounts[trimmed] = (allAccCounts[trimmed] ?: 0) + 1
            }

            if (b.isPaid) {
                paidBills.add(b)
                totalPaidAmount += b.amount
                if (b.date == todayStr) {
                    todayBillsCount++
                    todayPaidAmount += b.amount
                }
                if (trimmed.isNotEmpty()) {
                    paidAccCounts[trimmed] = (paidAccCounts[trimmed] ?: 0) + 1
                }
                val cleanLast = b.last.trim()
                if (cleanLast.isNotEmpty() && recentLastNumbers.size < 4 && seenLast.add(cleanLast)) {
                    recentLastNumbers.add(cleanLast)
                }
            } else {
                pendingBills.add(b)
                pendingTotalAmount += b.amount
            }
        }

        // Fast filtering on background thread for Paid Ledger
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = if (q.isEmpty()) {
            paidBills
        } else {
            paidBills.filter { b ->
                b.acc.lowercase(Locale.ROOT).contains(q) ||
                    b.trx.lowercase(Locale.ROOT).contains(q) ||
                    b.last.lowercase(Locale.ROOT).contains(q) ||
                    b.date.lowercase(Locale.ROOT).contains(q) ||
                    b.amount.toString().contains(q)
            }
        }

        // Fast filtering for Pending Bills
        val pq = pendingQuery.trim().lowercase(Locale.ROOT)
        val filteredPending = if (pq.isEmpty()) {
            pendingBills
        } else {
            pendingBills.filter { b ->
                b.acc.lowercase(Locale.ROOT).contains(pq) ||
                    b.amount.toString().contains(pq) ||
                    b.date.lowercase(Locale.ROOT).contains(pq)
            }
        }

        // Always group filtered paid bills by date so the Ledger tab displays all records immediately
        val groupedBills = filtered.groupBy { it.date }
        val dailyTotals = groupedBills.mapValues { (_, list) -> list.sumOf { it.amount } }

        BillUiState(
            allBills = paidBills,
            allStoredBills = storedBills,
            filteredBills = filtered,
            groupedBills = groupedBills,
            dailyTotals = dailyTotals,
            searchQuery = query,
            expandedDates = expandedDates,
            isBillListVisible = isBillListVisible,
            totalBillsCount = paidBills.size,
            totalAmountSum = totalPaidAmount,
            todayBillsCount = todayBillsCount,
            todayAmountSum = todayPaidAmount,
            uniqueAccountsCount = paidAccCounts.keys.size,
            accCounts = paidAccCounts,
            allAccCounts = allAccCounts,
            pendingBills = pendingBills,
            filteredPendingBills = filteredPending,
            pendingSearchQuery = pendingQuery,
            pendingCount = pendingBills.size,
            pendingTotalSum = pendingTotalAmount,
            recentLastNumbers = recentLastNumbers,
            receiptBill = receiptBill,
            showToolsDialog = showTools,
            showAnalyticsDialog = showAnalytics,
            userMessage = userMsg
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BillUiState()
        )

    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
    }

    fun onPendingSearchQueryChanged(q: String) {
        _pendingSearchQuery.value = q
    }

    fun toggleBillListVisibility() {
        _isBillListVisible.value = !_isBillListVisible.value
    }

    fun toggleDateExpanded(dateKey: String) {
        val current = _expandedDates.value.toMutableSet()
        if (current.contains(dateKey)) {
            current.remove(dateKey)
        } else {
            current.add(dateKey)
        }
        _expandedDates.value = current
    }

    fun toggleLastPin() {
        _formState.update { current ->
            current.copy(isLastPinned = !current.isLastPinned)
        }
    }

    fun toggleDatePin() {
        _formState.update { current ->
            current.copy(isDatePinned = !current.isDatePinned)
        }
    }

    private fun formatAmountForInput(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
    }

    fun onAccountChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(EXACT_BILL_NUMBER_LENGTH)
        val isEditingExisting = _formState.value.editingBillId != null
        val paidMatches = uiState.value.accCounts[digitsOnly] ?: 0
        val isPaidDuplicate = if (digitsOnly.isNotEmpty()) {
            paidMatches > (if (isEditingExisting) 1 else 0)
        } else false

        val pendingMatches = if (!isEditingExisting && digitsOnly.length == EXACT_BILL_NUMBER_LENGTH) {
            uiState.value.pendingBills
                .filter { it.acc.trim() == digitsOnly }
                .sortedBy { it.timestamp }
        } else {
            emptyList()
        }
        val oldestPending = pendingMatches.firstOrNull()

        _formState.update { current ->
            val clearedError = if (digitsOnly.length == EXACT_BILL_NUMBER_LENGTH) null else current.accountError
            val nextAmount: String
            val nextAutoFilled: Boolean
            if (oldestPending != null) {
                if (current.amount.isBlank() || current.isAmountAutoFilledFromPending) {
                    nextAmount = formatAmountForInput(oldestPending.amount)
                    nextAutoFilled = true
                } else {
                    nextAmount = current.amount
                    nextAutoFilled = false
                }
            } else {
                nextAmount = if (current.isAmountAutoFilledFromPending) "" else current.amount
                nextAutoFilled = false
            }

            current.copy(
                account = digitsOnly,
                accountError = clearedError,
                amount = nextAmount,
                isDuplicate = isPaidDuplicate,
                matchedPendingBillId = oldestPending?.id,
                matchedPendingAmount = oldestPending?.amount,
                matchedPendingCount = pendingMatches.size,
                isAmountAutoFilledFromPending = nextAutoFilled
            )
        }
    }

    fun validateAccountForNext(): Boolean {
        val trimmed = _formState.value.account.trim()
        return if (trimmed.length != EXACT_BILL_NUMBER_LENGTH) {
            _formState.update {
                it.copy(
                    accountError = if (isEn) {
                        "Enter exact 13 digits (${trimmed.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    } else {
                        "ঠিক ১৩ সংখ্যার বিল নম্বর দিন (${trimmed.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    }
                )
            }
            _userMessage.value = if (isEn) {
                "Account number must be exactly 13 digits! Currently ${trimmed.length}"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! বর্তমানে ${trimmed.length} টি"
            }
            false
        } else {
            _formState.update { it.copy(accountError = null) }
            true
        }
    }

    fun onAmountChanged(value: String) {
        _formState.update {
            it.copy(
                amount = value,
                isAmountAutoFilledFromPending = false
            )
        }
    }

    fun onLastChanged(value: String) {
        _formState.update { it.copy(last = value) }
    }

    fun onTrxChanged(value: String) {
        _formState.update { it.copy(trx = value) }
    }

    fun onDateChanged(value: String) {
        _formState.update { it.copy(date = value) }
    }

    fun generateRandomTrx() {
        val randomTrx = "TX" + UUID.randomUUID().toString().substring(0, 8).uppercase(Locale.ROOT)
        _formState.update { it.copy(trx = randomTrx) }
    }

    fun submitRecord() {
        val current = _formState.value
        val acc = current.account.trim()
        val amountStr = current.amount.trim()

        if (acc.isEmpty()) {
            _formState.update {
                it.copy(accountError = if (isEn) "Enter 13-digit bill no (0/13)" else "বিল নম্বর দিন (০/১৩)")
            }
            _userMessage.value = if (isEn) "Please enter a 13-digit bill number!" else "অনুগ্রহ করে ১৩ সংখ্যার বিল নম্বর দিন!"
            return
        }
        if (acc.length != EXACT_BILL_NUMBER_LENGTH) {
            _formState.update {
                it.copy(
                    accountError = if (isEn) {
                        "Enter exact 13 digits (${acc.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    } else {
                        "ঠিক ১৩ সংখ্যার বিল নম্বর দিন (${acc.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    }
                )
            }
            _userMessage.value = if (isEn) {
                "Account number must be exactly 13 digits! Currently ${acc.length}"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! বর্তমানে ${acc.length} টি"
            }
            return
        }
        val amount = amountStr.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _userMessage.value = if (isEn) "Please enter a valid amount!" else "সঠিক টাকার পরিমাণ দিন!"
            return
        }

        val last = current.last.trim()
        val trx = normalizeTrxId(current.trx)
        val date = current.date.ifBlank { getTodayDateFormatted() }
        val editId = current.editingBillId

        viewModelScope.launch {
            if (editId != null) {
                val updated = BillEntity(
                    id = editId,
                    acc = acc,
                    amount = amount,
                    last = last,
                    trx = trx,
                    date = date
                )
                repository.update(updated)
                _userMessage.value = if (isEn) "Bill updated successfully!" else "বিল সফলভাবে আপডেট হয়েছে!"
            } else {
                val matchedPending = uiState.value.pendingBills
                    .filter { it.acc.trim() == acc }
                    .minByOrNull { it.timestamp }
                if (matchedPending != null) {
                    val settledBill = matchedPending.copy(
                        acc = acc,
                        amount = amount,
                        last = last,
                        trx = trx,
                        date = date,
                        timestamp = System.currentTimeMillis(),
                        isPaid = true
                    )
                    repository.update(settledBill)
                    _userMessage.value = if (isEn) {
                        "Due bill ($acc) auto-settled & moved to Ledger!"
                    } else {
                        "বকেয়া বিল ($acc) অটো পেইড হয়ে মূল তালিকায় যুক্ত হয়েছে!"
                    }
                } else {
                    val newBill = BillEntity(
                        acc = acc,
                        amount = amount,
                        last = last,
                        trx = trx,
                        date = date
                    )
                    repository.insert(newBill)
                    _userMessage.value = if (isEn) "Bill saved successfully!" else "বিল সফলভাবে যুক্ত হয়েছে!"
                }
            }
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            clearForm()
        }
    }

    fun startEdit(bill: BillEntity) {
        _formState.update { current ->
            BillFormState(
                editingBillId = bill.id,
                account = bill.acc,
                amount = if (bill.amount % 1.0 == 0.0) bill.amount.toLong().toString() else bill.amount.toString(),
                last = bill.last,
                trx = normalizeTrxId(bill.trx),
                date = bill.date,
                isDuplicate = false,
                isLastPinned = current.isLastPinned,
                isDatePinned = current.isDatePinned
            )
        }
        _userMessage.value = if (isEn) "Editing record #${bill.id}" else "রেকর্ড #${bill.id} এডিট করা হচ্ছে"
    }

    fun updateBillDirect(updated: BillEntity) {
        val normalized = updated.copy(trx = normalizeTrxId(updated.trx))
        viewModelScope.launch {
            repository.update(normalized)
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            if (_formState.value.editingBillId == normalized.id) {
                clearForm()
            }
            _userMessage.value = if (isEn) "Bill #${normalized.id} updated successfully!" else "বিল #${normalized.id} সফলভাবে সংশোধন করা হয়েছে!"
        }
    }

    fun clearForm() {
        _formState.update { current ->
            BillFormState(
                last = if (current.isLastPinned) current.last else "",
                date = if (current.isDatePinned) current.date.ifBlank { getTodayDateFormatted() } else getTodayDateFormatted(),
                isLastPinned = current.isLastPinned,
                isDatePinned = current.isDatePinned
            )
        }
    }

    fun deleteRecord(bill: BillEntity) {
        viewModelScope.launch {
            if (_formState.value.editingBillId == bill.id) {
                clearForm()
            }
            repository.delete(bill)
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            _userMessage.value = if (isEn) "Bill deleted" else "বিল মুছে ফেলা হয়েছে"
        }
    }

    fun selectBillForReceipt(bill: BillEntity?) {
        _receiptBill.value = bill
    }

    fun setShowTools(show: Boolean) {
        _showToolsDialog.value = show
    }

    fun setShowAnalytics(show: Boolean) {
        _showAnalyticsDialog.value = show
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun getExcelCsvContent(): String {
        return repository.generateExcelCsv(uiState.value.allBills)
    }

    fun getJsonBackupContent(): String {
        return repository.exportToJson(uiState.value.allStoredBills)
    }

    suspend fun getJsonBackupContentFromDb(): String = withContext(Dispatchers.IO) {
        val snapshot = repository.getAllBillsSnapshot()
        if (snapshot.isEmpty()) return@withContext ""
        repository.exportToJson(snapshot)
    }

    // --- Pending / Unpaid Bills Actions ---
    fun onPendingAccountChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(EXACT_BILL_NUMBER_LENGTH)
        val isDup = if (digitsOnly.isNotEmpty()) {
            (uiState.value.allAccCounts[digitsOnly] ?: 0) > (if (_pendingFormState.value.editingBillId != null) 1 else 0)
        } else false

        _pendingFormState.update { current ->
            val clearedError = if (digitsOnly.length == EXACT_BILL_NUMBER_LENGTH) null else current.accountError
            current.copy(
                account = digitsOnly,
                accountError = clearedError,
                isDuplicate = isDup
            )
        }
    }

    fun validatePendingAccountForNext(): Boolean {
        val trimmed = _pendingFormState.value.account.trim()
        return if (trimmed.length != EXACT_BILL_NUMBER_LENGTH) {
            _pendingFormState.update {
                it.copy(
                    accountError = if (isEn) {
                        "Enter exact 13 digits (${trimmed.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    } else {
                        "ঠিক ১৩ সংখ্যার বিল নম্বর দিন (${trimmed.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    }
                )
            }
            _userMessage.value = if (isEn) {
                "Account number must be exactly 13 digits! Currently ${trimmed.length}"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! বর্তমানে ${trimmed.length} টি"
            }
            false
        } else {
            _pendingFormState.update { it.copy(accountError = null) }
            true
        }
    }

    fun onPendingAmountChanged(value: String) {
        _pendingFormState.update { it.copy(amount = value) }
    }

    fun clearPendingForm() {
        _pendingFormState.value = PendingFormState()
    }

    fun submitPendingBill() {
        val current = _pendingFormState.value
        val acc = current.account.trim()
        val amountStr = current.amount.trim()

        if (acc.isEmpty()) {
            _pendingFormState.update {
                it.copy(accountError = if (isEn) "Enter 13-digit bill no (0/13)" else "বিল নম্বর দিন (০/১৩)")
            }
            _userMessage.value = if (isEn) "Please enter a 13-digit bill number!" else "অনুগ্রহ করে ১৩ সংখ্যার বিল নম্বর দিন!"
            return
        }
        if (acc.length != EXACT_BILL_NUMBER_LENGTH) {
            _pendingFormState.update {
                it.copy(
                    accountError = if (isEn) {
                        "Enter exact 13 digits (${acc.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    } else {
                        "ঠিক ১৩ সংখ্যার বিল নম্বর দিন (${acc.length}/$EXACT_BILL_NUMBER_LENGTH)"
                    }
                )
            }
            _userMessage.value = if (isEn) {
                "Account number must be exactly 13 digits! Currently ${acc.length}"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! বর্তমানে ${acc.length} টি"
            }
            return
        }
        val amount = amountStr.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _userMessage.value = if (isEn) "Please enter a valid amount!" else "সঠিক টাকার পরিমাণ দিন!"
            return
        }

        val today = getTodayDateFormatted()
        viewModelScope.launch {
            val newPending = BillEntity(
                acc = acc,
                amount = amount,
                last = "",
                trx = "",
                date = today,
                isPaid = false
            )
            repository.insert(newPending)
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            _userMessage.value = if (isEn) "Pending bill saved!" else "বকেয়া বিল সফলভাবে সেভ হয়েছে!"
            clearPendingForm()
        }
    }

    fun completePendingBill(bill: BillEntity, last: String, trx: String, date: String) {
        val cleanLast = last.trim()
        val cleanTrx = normalizeTrxId(trx)
        val cleanDate = date.trim().ifBlank { getTodayDateFormatted() }
        viewModelScope.launch {
            val paidBill = bill.copy(
                last = cleanLast,
                trx = cleanTrx,
                date = cleanDate,
                timestamp = System.currentTimeMillis(),
                isPaid = true
            )
            repository.update(paidBill)
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            _userMessage.value = if (isEn) {
                "Bill #${bill.acc} marked as paid & moved to Ledger!"
            } else {
                "বিল (${bill.acc}) পেইড হয়েছে এবং মূল তালিকায় যুক্ত হয়েছে!"
            }
        }
    }

    fun completePendingBillsBatch(bills: List<BillEntity>, last: String, trx: String, date: String) {
        if (bills.isEmpty()) return
        val cleanLast = last.trim()
        val cleanTrx = normalizeTrxId(trx)
        val cleanDate = date.trim().ifBlank { getTodayDateFormatted() }
        val baseTime = System.currentTimeMillis()
        viewModelScope.launch {
            val settled = bills.mapIndexed { index, bill ->
                bill.copy(
                    last = cleanLast,
                    trx = cleanTrx,
                    date = cleanDate,
                    timestamp = baseTime + index,
                    isPaid = true
                )
            }
            repository.updateBatch(settled)
            driveSyncCoordinator.markDirtyAndScheduleAutoSync()
            _userMessage.value = if (isEn) {
                "${settled.size} due bills marked paid & moved to Ledger!"
            } else {
                "${settled.size} টি বকেয়া বিল একসাথে পেইড হয়ে মূল তালিকায় যুক্ত হয়েছে!"
            }
        }
    }

    fun restoreJson(jsonString: String) {
        viewModelScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    repository.importFromJson(jsonString)
                }
                if (count > 0) {
                    driveSyncCoordinator.markDirtyAndScheduleAutoSync()
                }
                _userMessage.value = when {
                    count == 0 -> if (isEn) {
                        "All bills in this backup are already saved!"
                    } else {
                        "ব্যাকআপের সব বিল আগে থেকেই সংরক্ষিত রয়েছে!"
                    }
                    isEn -> "Successfully restored $count bills!"
                    else -> "সফলভাবে $count টি বিল রিস্টোর হয়েছে!"
                }
            } catch (e: Exception) {
                _userMessage.value = if (isEn) "Restore failed: ${e.message}" else "রিস্টোর ব্যর্থ: ${e.message}"
            }
        }
    }

    fun factoryReset() {
        viewModelScope.launch {
            repository.clearAll()
            clearForm()
            clearPendingForm()
            _userMessage.value = if (isEn) "All records cleared for the new month!" else "সকল রেকর্ড মুছে নতুন মাস শুরু করা হয়েছে!"
        }
    }

    // --- Google Drive Cloud Backup Actions ---
    fun onConnectGoogleDrive(activity: Activity?, onNeedConsentIntent: (IntentSender) -> Unit) =
        driveSyncCoordinator.connectGoogleDrive(activity, onNeedConsentIntent)

    fun onDriveConsentResult(activity: Activity?, data: Intent?) =
        driveSyncCoordinator.handleConsentResult(activity, data)

    fun onDriveConsentCancelled() =
        driveSyncCoordinator.handleConsentCancelled()

    fun toggleDriveAutoSync() =
        driveSyncCoordinator.toggleAutoSync()

    fun syncToGoogleDriveNow(activity: Activity?, onNeedConsentIntent: (IntentSender) -> Unit) =
        driveSyncCoordinator.syncNow(activity, onNeedConsentIntent)

    fun fetchDriveBackupForRestore(activity: Activity?, onNeedConsentIntent: (IntentSender) -> Unit) =
        driveSyncCoordinator.fetchDriveBackupForRestore(activity, onNeedConsentIntent)

    fun prepareRestoreChoiceFromJson(rawJson: String, sourceLabel: String) =
        driveSyncCoordinator.prepareRestoreChoiceFromJson(rawJson, sourceLabel)

    fun confirmDriveRestore(mode: BillRepository.RestoreMode) =
        driveSyncCoordinator.confirmRestore(mode)

    fun dismissDriveRestoreDialog() =
        driveSyncCoordinator.dismissRestoreDialog()

    fun disconnectGoogleDrive() =
        driveSyncCoordinator.disconnectGoogleDrive()

    fun flushPendingDriveSync() =
        driveSyncCoordinator.flushPendingIfReady()
}
