package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.BillEntity
import com.example.data.model.normalizeTrxId
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings

@Composable
fun ReceiptDialog(
    bill: BillEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit = {}
) {
    val context = LocalContext.current
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val receiptText = buildReceiptString(bill)

    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag("receipt_dialog"),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 18.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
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
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bolt),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.receiptTitleEn,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.receiptSubtitle,
                                fontSize = 11.sp,
                                color = appColors.textSecondary
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.cancelBtn)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Crisp Receipt Slip Inner Container
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(appColors.subtleSurface)
                        .border(1.dp, appColors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.receiptTotalPaid,
                            fontSize = 11.sp,
                            color = appColors.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "৳" + formatCurrency(bill.amount),
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = appColors.emeraldAccent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(appColors.emeraldContainer)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = appColors.emeraldAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PAID",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = appColors.emeraldAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = appColors.cardBorder)
                    Spacer(modifier = Modifier.height(14.dp))

                    ReceiptDetailRow(label = strings.receiptBillNo, value = bill.acc)
                    if (bill.last.isNotEmpty()) {
                        ReceiptDetailRow(label = strings.receiptLast4, value = bill.last)
                    }
                    val displayTrx = normalizeTrxId(bill.trx)
                    if (displayTrx.isNotEmpty()) {
                        ReceiptDetailRow(label = strings.receiptTrxId, value = displayTrx)
                    }
                    ReceiptDetailRow(label = strings.receiptDate, value = bill.date)
                    ReceiptDetailRow(label = strings.receiptProvider, value = bill.utilityProvider)
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onEdit()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("receipt_edit_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, appColors.cardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = appColors.amberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.receiptEditBtn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.amberContent
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { shareReceipt(context, receiptText) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.receiptShareBtn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { copyToClipboard(context, receiptText, strings.receiptCopiedToast) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_receipt_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, appColors.cardBorder)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_content_copy), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.receiptCopyBtn, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(label: String, value: String) {
    val appColors = MaterialTheme.appColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = appColors.textSecondary, fontWeight = FontWeight.Medium)
        Text(
            text = value,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

private fun buildReceiptString(bill: BillEntity): String {
    return """
ELECTRICITY BILL PAYMENT RECEIPT
=================================
Account No : ${bill.acc}
Amount     : ৳${formatCurrency(bill.amount)}
Date       : ${bill.date}
Last No    : ${bill.last.ifEmpty { "N/A" }}
TRX ID     : ${normalizeTrxId(bill.trx).ifEmpty { "N/A" }}
Provider   : ${bill.utilityProvider}
Status     : PAID & RECORDED
=================================
Thank you for your payment!
    """.trimIndent()
}

private fun shareReceipt(context: Context, text: String) {
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Receipt")
    context.startActivity(shareIntent)
}

private fun copyToClipboard(context: Context, text: String, toastMessage: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Bill Receipt", text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}
