package com.example.ui.components

import android.app.DatePickerDialog
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.BillEntity
import com.example.data.model.extractTrxIdFromClipboard
import com.example.data.model.normalizeTrxId
import com.example.ui.BillUiState
import com.example.ui.EXACT_BILL_NUMBER_LENGTH
import com.example.ui.PendingFormState
import com.example.ui.getTodayDateFormatted
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

fun LazyListScope.pendingSectionItems(
    state: BillUiState,
    pendingFormState: PendingFormState,
    isBatchSelectMode: Boolean,
    selectedPendingIds: Set<Long>,
    onToggleBatchSelectMode: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onTogglePendingItemSelection: (Long) -> Unit,
    onPendingAccountChanged: (String) -> Unit,
    onValidatePendingAccountForNext: () -> Boolean,
    onPendingAmountChanged: (String) -> Unit,
    onSubmitPending: () -> Unit,
    onClearPending: () -> Unit,
    onPendingSearchChanged: (String) -> Unit,
    onPayBillClick: (BillEntity) -> Unit,
    onEditPendingClick: (BillEntity) -> Unit,
    onDeletePendingClick: (BillEntity) -> Unit,
    onScrollToTop: () -> Unit
) {
    item(key = "pending_summary_card") {
        Spacer(modifier = Modifier.height(4.dp))
        PendingSummaryCard(
            pendingCount = state.pendingCount,
            pendingTotalSum = state.pendingTotalSum
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    item(key = "pending_entry_form") {
        PendingBillEntryForm(
            formState = pendingFormState,
            onAccountChanged = onPendingAccountChanged,
            onValidateAccountForNext = onValidatePendingAccountForNext,
            onAmountChanged = onPendingAmountChanged,
            onSubmit = onSubmitPending,
            onClear = onClearPending,
            onScrollToTop = onScrollToTop
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    item(key = "pending_search_header") {
        val appColors = MaterialTheme.appColors
        val strings = MaterialTheme.appStrings

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.pendingListTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(appColors.amberContainer)
                        .border(0.8.dp, appColors.amberAccent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${state.filteredPendingBills.size}",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.amberContent
                    )
                }
            }

            if (state.filteredPendingBills.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isBatchSelectMode) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(appColors.amberContainer)
                                .border(0.8.dp, appColors.amberAccent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable { onToggleSelectAll() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("batch_select_all_button")
                        ) {
                            Text(
                                text = strings.batchSelectAllBtn,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.amberContent
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(appColors.chipBackground)
                                .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(8.dp))
                                .clickable { onToggleBatchSelectMode() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("batch_select_cancel_button")
                        ) {
                            Text(
                                text = strings.cancelBtn,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = appColors.textSecondary
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(appColors.chipBackground)
                                .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(8.dp))
                                .clickable { onToggleBatchSelectMode() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("batch_select_toggle_button")
                        ) {
                            Text(
                                text = strings.batchSelectBtn,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = state.pendingSearchQuery,
            onValueChange = onPendingSearchChanged,
            placeholder = { Text(strings.pendingSearchPlaceholder, fontSize = 13.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.pendingSearchPlaceholder,
                    tint = appColors.amberAccent,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (state.pendingSearchQuery.isNotEmpty()) {
                    IconButton(onClick = { onPendingSearchChanged("") }, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = strings.clearDesc, modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pending_search_input"),
            shape = RoundedCornerShape(12.dp),
            textStyle = TextStyle(fontSize = 13.sp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = appColors.cardSurface,
                focusedContainerColor = appColors.cardSurface,
                unfocusedBorderColor = appColors.cardBorder,
                focusedBorderColor = appColors.amberAccent
            )
        )

        Spacer(modifier = Modifier.height(10.dp))
    }

    if (state.filteredPendingBills.isEmpty()) {
        item(key = "pending_empty_state") {
            EmptyPendingState(isSearching = state.pendingSearchQuery.isNotBlank())
        }
    } else {
        items(
            items = state.filteredPendingBills,
            key = { bill -> "pending_bill_${bill.id}" }
        ) { bill ->
            val isSelected = selectedPendingIds.contains(bill.id)
            PendingBillCard(
                bill = bill,
                isDuplicate = (state.allAccCounts[bill.acc] ?: 0) > 1,
                isSelectionMode = isBatchSelectMode,
                isSelected = isSelected,
                onToggleSelect = { onTogglePendingItemSelection(bill.id) },
                onPayClick = { onPayBillClick(bill) },
                onEditClick = { onEditPendingClick(bill) },
                onDeleteClick = { onDeletePendingClick(bill) }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun PendingSummaryCard(
    pendingCount: Int,
    pendingTotalSum: Double,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val cardShape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(appColors.pendingHeroBg)
            .border(BorderStroke(1.dp, appColors.pendingHeroBorder), cardShape)
            .padding(16.dp)
            .testTag("pending_summary_card"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.pendingHeroTitle,
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "৳ " + formatCurrency(pendingTotalSum),
                color = Color.White,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF78350F).copy(alpha = 0.65f))
                    .border(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFBBF24))
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = strings.pendingHeroBadge,
                    color = Color(0xFFFDE68A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$pendingCount ${strings.billsUnit}",
                color = Color.White,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PendingBillEntryForm(
    formState: PendingFormState,
    onAccountChanged: (String) -> Unit,
    onValidateAccountForNext: () -> Boolean,
    onAmountChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onScrollToTop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    val accountFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }
    val row1BringIntoView = remember { BringIntoViewRequester() }
    val row2BringIntoView = remember { BringIntoViewRequester() }

    var focusedRow by remember { mutableIntStateOf(0) }
    var focusTick by remember { mutableIntStateOf(0) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    LaunchedEffect(focusedRow, focusTick, imeBottomPx) {
        if (imeBottomPx > 0 && focusedRow > 0) {
            delay(50)
            when (focusedRow) {
                1 -> row1BringIntoView.bringIntoView()
                2 -> row2BringIntoView.bringIntoView()
            }
        }
    }

    val accLength = formState.account.trim().length
    val isAccValid = accLength == EXACT_BILL_NUMBER_LENGTH

    FintechCard(
        modifier = modifier.testTag("pending_entry_form_card"),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 16.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(appColors.amberAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.pendingEntryFormTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            formState.accountError != null -> appColors.errorBg
                            isAccValid -> appColors.emeraldContainer
                            else -> appColors.chipBackground
                        }
                    )
                    .border(
                        width = 0.8.dp,
                        color = when {
                            formState.accountError != null -> appColors.errorBorder
                            isAccValid -> appColors.emeraldAccent.copy(alpha = 0.45f)
                            else -> appColors.cardBorder
                        },
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                if (isAccValid) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = appColors.emeraldAccent,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = if (isAccValid) "$accLength/13" else "$accLength/13 ${strings.digitsUnit}",
                    fontSize = 10.sp,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        formState.accountError != null -> appColors.errorText
                        isAccValid -> appColors.emeraldAccent
                        else -> appColors.textSecondary
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (formState.isDuplicate) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(appColors.errorBg)
                    .border(1.dp, appColors.errorBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${strings.duplicateWarningPrefix}${formState.account}${strings.duplicateWarningSuffix}",
                    color = appColors.errorText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(row1BringIntoView),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = formState.account,
                onValueChange = onAccountChanged,
                label = { Text(strings.billNumberLabel, fontSize = 11.sp) },
                isError = formState.accountError != null,
                modifier = Modifier
                    .weight(1.38f)
                    .focusRequester(accountFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 1
                            focusTick++
                        }
                    }
                    .testTag("pending_account_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = {
                        if (onValidateAccountForNext()) {
                            amountFocusRequester.requestFocus()
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    focusedBorderColor = when {
                        formState.accountError != null || formState.isDuplicate -> MaterialTheme.colorScheme.error
                        isAccValid -> appColors.emeraldAccent
                        else -> appColors.amberAccent
                    },
                    unfocusedBorderColor = when {
                        formState.accountError != null -> MaterialTheme.colorScheme.error
                        isAccValid -> appColors.emeraldAccent.copy(alpha = 0.65f)
                        else -> appColors.cardBorder
                    }
                )
            )

            OutlinedTextField(
                value = formState.amount,
                onValueChange = onAmountChanged,
                label = { Text(strings.amountLabel, fontSize = 11.sp) },
                prefix = {
                    Text(
                        text = "৳",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.amberAccent
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(amountFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 2
                            focusTick++
                        }
                    }
                    .testTag("pending_amount_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSubmit()
                        if (isAccValid) {
                            onScrollToTop()
                            accountFocusRequester.requestFocus()
                        }
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    focusedBorderColor = appColors.amberAccent,
                    unfocusedBorderColor = appColors.cardBorder
                )
            )
        }

        if (formState.accountError != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formState.accountError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("pending_account_error_text")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(row2BringIntoView),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    keyboardController?.hide()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSubmit()
                    if (isAccValid) {
                        onScrollToTop()
                        accountFocusRequester.requestFocus()
                    }
                },
                modifier = Modifier
                    .weight(1.55f)
                    .height(48.dp)
                    .testTag("submit_pending_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = appColors.amberAccent,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.savePendingBtn,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = {
                    keyboardController?.hide()
                    onClear()
                    onScrollToTop()
                    accountFocusRequester.requestFocus()
                },
                modifier = Modifier
                    .weight(0.9f)
                    .height(48.dp)
                    .testTag("clear_pending_form_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, appColors.cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = appColors.chipBackground,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.clearBtn, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun PendingBillCard(
    bill: BillEntity,
    isDuplicate: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onPayClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    FintechCard(
        modifier = modifier
            .then(
                if (isSelectionMode) {
                    Modifier.clickable { onToggleSelect() }
                } else {
                    Modifier
                }
            )
            .testTag("pending_bill_card_${bill.id}"),
        shape = RoundedCornerShape(14.dp),
        borderColor = if (isSelectionMode && isSelected) appColors.amberAccent else appColors.cardBorder,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = appColors.amberAccent,
                        uncheckedColor = appColors.textSecondary
                    ),
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("pending_checkbox_${bill.id}")
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = bill.acc,
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(appColors.amberContainer)
                            .border(0.7.dp, appColors.amberAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = strings.pendingBadge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = appColors.amberContent
                        )
                    }

                    if (isDuplicate) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(appColors.errorBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = strings.duplicateBadge,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.errorText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "৳ " + formatCurrency(bill.amount),
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = appColors.amberAccent
                    )
                    Text(
                        text = "${strings.pendingAddedDatePrefix} ${bill.date}",
                        fontSize = 11.sp,
                        color = appColors.textSecondary
                    )
                }
            }

            if (!isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = onPayClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = appColors.emeraldAccent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("pay_pending_button_${bill.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.payNowBtn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(appColors.iconEditBg)
                            .testTag("edit_pending_button_${bill.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = strings.pendingEditDialogTitle,
                            tint = appColors.amberAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(appColors.iconDeleteBg)
                            .testTag("delete_pending_button_${bill.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = strings.deleteConfirmBtn,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BatchPayBottomBar(
    selectedBills: List<BillEntity>,
    onPaySelectedClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val totalAmount = remember(selectedBills) { selectedBills.sumOf { it.amount } }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = appColors.navBarBg
    ) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = appColors.navDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${selectedBills.size} ${strings.batchPayBillsUnit}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = appColors.textSecondary
                    )
                    Text(
                        text = "৳ " + formatCurrency(totalAmount),
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = appColors.amberAccent
                    )
                }

                Button(
                    onClick = onPaySelectedClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = appColors.emeraldAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("batch_pay_selected_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${strings.batchPaySelectedPrefix} (${selectedBills.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPendingState(isSearching: Boolean) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    FintechCard(
        shape = RoundedCornerShape(16.dp),
        contentPadding = 26.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(appColors.amberContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_pending),
                    contentDescription = null,
                    tint = appColors.amberAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isSearching) strings.emptySearchTitle else strings.emptyPendingTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isSearching) strings.emptyPendingSearchSub else strings.emptyPendingSub,
                fontSize = 12.sp,
                color = appColors.textSecondary
            )
        }
    }
}

@Composable
fun PayPendingBillDialog(
    bill: BillEntity,
    recentLastNumbers: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onCompletePayment: (last: String, trx: String, date: String) -> Unit
) {
    val strings = MaterialTheme.appStrings
    PaymentCompletionDialogContent(
        dialogTag = "pay_pending_dialog",
        title = strings.payPendingDialogTitle,
        subtitle = "${bill.acc} • ৳${formatCurrency(bill.amount)}",
        initialLast = bill.last,
        initialTrx = normalizeTrxId(bill.trx),
        recentLastNumbers = recentLastNumbers,
        confirmButtonText = strings.payPendingCompleteBtn,
        onDismiss = onDismiss,
        onConfirm = onCompletePayment
    )
}

@Composable
fun BatchPayPendingDialog(
    selectedBills: List<BillEntity>,
    recentLastNumbers: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onCompleteBatchPayment: (last: String, trx: String, date: String) -> Unit
) {
    val strings = MaterialTheme.appStrings
    val totalSum = remember(selectedBills) { selectedBills.sumOf { it.amount } }
    PaymentCompletionDialogContent(
        dialogTag = "batch_pay_pending_dialog",
        title = strings.batchPayDialogTitle,
        subtitle = "${selectedBills.size} ${strings.batchPayBillsUnit} • ৳${formatCurrency(totalSum)}",
        initialLast = "",
        initialTrx = "",
        recentLastNumbers = recentLastNumbers,
        confirmButtonText = "${strings.batchPaySelectedPrefix} (${selectedBills.size})",
        onDismiss = onDismiss,
        onConfirm = onCompleteBatchPayment
    )
}

private fun readTrxFromClipboard(context: Context, emptyToast: String): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val text = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    val extracted = extractTrxIdFromClipboard(text)
    if (extracted.isEmpty()) {
        Toast.makeText(context, emptyToast, Toast.LENGTH_SHORT).show()
        return null
    }
    return extracted
}

@Composable
private fun PaymentCompletionDialogContent(
    dialogTag: String,
    title: String,
    subtitle: String,
    initialLast: String,
    initialTrx: String,
    recentLastNumbers: List<String>,
    confirmButtonText: String,
    onDismiss: () -> Unit,
    onConfirm: (last: String, trx: String, date: String) -> Unit
) {
    val context = LocalContext.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val todayFormatted = remember { getTodayDateFormatted() }
    val yesterdayFormatted = remember {
        val yCal = Calendar.getInstance()
        yCal.add(Calendar.DAY_OF_YEAR, -1)
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(yCal.time)
    }

    var last by remember { mutableStateOf(initialLast) }
    var trx by remember { mutableStateOf(initialTrx) }
    var date by remember { mutableStateOf(todayFormatted) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val trxFocusRequester = remember { FocusRequester() }

    val submitPayment: () -> Unit = {
        if (last.trim().isEmpty() || trx.trim().isEmpty()) {
            errorMsg = strings.payPendingValidationError
        } else {
            onConfirm(last.trim(), normalizeTrxId(trx), date.ifBlank { todayFormatted })
        }
    }
    val latestSubmitPayment by rememberUpdatedState(submitPayment)

    val datePickerDialog = remember(context) {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                date = String.format(Locale.US, "%02d/%02d/%04d", dayOfMonth, month + 1, year)
                if (last.trim().isNotEmpty() && trx.trim().isNotEmpty()) {
                    latestSubmitPayment()
                }
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag(dialogTag),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 18.dp
        ) {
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
                            .clip(CircleShape)
                            .background(appColors.emeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = appColors.emeraldAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = appColors.amberAccent
                        )
                    }
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.cancelBtn)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (errorMsg != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(appColors.errorBg)
                        .border(1.dp, appColors.errorBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = errorMsg ?: "",
                        color = appColors.errorText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = last,
                onValueChange = {
                    last = it
                    errorMsg = null
                },
                label = { Text("${strings.last4Label}*", fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pay_dialog_last_input"),
                singleLine = true,
                textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { trxFocusRequester.requestFocus() }
                ),
                shape = RoundedCornerShape(10.dp)
            )

            if (recentLastNumbers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentLast4Label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = appColors.textSecondary
                    )
                    for (chipLast in recentLastNumbers) {
                        val isChipSelected = last.trim() == chipLast
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (isChipSelected) MaterialTheme.colorScheme.primaryContainer
                                    else appColors.chipBackground
                                )
                                .border(
                                    1.dp,
                                    if (isChipSelected) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable {
                                    last = chipLast
                                    errorMsg = null
                                    trxFocusRequester.requestFocus()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("recent_last_chip_$chipLast")
                        ) {
                            Text(
                                text = chipLast,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isChipSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = trx,
                onValueChange = {
                    trx = it
                    errorMsg = null
                },
                label = { Text("${strings.trxLabel}*", fontSize = 11.sp) },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val pasted = readTrxFromClipboard(context, strings.clipboardEmptyToast)
                                if (pasted != null) {
                                    trx = pasted
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("paste_trx_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_content_paste),
                                contentDescription = strings.pasteTrxDesc,
                                modifier = Modifier.size(16.dp),
                                tint = appColors.amberAccent
                            )
                        }
                        IconButton(
                            onClick = {
                                trx = "TX" + UUID.randomUUID().toString().substring(0, 8).uppercase(Locale.ROOT)
                                errorMsg = null
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_autorenew),
                                contentDescription = strings.autoTrxDesc,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(trxFocusRequester)
                    .testTag("pay_dialog_trx_input"),
                singleLine = true,
                textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { submitPayment() }
                ),
                shape = RoundedCornerShape(10.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text(strings.editDateCalendarLabel, fontSize = 11.sp) },
                    trailingIcon = {
                        IconButton(onClick = { datePickerDialog.show() }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_calendar_month),
                                contentDescription = strings.calendarPopupDesc,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("pay_dialog_date_input"),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    shape = RoundedCornerShape(10.dp)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isToday = date == todayFormatted
                    val isYesterday = date == yesterdayFormatted

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primaryContainer
                                else appColors.chipBackground
                            )
                            .border(
                                1.dp,
                                if (isToday) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { date = todayFormatted },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.todayChip,
                            fontSize = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) MaterialTheme.colorScheme.primary else appColors.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isYesterday) MaterialTheme.colorScheme.primaryContainer
                                else appColors.chipBackground
                            )
                            .border(
                                1.dp,
                                if (isYesterday) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { date = yesterdayFormatted },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.yesterdayChip,
                            fontSize = 11.sp,
                            fontWeight = if (isYesterday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isYesterday) MaterialTheme.colorScheme.primary else appColors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = submitPayment,
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .testTag("pay_pending_confirm_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = appColors.emeraldAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = confirmButtonText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.8f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, appColors.cardBorder)
                ) {
                    Text(strings.cancelBtn, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun EditPendingBillDialog(
    bill: BillEntity,
    onDismiss: () -> Unit,
    onSave: (BillEntity) -> Unit
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val isEn = strings.language == AppLanguage.EN

    var account by remember { mutableStateOf(bill.acc) }
    var amount by remember {
        mutableStateOf(
            if (bill.amount % 1.0 == 0.0) bill.amount.toLong().toString() else bill.amount.toString()
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val amountFocusRequester = remember { FocusRequester() }

    val performSave: () -> Unit = {
        val accClean = account.trim()
        val amtClean = amount.trim().toDoubleOrNull()
        if (accClean.length != EXACT_BILL_NUMBER_LENGTH) {
            errorMsg = if (isEn) {
                "Bill number must be exactly 13 digits! (${accClean.length}/13)"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! (${accClean.length}/13)"
            }
        } else if (amtClean == null || amtClean <= 0.0) {
            errorMsg = if (isEn) "Enter a valid amount!" else "সঠিক টাকার পরিমাণ দিন!"
        } else {
            onSave(bill.copy(acc = accClean, amount = amtClean, isPaid = false))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag("edit_pending_bill_dialog"),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 18.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(appColors.amberContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = appColors.amberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.pendingEditDialogTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.cancelBtn)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (errorMsg != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(appColors.errorBg)
                        .border(1.dp, appColors.errorBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = errorMsg ?: "",
                        color = appColors.errorText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = account,
                    onValueChange = {
                        account = it.filter { ch -> ch.isDigit() }.take(EXACT_BILL_NUMBER_LENGTH)
                        errorMsg = null
                    },
                    label = { Text(strings.billNumberLabel, fontSize = 11.sp) },
                    modifier = Modifier.weight(1.38f),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { amountFocusRequester.requestFocus() }
                    ),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = it
                        errorMsg = null
                    },
                    label = { Text(strings.amountLabel, fontSize = 11.sp) },
                    prefix = {
                        Text(
                            text = "৳",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = appColors.amberAccent
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(amountFocusRequester),
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { performSave() }
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = performSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = appColors.amberAccent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.editSaveBtn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, appColors.cardBorder)
                ) {
                    Text(strings.cancelBtn, fontSize = 13.sp)
                }
            }
        }
    }
}
