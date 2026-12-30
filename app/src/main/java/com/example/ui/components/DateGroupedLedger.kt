package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BillEntity
import com.example.data.model.normalizeTrxId
import com.example.ui.BillUiState
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings

fun LazyListScope.ledgerSectionItems(
    state: BillUiState,
    onToggleDateGroup: (String) -> Unit,
    onEditRecord: (BillEntity) -> Unit,
    onRequestDelete: (BillEntity) -> Unit,
    onReceiptClick: (BillEntity) -> Unit,
    onExportExcelClick: () -> Unit
) {
    item(key = "ledger_action_header") {
        val appColors = MaterialTheme.appColors
        val strings = MaterialTheme.appStrings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.searchQuery.isNotBlank()) "${strings.ledgerSearchResultsTitle} (${state.filteredBills.size})"
                else "${strings.ledgerAllRecordsTitle} (${state.filteredBills.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Button(
                onClick = onExportExcelClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = appColors.emeraldAccent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("direct_excel_export_button")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_table_chart),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = strings.exportExcelBtn,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (state.groupedBills.isEmpty()) {
        item(key = "ledger_empty") {
            EmptyRecordsState(isSearching = state.searchQuery.isNotEmpty())
        }
        return
    }

    state.groupedBills.forEach { (dateKey, billsInDate) ->
        val isExpanded = state.expandedDates.contains(dateKey)
        val visibleBills = if (isExpanded || billsInDate.size <= 2) billsInDate else billsInDate.takeLast(2)
        val dailyTotal = state.dailyTotals[dateKey] ?: 0.0

        item(key = "date_hdr_$dateKey") {
            DateGroupHeaderRow(
                dateKey = dateKey,
                totalBills = billsInDate.size,
                isExpanded = isExpanded,
                onToggle = { onToggleDateGroup(dateKey) }
            )
        }

        itemsIndexed(
            items = visibleBills,
            key = { _, bill -> bill.id }
        ) { index, bill ->
            val isDuplicate = (state.accCounts[bill.acc.trim()] ?: 0) > 1
            CompactBillRowItem(
                index = index + 1,
                bill = bill,
                isDuplicate = isDuplicate,
                onEdit = { onEditRecord(bill) },
                onDelete = { onRequestDelete(bill) },
                onReceipt = { onReceiptClick(bill) }
            )
        }

        item(key = "date_ftr_$dateKey") {
            DateGroupFooterRow(
                totalBills = billsInDate.size,
                dailyTotalAmount = dailyTotal
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DateGroupHeaderRow(
    dateKey: String,
    totalBills: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(appColors.groupHeaderBg)
            .border(BorderStroke(1.dp, appColors.cardBorder), shape)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("date_group_$dateKey"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = R.drawable.ic_calendar_today),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = dateKey,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (totalBills > 2 && !isExpanded) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(appColors.amberContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${strings.last2BadgePrefix}$totalBills",
                        fontSize = 10.sp,
                        color = appColors.amberContent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (totalBills > 2) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(appColors.cardSurface)
                    .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (isExpanded) strings.collapseBtn else "${strings.showAllBtnPrefix} ($totalBills)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = appColors.textSecondary
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = appColors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        } else {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = appColors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DateGroupFooterRow(
    totalBills: Int,
    dailyTotalAmount: Double
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(appColors.groupFooterBg)
            .border(BorderStroke(1.dp, appColors.cardBorder), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${strings.dailyTotalPrefix} ($totalBills ${strings.billsUnit})",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = appColors.groupFooterText
        )
        Text(
            text = "৳" + formatCurrency(dailyTotalAmount),
            fontFamily = PlusJakartaFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = appColors.emeraldAccent
        )
    }
}

@Composable
private fun CompactBillRowItem(
    index: Int,
    bill: BillEntity,
    isDuplicate: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReceipt: () -> Unit
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDuplicate) appColors.errorBg else appColors.rowSurface)
            .border(0.6.dp, if (isDuplicate) appColors.errorBorder else appColors.rowDivider)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("bill_row_${bill.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(appColors.chipBackground)
                    .border(0.6.dp, appColors.cardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = index.toString(),
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = appColors.textSecondary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = bill.acc,
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDuplicate) appColors.errorText else MaterialTheme.colorScheme.onSurface
                    )

                    if (isDuplicate) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(appColors.errorBorder.copy(alpha = 0.55f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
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

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (bill.last.isNotEmpty()) {
                        Text(
                            text = "${strings.lastPrefix} ${bill.last}",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.sp,
                            color = appColors.textSecondary
                        )
                    }
                    val displayTrx = normalizeTrxId(bill.trx)
                    if (displayTrx.isNotEmpty()) {
                        Text(
                            text = "TRX: $displayTrx",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 10.sp,
                            color = appColors.textSecondary
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "৳" + formatCurrency(bill.amount),
                fontFamily = PlusJakartaFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = appColors.emeraldAccent
            )

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onReceipt,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(appColors.iconReceiptBg)
                    .testTag("receipt_button_${bill.id}")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_receipt),
                    contentDescription = strings.receiptSubtitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(appColors.iconEditBg)
                    .testTag("edit_button_${bill.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = strings.editDialogTitle,
                    tint = appColors.amberAccent,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(appColors.iconDeleteBg)
                    .testTag("delete_button_${bill.id}")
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

@Composable
fun DeleteBillConfirmDialog(
    bill: BillEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = MaterialTheme.appStrings
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.deleteConfirmTitle, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "${strings.accountFieldPrefix} ${bill.acc}\n${strings.amountFieldPrefix} ৳${formatCurrency(bill.amount)}\n${strings.dateFieldPrefix} ${bill.date}\n\n${strings.deleteConfirmBodyPrompt}"
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(strings.deleteConfirmBtn, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn)
            }
        }
    )
}

@Composable
private fun EmptyRecordsState(isSearching: Boolean) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    FintechCard(
        shape = RoundedCornerShape(16.dp),
        contentPadding = 28.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_receipt),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isSearching) strings.emptySearchTitle else strings.emptyRecordsTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isSearching) strings.emptySearchSub else strings.emptyRecordsSub,
                fontSize = 12.sp,
                color = appColors.textSecondary
            )
        }
    }
}
