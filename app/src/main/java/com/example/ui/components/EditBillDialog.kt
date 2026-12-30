package com.example.ui.components

import android.app.DatePickerDialog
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.BillEntity
import com.example.data.model.normalizeTrxId
import com.example.ui.EXACT_BILL_NUMBER_LENGTH
import com.example.ui.getTodayDateFormatted
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@Composable
fun EditBillDialog(
    bill: BillEntity,
    onDismiss: () -> Unit,
    onSave: (BillEntity) -> Unit
) {
    val context = LocalContext.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val isEn = strings.language == AppLanguage.EN

    var account by remember { mutableStateOf(bill.acc) }
    var amount by remember {
        mutableStateOf(
            if (bill.amount % 1.0 == 0.0) bill.amount.toLong().toString() else bill.amount.toString()
        )
    }
    var last by remember { mutableStateOf(bill.last) }
    var trx by remember { mutableStateOf(normalizeTrxId(bill.trx)) }
    var date by remember { mutableStateOf(bill.date) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val accountFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }
    val lastFocusRequester = remember { FocusRequester() }
    val trxFocusRequester = remember { FocusRequester() }
    val dateFocusRequester = remember { FocusRequester() }

    val todayFormatted = remember { getTodayDateFormatted() }
    val yesterdayFormatted = remember {
        val yCal = Calendar.getInstance()
        yCal.add(Calendar.DAY_OF_YEAR, -1)
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(yCal.time)
    }

    val performSave: () -> Unit = {
        val accClean = account.trim()
        val amtClean = amount.trim().toDoubleOrNull()

        if (accClean.length != EXACT_BILL_NUMBER_LENGTH) {
            errorMessage = if (isEn) {
                "Bill number must be exactly 13 digits! (${accClean.length}/13)"
            } else {
                "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! (${accClean.length}/13)"
            }
        } else if (amtClean == null || amtClean <= 0.0) {
            errorMessage = if (isEn) "Enter a valid amount!" else "সঠিক টাকার পরিমাণ দিন!"
        } else {
            val updated = bill.copy(
                acc = accClean,
                amount = amtClean,
                last = last.trim(),
                trx = normalizeTrxId(trx),
                date = date.ifBlank { todayFormatted }
            )
            onSave(updated)
        }
    }

    val latestPerformSave by rememberUpdatedState(performSave)

    val datePickerDialog = remember(context) {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formatted = String.format(Locale.US, "%02d/%02d/%04d", dayOfMonth, month + 1, year)
                date = formatted
                latestPerformSave()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag("edit_bill_dialog"),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 18.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header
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
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.editDialogTitle,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${strings.recordHashPrefix}${bill.id}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = appColors.amberContent
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.cancelBtn)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(appColors.errorBg)
                            .border(1.dp, appColors.errorBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = appColors.errorText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Side-by-side Bill No (13 digits) + Amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = account,
                        onValueChange = {
                            account = it.filter { ch -> ch.isDigit() }.take(EXACT_BILL_NUMBER_LENGTH)
                            errorMessage = null
                        },
                        label = { Text(strings.billNumberLabel, fontSize = 11.sp) },
                        modifier = Modifier
                            .weight(1.38f)
                            .focusRequester(accountFocusRequester)
                            .testTag("edit_dialog_account_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                if (account.trim().length != EXACT_BILL_NUMBER_LENGTH) {
                                    errorMessage = if (isEn) {
                                        "Bill number must be exactly 13 digits! (${account.trim().length}/13)"
                                    } else {
                                        "বিল নম্বর ঠিক ১৩ সংখ্যার হতে হবে (কম বা বেশি নয়)! (${account.trim().length}/13)"
                                    }
                                } else {
                                    amountFocusRequester.requestFocus()
                                }
                            }
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = amount,
                        onValueChange = {
                            amount = it
                            errorMessage = null
                        },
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
                            .testTag("edit_dialog_amount_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { trxFocusRequester.requestFocus() }
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Equal-Width Last 4 and TRX ID (weight 1f : 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = last,
                        onValueChange = { last = it },
                        label = { Text(strings.last4Label, fontSize = 11.sp) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(lastFocusRequester)
                            .testTag("edit_dialog_last_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { trxFocusRequester.requestFocus() }
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = trx,
                        onValueChange = { trx = it },
                        label = { Text(strings.trxLabel, fontSize = 11.sp) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    trx = "TX" + UUID.randomUUID().toString().substring(0, 8).uppercase(Locale.ROOT)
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
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(trxFocusRequester)
                            .testTag("edit_dialog_trx_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 13.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { datePickerDialog.show() }
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Compact Date Row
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
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .focusRequester(dateFocusRequester)
                            .testTag("edit_dialog_date_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = PlusJakartaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { datePickerDialog.show() }
                        ),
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
                                    if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isToday) MaterialTheme.colorScheme.primary else appColors.textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isYesterday) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                                fontWeight = if (isYesterday) FontWeight.Bold else FontWeight.Normal,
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
                        onClick = performSave,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("save_edited_bill_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.amberAccent)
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
                            .height(48.dp)
                            .testTag("cancel_edit_bill_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, appColors.cardBorder)
                    ) {
                        Text(strings.cancelBtn, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
