package com.example

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BillEntity
import com.example.ui.BillViewModel
import com.example.ui.components.AnalyticsTabContent
import com.example.ui.components.AppTab
import com.example.ui.components.BatchPayBottomBar
import com.example.ui.components.BatchPayPendingDialog
import com.example.ui.components.BillEntryForm
import com.example.ui.components.DeleteBillConfirmDialog
import com.example.ui.components.DockedBottomNavBar
import com.example.ui.components.EditBillDialog
import com.example.ui.components.EditPendingBillDialog
import com.example.ui.components.FintechCard
import com.example.ui.components.PayPendingBillDialog
import com.example.ui.components.ReceiptDialog
import com.example.ui.components.SummaryDashboard
import com.example.ui.components.ToolsTabContent
import com.example.ui.components.ledgerSectionItems
import com.example.ui.components.pendingSectionItems
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BillViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            MyApplicationTheme(themeMode = themeMode, appLanguage = appLanguage) {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val formState by viewModel.formState.collectAsStateWithLifecycle()
                val pendingFormState by viewModel.pendingFormState.collectAsStateWithLifecycle()
                val driveBackupState by viewModel.driveBackupState.collectAsStateWithLifecycle()

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.flushPendingDriveSync()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val appColors = MaterialTheme.appColors
                val strings = MaterialTheme.appStrings
                val snackbarHostState = remember { SnackbarHostState() }
                val listState = rememberLazyListState()
                val coroutineScope = rememberCoroutineScope()

                var currentTab by remember { mutableStateOf(AppTab.ENTRY) }
                var showNewMonthDialog by remember { mutableStateOf(false) }
                var billToEditByDialog by remember { mutableStateOf<BillEntity?>(null) }
                var pendingBillToPay by remember { mutableStateOf<BillEntity?>(null) }
                var pendingBillToEdit by remember { mutableStateOf<BillEntity?>(null) }
                var billToDelete by remember { mutableStateOf<BillEntity?>(null) }
                var isPendingBatchMode by remember { mutableStateOf(false) }
                var selectedPendingIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
                var showBatchPayDialog by remember { mutableStateOf(false) }

                val selectedPendingBills = remember(uiState.pendingBills, selectedPendingIds) {
                    uiState.pendingBills.filter { selectedPendingIds.contains(it.id) }
                }

                LaunchedEffect(uiState.pendingBills) {
                    val activeIds = uiState.pendingBills.map { it.id }.toSet()
                    selectedPendingIds = selectedPendingIds.intersect(activeIds)
                    if (activeIds.isEmpty()) {
                        isPendingBatchMode = false
                    }
                }

                BackHandler(enabled = currentTab != AppTab.ENTRY) {
                    if (currentTab == AppTab.PENDING && isPendingBatchMode) {
                        isPendingBatchMode = false
                        selectedPendingIds = emptySet()
                    } else {
                        currentTab = AppTab.ENTRY
                    }
                }

                LaunchedEffect(currentTab) {
                    listState.scrollToItem(0)
                }

                LaunchedEffect(uiState.userMessage) {
                    uiState.userMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearUserMessage()
                    }
                }

                val density = LocalDensity.current
                val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            TopAppBar(
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_bolt),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = strings.appTitle,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (isDark) strings.darkGlassLabel else strings.lightGlassLabel,
                                                fontSize = 10.sp,
                                                color = appColors.textSecondary
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    // 0. One-tap EN / বাং Language Switcher Pill
                                    Box(
                                        modifier = Modifier
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .border(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                            .clickable { viewModel.toggleLanguage() }
                                            .padding(horizontal = 8.dp)
                                            .testTag("language_toggle_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strings.langChipText,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // 1. Light/Dark Theme Switcher
                                    IconButton(
                                        onClick = { viewModel.toggleTheme(isDark) },
                                        modifier = Modifier.testTag("theme_toggle_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                id = if (isDark) R.drawable.ic_light_mode else R.drawable.ic_dark_mode
                                            ),
                                            contentDescription = if (isDark) strings.lightGlassLabel else strings.darkGlassLabel,
                                            tint = if (isDark) Color(0xFFFBBF24) else appColors.textSecondary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    // 2. Compact Emerald Excel Export Pill
                                    Button(
                                        onClick = {
                                            triggerExcelExport(context, viewModel.getExcelCsvContent(), uiState.totalBillsCount, strings.noExportDataToast)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = appColors.emeraldAccent,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("topbar_excel_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_table_chart),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.excelShort,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    // 3. New Month Start / Reset Previous Records
                                    IconButton(
                                        onClick = { showNewMonthDialog = true },
                                        modifier = Modifier.testTag("new_month_reset_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_delete_sweep),
                                            contentDescription = strings.newMonthDialogTitle,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                            HorizontalDivider(thickness = 1.dp, color = appColors.navDivider)
                        }
                    },
                    bottomBar = {
                        if (!isKeyboardOpen) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (currentTab == AppTab.PENDING && isPendingBatchMode && selectedPendingBills.isNotEmpty()) {
                                    BatchPayBottomBar(
                                        selectedBills = selectedPendingBills,
                                        onPaySelectedClick = { showBatchPayDialog = true }
                                    )
                                }
                                DockedBottomNavBar(
                                    selectedTab = currentTab,
                                    onSelectTab = {
                                        currentTab = it
                                        if (it != AppTab.PENDING && isPendingBatchMode) {
                                            isPendingBatchMode = false
                                            selectedPendingIds = emptySet()
                                        }
                                    },
                                    ledgerCount = uiState.totalBillsCount,
                                    pendingCount = uiState.pendingCount
                                )
                            }
                        }
                    },
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState)
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 700.dp)
                                .padding(horizontal = 14.dp),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp)
                        ) {
                            when (currentTab) {
                                AppTab.ENTRY -> {
                                    item(key = "entry_search_bar") {
                                        SearchBillsField(
                                            query = uiState.searchQuery,
                                            onQueryChange = viewModel::onSearchQueryChanged
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }

                                    item(key = "entry_summary_dashboard") {
                                        SummaryDashboard(state = uiState)
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }

                                    item(key = "bill_entry_form") {
                                        BillEntryForm(
                                            formState = formState,
                                            onAccountChanged = viewModel::onAccountChanged,
                                            onValidateAccountForNext = viewModel::validateAccountForNext,
                                            onAmountChanged = viewModel::onAmountChanged,
                                            onLastChanged = viewModel::onLastChanged,
                                            onTrxChanged = viewModel::onTrxChanged,
                                            onDateChanged = viewModel::onDateChanged,
                                            onToggleLastPin = viewModel::toggleLastPin,
                                            onToggleDatePin = viewModel::toggleDatePin,
                                            onGenerateTrx = viewModel::generateRandomTrx,
                                            onSubmit = viewModel::submitRecord,
                                            onClear = viewModel::clearForm,
                                            onScrollToTop = {
                                                coroutineScope.launch {
                                                    listState.scrollToItem(0)
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }

                                    if (uiState.searchQuery.isNotBlank()) {
                                        ledgerSectionItems(
                                            state = uiState,
                                            onToggleDateGroup = viewModel::toggleDateExpanded,
                                            onEditRecord = { bill -> billToEditByDialog = bill },
                                            onRequestDelete = { bill -> billToDelete = bill },
                                            onReceiptClick = viewModel::selectBillForReceipt,
                                            onExportExcelClick = {
                                                triggerExcelExport(context, viewModel.getExcelCsvContent(), uiState.totalBillsCount, strings.noExportDataToast)
                                            }
                                        )
                                    } else {
                                        item(key = "quick_ledger_link") {
                                            FintechCard(
                                                modifier = Modifier
                                                    .clickable { currentTab = AppTab.LEDGER }
                                                    .testTag("quick_open_ledger_card"),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = 14.dp
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(32.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(id = R.drawable.ic_receipt),
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = strings.viewSavedBillsCard,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                        ) {
                                                            Text(
                                                                text = "${uiState.totalBillsCount} ${strings.billsUnit}",
                                                                fontFamily = PlusJakartaFontFamily,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                            contentDescription = strings.tabLedger,
                                                            tint = appColors.textSecondary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                AppTab.PENDING -> {
                                    pendingSectionItems(
                                        state = uiState,
                                        pendingFormState = pendingFormState,
                                        isBatchSelectMode = isPendingBatchMode,
                                        selectedPendingIds = selectedPendingIds,
                                        onToggleBatchSelectMode = {
                                            if (isPendingBatchMode) {
                                                isPendingBatchMode = false
                                                selectedPendingIds = emptySet()
                                            } else {
                                                isPendingBatchMode = true
                                            }
                                        },
                                        onToggleSelectAll = {
                                            val visibleIds = uiState.filteredPendingBills.map { it.id }.toSet()
                                            selectedPendingIds = if (visibleIds.isNotEmpty() && selectedPendingIds.containsAll(visibleIds)) {
                                                selectedPendingIds - visibleIds
                                            } else {
                                                selectedPendingIds + visibleIds
                                            }
                                        },
                                        onTogglePendingItemSelection = { id ->
                                            selectedPendingIds = if (selectedPendingIds.contains(id)) {
                                                selectedPendingIds - id
                                            } else {
                                                selectedPendingIds + id
                                            }
                                        },
                                        onPendingAccountChanged = viewModel::onPendingAccountChanged,
                                        onValidatePendingAccountForNext = viewModel::validatePendingAccountForNext,
                                        onPendingAmountChanged = viewModel::onPendingAmountChanged,
                                        onSubmitPending = viewModel::submitPendingBill,
                                        onClearPending = viewModel::clearPendingForm,
                                        onPendingSearchChanged = viewModel::onPendingSearchQueryChanged,
                                        onPayBillClick = { bill -> pendingBillToPay = bill },
                                        onEditPendingClick = { bill -> pendingBillToEdit = bill },
                                        onDeletePendingClick = { bill -> billToDelete = bill },
                                        onScrollToTop = {
                                            coroutineScope.launch {
                                                listState.scrollToItem(0)
                                            }
                                        }
                                    )
                                }

                                AppTab.LEDGER -> {
                                    item(key = "ledger_search_bar") {
                                        SearchBillsField(
                                            query = uiState.searchQuery,
                                            onQueryChange = viewModel::onSearchQueryChanged
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }

                                    ledgerSectionItems(
                                        state = uiState,
                                        onToggleDateGroup = viewModel::toggleDateExpanded,
                                        onEditRecord = { bill -> billToEditByDialog = bill },
                                        onRequestDelete = { bill -> billToDelete = bill },
                                        onReceiptClick = viewModel::selectBillForReceipt,
                                        onExportExcelClick = {
                                            triggerExcelExport(context, viewModel.getExcelCsvContent(), uiState.totalBillsCount, strings.noExportDataToast)
                                        }
                                    )
                                }

                                AppTab.ANALYTICS -> {
                                    item(key = "analytics_tab") {
                                        AnalyticsTabContent(state = uiState)
                                    }
                                }

                                AppTab.TOOLS -> {
                                    item(key = "tools_tab") {
                                        ToolsTabContent(
                                            state = uiState,
                                            isDark = isDark,
                                            onToggleTheme = { viewModel.toggleTheme(isDark) },
                                            onToggleLanguage = viewModel::toggleLanguage,
                                            onGetExcelCsv = viewModel::getExcelCsvContent,
                                            onGetJsonBackup = viewModel::getJsonBackupContent,
                                            onGetJsonBackupFromDb = viewModel::getJsonBackupContentFromDb,
                                            onRestoreJson = viewModel::restoreJson,
                                            onFactoryReset = viewModel::factoryReset,
                                            driveState = driveBackupState,
                                            onConnectGoogleDrive = viewModel::onConnectGoogleDrive,
                                            onDriveConsentResult = viewModel::onDriveConsentResult,
                                            onDriveConsentCancelled = viewModel::onDriveConsentCancelled,
                                            onDisconnectGoogleDrive = viewModel::disconnectGoogleDrive,
                                            onToggleDriveAutoSync = viewModel::toggleDriveAutoSync,
                                            onSyncDriveNow = viewModel::syncToGoogleDriveNow,
                                            onFetchDriveRestore = viewModel::fetchDriveBackupForRestore,
                                            onPrepareRestoreChoiceFromJson = viewModel::prepareRestoreChoiceFromJson,
                                            onConfirmDriveRestore = viewModel::confirmDriveRestore,
                                            onDismissDriveRestoreDialog = viewModel::dismissDriveRestoreDialog
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                billToDelete?.let { bill ->
                    DeleteBillConfirmDialog(
                        bill = bill,
                        onConfirm = {
                            viewModel.deleteRecord(bill)
                            billToDelete = null
                        },
                        onDismiss = { billToDelete = null }
                    )
                }

                if (showNewMonthDialog) {
                    AlertDialog(
                        onDismissRequest = { showNewMonthDialog = false },
                        title = {
                            Text(
                                text = strings.newMonthDialogTitle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        text = {
                            Text(text = strings.newMonthDialogBody)
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.factoryReset()
                                    showNewMonthDialog = false
                                }
                            ) {
                                Text(strings.newMonthConfirmBtn, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showNewMonthDialog = false }) {
                                Text(strings.cancelBtn)
                            }
                        }
                    )
                }

                billToEditByDialog?.let { bill ->
                    EditBillDialog(
                        bill = bill,
                        onDismiss = { billToEditByDialog = null },
                        onSave = { updated ->
                            viewModel.updateBillDirect(updated)
                            billToEditByDialog = null
                        }
                    )
                }

                pendingBillToPay?.let { bill ->
                    PayPendingBillDialog(
                        bill = bill,
                        recentLastNumbers = uiState.recentLastNumbers,
                        onDismiss = { pendingBillToPay = null },
                        onCompletePayment = { last, trx, date ->
                            viewModel.completePendingBill(bill, last, trx, date)
                            pendingBillToPay = null
                        }
                    )
                }

                if (showBatchPayDialog && selectedPendingBills.isNotEmpty()) {
                    BatchPayPendingDialog(
                        selectedBills = selectedPendingBills,
                        recentLastNumbers = uiState.recentLastNumbers,
                        onDismiss = { showBatchPayDialog = false },
                        onCompleteBatchPayment = { last, trx, date ->
                            viewModel.completePendingBillsBatch(selectedPendingBills, last, trx, date)
                            showBatchPayDialog = false
                            isPendingBatchMode = false
                            selectedPendingIds = emptySet()
                        }
                    )
                }

                pendingBillToEdit?.let { bill ->
                    EditPendingBillDialog(
                        bill = bill,
                        onDismiss = { pendingBillToEdit = null },
                        onSave = { updated ->
                            viewModel.updateBillDirect(updated)
                            pendingBillToEdit = null
                        }
                    )
                }

                if (uiState.receiptBill != null) {
                    ReceiptDialog(
                        bill = uiState.receiptBill!!,
                        onDismiss = { viewModel.selectBillForReceipt(null) },
                        onEdit = {
                            val b = uiState.receiptBill
                            viewModel.selectBillForReceipt(null)
                            billToEditByDialog = b
                        }
                    )
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun SearchBillsField(
        query: String,
        onQueryChange: (String) -> Unit
    ) {
        val appColors = MaterialTheme.appColors
        val strings = MaterialTheme.appStrings
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(strings.searchPlaceholder, fontSize = 13.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.searchPlaceholder,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = strings.clearDesc, modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("top_search_bills_input"),
            shape = RoundedCornerShape(12.dp),
            textStyle = TextStyle(fontSize = 13.sp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = appColors.cardSurface,
                focusedContainerColor = appColors.cardSurface,
                unfocusedBorderColor = appColors.cardBorder,
                focusedBorderColor = MaterialTheme.colorScheme.primary
            )
        )
    }

    private fun triggerExcelExport(context: Context, csvContent: String, totalCount: Int, emptyToastMessage: String) {
        if (totalCount == 0 || csvContent.isEmpty()) {
            Toast.makeText(context, emptyToastMessage, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "Electricity_Bill_Report.csv")
            file.writeText(csvContent, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Electricity_Bill_Report.csv")
                putExtra(Intent.EXTRA_TEXT, "Electricity Bill Daily Report (Excel / CSV)")
                clipData = ClipData.newRawUri("Electricity_Bill_Report.csv", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Export Excel / CSV").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Electricity_Bill_Report.csv")
                putExtra(Intent.EXTRA_TEXT, csvContent)
            }
            context.startActivity(Intent.createChooser(fallbackIntent, "Share Excel Report"))
        }
    }
}
