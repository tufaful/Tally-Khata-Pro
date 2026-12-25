package com.example.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.data.entities.ReminderEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChartBarData
import com.example.domain.model.DashboardSummary
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.common.QuickActionButton
import com.example.ui.common.SummaryCard
import com.example.ui.common.TallyHeader
import com.example.ui.common.TransactionRow
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme

@Composable
fun HomeScreen(
    khataName: String,
    businessName: String,
    summary: DashboardSummary,
    chartData: List<ChartBarData>,
    recentTransactions: List<TransactionEntity>,
    customers: List<CustomerEntity>,
    pendingReminders: List<ReminderEntity>,
    language: AppLanguage,
    privacyMode: Boolean,
    onKhataClick: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLanguage: () -> Unit,
    onAddCreditClick: () -> Unit,
    onAddPaymentClick: () -> Unit,
    onAddCustomerClick: () -> Unit,
    onVoiceEntryClick: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onViewAllTransactions: () -> Unit,
    onReminderClick: () -> Unit
) {
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors
    val customerMap = remember(customers) { customers.associateBy { it.id } }
    var selectedChartDayIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TallyHeader(
            khataName = khataName,
            businessName = businessName,
            language = language,
            privacyMode = privacyMode,
            onKhataClick = onKhataClick,
            onTogglePrivacy = onTogglePrivacy,
            onToggleLanguage = onToggleLanguage
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryCard(
                        title = if (isBangla) "মোট পাওনা" else "Total Receivable",
                        amount = summary.totalReceivable,
                        isCredit = true,
                        isPrivacyMode = privacyMode,
                        isBangla = isBangla,
                        subtitle = if (isBangla) "${BanglaUtils.toBanglaDigits(summary.totalCustomers.toLong())} জন কাস্টমার" else "${summary.totalCustomers} Customers",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("summary_receivable_card")
                    )
                    SummaryCard(
                        title = if (isBangla) "মোট দেনা" else "Total Payable",
                        amount = summary.totalPayable,
                        isCredit = false,
                        isPrivacyMode = privacyMode,
                        isBangla = isBangla,
                        subtitle = if (isBangla) "অগ্রিম জমা" else "Advance Paid",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("summary_payable_card")
                    )
                }
            }

            // Disciplined 4-action quick bar using brand + semantic tones
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionButton(
                        label = if (isBangla) "+ পাওনা" else "+ Credit",
                        icon = Icons.Default.Add,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = colors.credit,
                        onClick = onAddCreditClick,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_add_credit"
                    )
                    QuickActionButton(
                        label = if (isBangla) "− জমা" else "− Payment",
                        icon = Icons.Default.Remove,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = colors.payment,
                        onClick = onAddPaymentClick,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_add_payment"
                    )
                    QuickActionButton(
                        label = if (isBangla) "কাস্টমার" else "Customer",
                        icon = Icons.Outlined.PersonAdd,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        onClick = onAddCustomerClick,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_add_customer"
                    )
                    QuickActionButton(
                        label = if (isBangla) "ভয়েস" else "Voice",
                        icon = Icons.Outlined.Mic,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = colors.settled,
                        onClick = onVoiceEntryClick,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_voice_entry"
                    )
                }
            }

            // Pending Reminders Alert Banner
            if (pendingReminders.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.warningContainer),
                        border = BorderStroke(1.dp, colors.warningBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onReminderClick() }
                            .testTag("home_reminder_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBangla) "বকেয়া তাগাদার রিমাইন্ডার রয়েছে" else "Pending Payment Reminders",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onWarningContainer
                                )
                                Text(
                                    text = if (isBangla) "${BanglaUtils.toBanglaDigits(pendingReminders.size.toLong())} টি তাগাদা বাকি আছে" else "${pendingReminders.size} reminders pending",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onWarningContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // Today's Activity Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        LedgerSectionHeader(
                            title = if (isBangla) "আজকের সারসংক্ষেপ" else "Today's Activity",
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = if (isBangla) "${BanglaUtils.toBanglaDigits(summary.todayTxnCount.toLong())} টি লেনদেন" else "${summary.todayTxnCount} Txns",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = if (isBangla) "আজকের পাওনা" else "Today Credit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = summary.todayCredit,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 17,
                                    color = colors.credit
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "আজকের জমা" else "Today Payment",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = summary.todayPayment,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 17,
                                    color = colors.payment
                                )
                            }
                        }
                    }
                }
            }

            // Visual 7-Day Trend Chart
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_analytics_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        LedgerSectionHeader(
                            title = if (isBangla) "৭ দিনের লেনদেন" else "7-Day Activity",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.credit))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isBangla) "পাওনা" else "Credit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.payment))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isBangla) "জমা" else "Payment",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val maxAmount = chartData.maxOfOrNull { maxOf(it.creditAmount, it.paymentAmount) } ?: 0L
                        val total7DayCredit = chartData.sumOf { it.creditAmount }
                        val total7DayPayment = chartData.sumOf { it.paymentAmount }
                        val selectedData = selectedChartDayIndex?.let { chartData.getOrNull(it) }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedData?.label ?: (if (isBangla) "৭ দিনে মোট" else "7-Day Total"),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selectedData != null) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selectedData != null) MaterialTheme.colorScheme.onSurface else colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (privacyMode) "••••" else (if (isBangla) "পাওনা " else "C: ") + BanglaUtils.formatTaka(selectedData?.creditAmount ?: total7DayCredit, isBangla),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMS,
                                            fontSize = 11.sp
                                        ),
                                        color = colors.credit
                                    )
                                    Text(
                                        text = if (privacyMode) "••••" else (if (isBangla) "জমা " else "P: ") + BanglaUtils.formatTaka(selectedData?.paymentAmount ?: total7DayPayment, isBangla),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMS,
                                            fontSize = 11.sp
                                        ),
                                        color = colors.payment
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (maxAmount <= 0L) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isBangla) "গত ৭ দিনে কোনো লেনদেন নেই" else "No transactions in the last 7 days",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText
                                    )
                                }
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    chartData.forEach { data ->
                                        Text(
                                            text = data.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (data.isToday) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (data.isToday) MaterialTheme.colorScheme.primary else colors.mutedText,
                                            modifier = Modifier.weight(1f),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Subtle horizontal reference lines behind bars
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(94.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    chartData.forEachIndexed { index, data ->
                                        val isSelected = selectedChartDayIndex == index
                                        val creditTarget = if (data.creditAmount > 0L) {
                                            (62f * (data.creditAmount.toFloat() / maxAmount).coerceIn(0.12f, 1f)).dp
                                        } else 0.dp
                                        val paymentTarget = if (data.paymentAmount > 0L) {
                                            (62f * (data.paymentAmount.toFloat() / maxAmount).coerceIn(0.12f, 1f)).dp
                                        } else 0.dp

                                        val animatedCreditHeight by animateDpAsState(
                                            targetValue = creditTarget,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "credit_bar_$index"
                                        )
                                        val animatedPaymentHeight by animateDpAsState(
                                            targetValue = paymentTarget,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "payment_bar_$index"
                                        )

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                                                .clickable {
                                                    selectedChartDayIndex = if (isSelected) null else index
                                                }
                                                .padding(vertical = 2.dp)
                                                .testTag("chart_bar_$index")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .height(64.dp)
                                                    .fillMaxWidth(),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                if (data.creditAmount > 0L || data.paymentAmount > 0L) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                        verticalAlignment = Alignment.Bottom
                                                    ) {
                                                        if (data.creditAmount > 0L) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(8.dp)
                                                                    .height(animatedCreditHeight)
                                                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                                    .background(colors.credit)
                                                            )
                                                        }
                                                        if (data.paymentAmount > 0L) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(8.dp)
                                                                    .height(animatedPaymentHeight)
                                                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                                    .background(colors.payment)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = data.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (data.isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = if (data.isToday) MaterialTheme.colorScheme.primary else colors.mutedText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions Section Header
            item {
                LedgerSectionHeader(
                    title = if (isBangla) "সাম্প্রতিক লেনদেন" else "Recent Transactions",
                    trailing = {
                        TextButton(onClick = onViewAllTransactions) {
                            Text(
                                text = if (isBangla) "সব দেখুন" else "View All",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }

            // Grouped Transactions Surface with Hairline Dividers
            if (recentTransactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyStateView(
                            title = if (isBangla) "কোনো লেনদেন পাওয়া যায়নি" else "No transactions yet",
                            subtitle = if (isBangla) "+ পাওনা বা − জমা বাটনে ট্যাপ করে প্রথম লেনদেন শুরু করুন" else "Tap + Credit or − Payment to record your first entry",
                            buttonText = if (isBangla) "+ লেনদেন যোগ করুন" else "+ Add Transaction",
                            onButtonClick = onAddCreditClick,
                            icon = Icons.Outlined.ReceiptLong
                        )
                    }
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            recentTransactions.forEachIndexed { index, txn ->
                                val customer = customerMap[txn.customerId]
                                val customerName = customer?.name ?: if (isBangla) "কাস্টমার" else "Customer"
                                TransactionRow(
                                    transaction = txn,
                                    customerName = customerName,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    onClick = { onTransactionClick(txn) },
                                    asCard = false
                                )
                                if (index < recentTransactions.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
