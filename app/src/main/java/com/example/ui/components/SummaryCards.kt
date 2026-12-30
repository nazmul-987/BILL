package com.example.ui.components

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.BillUiState
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings
import java.util.Locale

@Composable
fun SummaryDashboard(
    state: BillUiState,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings
    val cardShape = RoundedCornerShape(16.dp)
    val heroTextColor = Color.White
    val heroSubTextColor = Color(0xFFCBD5E1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(appColors.navyHeroBg)
            .border(BorderStroke(1.dp, appColors.navyHeroBorder), cardShape)
            .padding(16.dp)
            .testTag("summary_dashboard_card")
    ) {
        // Top Status Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_bolt),
                        contentDescription = null,
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.totalBalanceLabel,
                    color = heroSubTextColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF064E3B).copy(alpha = 0.75f))
                    .border(0.8.dp, Color(0xFF10B981).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399))
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = strings.liveLedgerBadge,
                    color = Color(0xFFA7F3D0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Hero Figure + Total Bills Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "৳ " + formatCurrency(state.totalAmountSum),
                    fontFamily = PlusJakartaFontFamily,
                    color = heroTextColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${strings.todayLabel}: ৳${formatCurrency(state.todayAmountSum)} (${state.todayBillsCount} ${strings.billsUnit})",
                    fontFamily = PlusJakartaFontFamily,
                    color = heroSubTextColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_receipt),
                    contentDescription = null,
                    tint = Color(0xFFA5B4FC),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${state.totalBillsCount} ${strings.billsUnit}",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = heroTextColor
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.10f))
        Spacer(modifier = Modifier.height(10.dp))

        // Clean 3-Column Metrics Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroMetricColumn(
                title = strings.todayBillsTitle,
                value = "${state.todayBillsCount} ${strings.billsUnit}",
                iconResId = R.drawable.ic_calendar_today,
                accentTint = Color(0xFFA5B4FC),
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(28.dp),
                thickness = 1.dp,
                color = Color.White.copy(alpha = 0.12f)
            )
            HeroMetricColumn(
                title = strings.todayCollectedTitle,
                value = "৳" + formatCurrency(state.todayAmountSum),
                iconResId = R.drawable.ic_wallet,
                accentTint = Color(0xFF34D399),
                modifier = Modifier
                    .weight(1.25f)
                    .padding(horizontal = 8.dp)
            )
            VerticalDivider(
                modifier = Modifier.height(28.dp),
                thickness = 1.dp,
                color = Color.White.copy(alpha = 0.12f)
            )
            HeroMetricColumn(
                title = strings.customersTitle,
                value = "${state.uniqueAccountsCount} ${strings.customersUnit}",
                iconResId = R.drawable.ic_people,
                accentTint = Color(0xFFFCD34D),
                modifier = Modifier
                    .weight(0.95f)
                    .padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun HeroMetricColumn(
    title: String,
    value: String,
    iconResId: Int,
    accentTint: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = iconResId),
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = Color.White,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatCurrency(amount: Double): String {
    return String.format(Locale.US, "%,.2f", amount)
}
