package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.BillUiState
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import kotlin.math.max

@Composable
fun AnalyticsTabContent(
    state: BillUiState,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = appColors.cardBorder
    val labelTextColorArgb = appColors.textSecondary.toArgb()

    val dailySums = remember(state.allBills) {
        state.allBills
            .groupBy { it.date }
            .mapValues { (_, bills) -> bills.sumOf { it.amount } }
            .toList()
            .takeLast(7)
    }

    val maxDailyAmount = remember(dailySums) {
        max(1.0, dailySums.maxOfOrNull { it.second } ?: 1.0)
    }

    val avgAmount = remember(state.allBills) {
        if (state.totalBillsCount > 0) state.totalAmountSum / state.totalBillsCount else 0.0
    }

    val activeDaysCount = remember(state.allBills) {
        state.allBills.map { it.date }.distinct().size
    }

    val topAccounts = remember(state.allBills) {
        state.allBills
            .groupBy { it.acc }
            .map { (acc, bills) -> Triple(acc, bills.size, bills.sumOf { it.amount }) }
            .sortedByDescending { it.second }
            .take(5)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analytics_tab_content")
    ) {
        FintechCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = 16.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_bar_chart),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.analyticsTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.analyticsSubtitle,
                        fontSize = 11.sp,
                        color = appColors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatSummaryTile(
                    title = strings.avgBillTitle,
                    value = "৳" + formatCurrency(avgAmount),
                    sub = strings.avgBillSub,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryTile(
                    title = strings.activeDaysTitle,
                    value = "$activeDaysCount ${strings.daysUnit}",
                    sub = strings.activeDaysSub,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Crisp Solid Indigo Collection Bar Chart Card
        FintechCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = 16.dp
        ) {
            Text(
                text = strings.dailyChartTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (dailySums.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(appColors.subtleSurface)
                        .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(strings.noDailyChartData, fontSize = 12.sp, color = appColors.textSecondary)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(appColors.subtleSurface)
                        .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    val labelPaint = remember(labelTextColorArgb) {
                        android.graphics.Paint().apply {
                            color = labelTextColorArgb
                            textSize = 24f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                    }

                    Canvas(modifier = Modifier.fillMaxWidth().height(155.dp)) {
                        val chartHeight = size.height - 36f
                        // Clean subtle horizontal reference lines
                        for (step in 1..3) {
                            val lineY = chartHeight * (1f - step / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, lineY),
                                end = Offset(size.width, lineY),
                                strokeWidth = 1.5f
                            )
                        }

                        val barWidth = size.width / (dailySums.size * 2f)
                        dailySums.forEachIndexed { index, (dateStr, totalAmt) ->
                            val x = (index * 2f + 0.5f) * barWidth
                            val barHeight = ((totalAmt / maxDailyAmount) * chartHeight).toFloat().coerceAtLeast(8f)
                            val y = chartHeight - barHeight

                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(8f, 8f)
                            )

                            val dateShort = dateStr.substringBeforeLast("/")
                            drawContext.canvas.nativeCanvas.drawText(
                                dateShort,
                                x + barWidth / 2f,
                                size.height - 4f,
                                labelPaint
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Top Billing Accounts Leaderboard
        FintechCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = 16.dp
        ) {
            Text(
                text = strings.topAccountsTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (topAccounts.isEmpty()) {
                Text(strings.noRecordsYet, fontSize = 12.sp, color = appColors.textSecondary)
            } else {
                topAccounts.forEachIndexed { idx, (acc, count, total) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(appColors.subtleSurface)
                            .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${idx + 1}. $acc",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$count ${strings.billsPaidSuffix}",
                                fontSize = 11.sp,
                                color = appColors.textSecondary
                            )
                        }
                        Text(
                            text = "৳" + formatCurrency(total),
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = appColors.emeraldAccent
                        )
                    }
                    if (idx < topAccounts.lastIndex) {
                        Spacer(modifier = Modifier.height(7.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsDialog(
    state: BillUiState,
    onDismiss: () -> Unit
) {
    val strings = MaterialTheme.appStrings
    Dialog(onDismissRequest = onDismiss) {
        FintechCard(
            modifier = Modifier.testTag("analytics_dialog"),
            shape = RoundedCornerShape(18.dp),
            contentPadding = 16.dp
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.cancelBtn)
                    }
                }
                AnalyticsTabContent(state = state)
            }
        }
    }
}

@Composable
private fun StatSummaryTile(
    title: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(appColors.subtleSurface)
            .border(0.8.dp, appColors.cardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column {
            Text(text = title, fontSize = 10.sp, color = appColors.textSecondary, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(text = sub, fontSize = 10.sp, color = appColors.textSecondary)
        }
    }
}
