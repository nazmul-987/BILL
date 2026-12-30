package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.BillFormState
import com.example.ui.EXACT_BILL_NUMBER_LENGTH
import com.example.ui.getTodayDateFormatted
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BillEntryForm(
    formState: BillFormState,
    onAccountChanged: (String) -> Unit,
    onValidateAccountForNext: () -> Boolean,
    onAmountChanged: (String) -> Unit,
    onLastChanged: (String) -> Unit,
    onTrxChanged: (String) -> Unit,
    onDateChanged: (String) -> Unit,
    onToggleLastPin: () -> Unit,
    onToggleDatePin: () -> Unit,
    onGenerateTrx: () -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onScrollToTop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val isEditing = formState.editingBillId != null

    val accountFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }
    val lastFocusRequester = remember { FocusRequester() }
    val trxFocusRequester = remember { FocusRequester() }
    val dateFocusRequester = remember { FocusRequester() }

    val row1BringIntoView = remember { BringIntoViewRequester() }
    val row3BringIntoView = remember { BringIntoViewRequester() }
    val row4BringIntoView = remember { BringIntoViewRequester() }

    var focusedRow by remember { mutableIntStateOf(0) }
    var focusTick by remember { mutableIntStateOf(0) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    LaunchedEffect(focusedRow, focusTick, imeBottomPx) {
        if (imeBottomPx > 0 && focusedRow > 0) {
            delay(50)
            when (focusedRow) {
                1 -> row1BringIntoView.bringIntoView()
                2 -> if (formState.isDatePinned) {
                    row4BringIntoView.bringIntoView()
                } else {
                    row3BringIntoView.bringIntoView()
                }
                3 -> row4BringIntoView.bringIntoView()
            }
        }
    }

    val latestOnDateChanged by rememberUpdatedState(onDateChanged)
    val latestOnSubmit by rememberUpdatedState(onSubmit)
    val latestOnScrollToTop by rememberUpdatedState(onScrollToTop)

    val todayFormatted = remember { getTodayDateFormatted() }
    val yesterdayFormatted = remember {
        val yCal = Calendar.getInstance()
        yCal.add(Calendar.DAY_OF_YEAR, -1)
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(yCal.time)
    }

    val datePickerDialog = remember(context) {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formatted = String.format(Locale.US, "%02d/%02d/%04d", dayOfMonth, month + 1, year)
                latestOnDateChanged(formatted)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnSubmit()
                latestOnScrollToTop()
                accountFocusRequester.requestFocus()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    val showDatePicker = remember(datePickerDialog) {
        { dateText: String ->
            val parts = dateText.split("/")
            if (parts.size == 3) {
                val d = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val y = parts[2].toIntOrNull()
                if (d != null && m != null && y != null && m in 1..12 && d in 1..31) {
                    datePickerDialog.updateDate(y, m - 1, d)
                }
            }
            datePickerDialog.show()
        }
    }

    val accLength = formState.account.trim().length
    val isAccValid = accLength == EXACT_BILL_NUMBER_LENGTH

    FintechCard(
        modifier = modifier.testTag("bill_entry_form_card"),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 16.dp
    ) {
        // Form Header with 13-Digit Progress Pill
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
                        .background(if (isEditing) appColors.amberAccent else MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isEditing) strings.editBillEntryTitle else strings.newBillEntryTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(appColors.amberContainer)
                            .border(0.8.dp, appColors.amberAccent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${strings.recordHashPrefix}${formState.editingBillId}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = appColors.amberContent
                        )
                    }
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
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Due Bill Auto-Settlement Banner
        if (formState.matchedPendingBillId != null && formState.matchedPendingAmount != null) {
            val formattedDue = formatCurrency(formState.matchedPendingAmount)
            val bannerText = buildString {
                append(strings.dueMatchBannerPrefix)
                append(formattedDue)
                append(strings.dueMatchBannerSuffix)
                if (formState.matchedPendingCount > 1) {
                    append(" ")
                    append(strings.dueMatchMultiplePrefix)
                    append(formState.matchedPendingCount)
                    append(strings.dueMatchMultipleSuffix)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(appColors.amberContainer)
                    .border(1.dp, appColors.amberAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("due_match_banner"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_pending),
                    contentDescription = null,
                    tint = appColors.amberAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = bannerText,
                    color = appColors.amberContent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Duplicate Paid Account Warning Banner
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

        // ROW 1: 13-digit Bill Number + Amount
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
                    .testTag("account_input"),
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
                        else -> MaterialTheme.colorScheme.primary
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
                        color = appColors.emeraldAccent
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(amountFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 1
                            focusTick++
                        }
                    }
                    .testTag("amount_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = {
                        if (formState.isLastPinned) {
                            trxFocusRequester.requestFocus()
                        } else {
                            lastFocusRequester.requestFocus()
                        }
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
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
                modifier = Modifier.testTag("account_error_text")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ROW 2: Last 4 (with Pin) & TRX ID
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = formState.last,
                onValueChange = onLastChanged,
                label = {
                    Text(
                        text = if (formState.isLastPinned) strings.last4PinnedLabel else strings.last4Label,
                        fontSize = 11.sp
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLastPin()
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (formState.isLastPinned) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .testTag("pin_last_button")
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (formState.isLastPinned) R.drawable.ic_push_pin
                                else R.drawable.ic_push_pin_outline
                            ),
                            contentDescription = if (formState.isLastPinned) strings.unpinLastDesc else strings.pinLastDesc,
                            tint = if (formState.isLastPinned) MaterialTheme.colorScheme.primary else appColors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(lastFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 2
                            focusTick++
                        }
                    }
                    .testTag("last_no_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp,
                    fontWeight = if (formState.isLastPinned) FontWeight.Bold else FontWeight.Normal
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { trxFocusRequester.requestFocus() }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    unfocusedBorderColor = if (formState.isLastPinned) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )

            OutlinedTextField(
                value = formState.trx,
                onValueChange = onTrxChanged,
                label = { Text(strings.trxLabel, fontSize = 11.sp) },
                trailingIcon = {
                    IconButton(
                        onClick = onGenerateTrx,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("generate_trx_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_autorenew),
                            contentDescription = strings.autoTrxDesc,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(trxFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 2
                            focusTick++
                        }
                    }
                    .testTag("trx_id_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = if (formState.isDatePinned) ImeAction.Done else ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = {
                        keyboardController?.hide()
                        showDatePicker(formState.date)
                    },
                    onDone = {
                        keyboardController?.hide()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSubmit()
                        onScrollToTop()
                        accountFocusRequester.requestFocus()
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = appColors.cardBorder
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ROW 3: Date Input + Date Pin Toggle + Quick Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(row3BringIntoView),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = formState.date,
                onValueChange = onDateChanged,
                label = {
                    Text(
                        text = if (formState.isDatePinned) strings.datePinnedLabel else strings.dateLabel,
                        fontSize = 11.sp
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showDatePicker(formState.date) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar_month),
                            contentDescription = strings.calendarPopupDesc,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                modifier = Modifier
                    .weight(1.25f)
                    .focusRequester(dateFocusRequester)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focusedRow = 3
                            focusTick++
                        }
                    }
                    .testTag("date_input"),
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { showDatePicker(formState.date) }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = appColors.inputBg,
                    unfocusedContainerColor = appColors.inputBg,
                    unfocusedBorderColor = if (formState.isDatePinned) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )

            // Date Pin Button (48dp touch target)
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (formState.isDatePinned) MaterialTheme.colorScheme.primaryContainer
                        else appColors.chipBackground
                    )
                    .border(
                        width = 1.dp,
                        color = if (formState.isDatePinned) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleDatePin()
                    }
                    .testTag("pin_date_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        id = if (formState.isDatePinned) R.drawable.ic_push_pin
                        else R.drawable.ic_push_pin_outline
                    ),
                    contentDescription = if (formState.isDatePinned) strings.unpinDateDesc else strings.pinDateDesc,
                    tint = if (formState.isDatePinned) MaterialTheme.colorScheme.primary else appColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Quick Date Chips
            Row(
                modifier = Modifier
                    .weight(0.95f)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isToday = formState.date == todayFormatted
                val isYesterday = formState.date == yesterdayFormatted

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isToday) MaterialTheme.colorScheme.primaryContainer
                            else appColors.chipBackground
                        )
                        .border(
                            1.dp,
                            if (isToday) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onDateChanged(todayFormatted) },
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isYesterday) MaterialTheme.colorScheme.primaryContainer
                            else appColors.chipBackground
                        )
                        .border(
                            1.dp,
                            if (isYesterday) MaterialTheme.colorScheme.primary else appColors.cardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onDateChanged(yesterdayFormatted) },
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

        Spacer(modifier = Modifier.height(12.dp))

        // ROW 4: Clean Primary Indigo CTA & Outlined Clear Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(row4BringIntoView),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isDueMatch = !isEditing && formState.matchedPendingBillId != null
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
                    .testTag("submit_record_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isEditing -> appColors.amberAccent
                        isDueMatch -> appColors.emeraldAccent
                        else -> MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (isEditing || isDueMatch) Color.White else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = if (isEditing) Icons.Default.Edit else Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isEditing -> strings.saveUpdateBtn
                        isDueMatch -> strings.saveSettleDueBtn
                        else -> strings.saveEntryBtn
                    },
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
                    .testTag("clear_form_button"),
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
                Text(if (isEditing) strings.cancelBtn else strings.clearBtn, fontSize = 13.sp)
            }
        }
    }
}
