package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.appColors
import com.example.ui.theme.appStrings

enum class AppTab(
    val label: String,
    val iconRes: Int,
    val testTag: String
) {
    ENTRY("এন্ট্রি", R.drawable.ic_nav_entry, "nav_tab_entry"),
    PENDING("বকেয়া", R.drawable.ic_nav_pending, "nav_tab_pending"),
    LEDGER("তালিকা", R.drawable.ic_nav_ledger, "nav_tab_ledger"),
    ANALYTICS("চার্ট", R.drawable.ic_nav_chart, "nav_tab_analytics"),
    TOOLS("টুলস", R.drawable.ic_nav_tools, "nav_tab_tools")
}

/**
 * High-performance flat surface card with crisp 1dp hairline border.
 * Avoids offscreen shadow layers and alpha-blended glass overdraw for zero-lag scrolling.
 */
@Composable
fun FintechCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = MaterialTheme.appColors.cardSurface,
    borderColor: Color = MaterialTheme.appColors.cardBorder,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(BorderStroke(1.dp, borderColor), shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Clean edge-to-edge docked bottom navigation bar with Indigo pill active indicator.
 */
@Composable
fun DockedBottomNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    ledgerCount: Int,
    pendingCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val appColors = MaterialTheme.appColors
    val strings = MaterialTheme.appStrings

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = appColors.navBarBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 1.dp, color = appColors.navDivider)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val tabLabel = when (tab) {
                            AppTab.ENTRY -> strings.tabEntry
                            AppTab.PENDING -> strings.tabPending
                            AppTab.LEDGER -> strings.tabLedger
                            AppTab.ANALYTICS -> strings.tabAnalytics
                            AppTab.TOOLS -> strings.tabTools
                        }
                        val iconTint = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            appColors.textSecondary
                        }
                        val labelColor = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            appColors.textSecondary
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTab(tab) }
                                .testTag(tab.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(50.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(if (isSelected) appColors.navPillBg else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        painter = painterResource(id = tab.iconRes),
                                        contentDescription = tabLabel,
                                        tint = iconTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    if (tab == AppTab.PENDING && pendingCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 14.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(appColors.amberAccent)
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (pendingCount > 99) "99+" else pendingCount.toString(),
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                lineHeight = 10.sp
                                            )
                                        }
                                    } else if (tab == AppTab.LEDGER && ledgerCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 14.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (ledgerCount > 99) "99+" else ledgerCount.toString(),
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                lineHeight = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tabLabel,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
