package com.example.ui.reports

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.csv.CsvExportHelper
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChartBarData
import com.example.domain.model.ReportPdfData
import com.example.domain.model.ReportPdfRow
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionType
import com.example.domain.pdf.ReportPdfGenerator
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.common.TallyHeader
import com.example.ui.common.TransactionRow
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private data class PeriodMetrics(
    val txns: List<TransactionEntity>,
    val credit: Long,
    val payment: Long,
    val net: Long
)

@Composable
fun ReportsScreen(
    khataName: String,
    businessName: String,
    allTransactions: List<TransactionEntity>,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    privacyMode: Boolean,
    onKhataClick: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLanguage: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    var selectedAnalyticsIndex by remember { mutableStateOf<Int?>(null) }
    var isExportingCsv by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val customerMap = remember(customers) { customers.associateBy { it.id } }

    val periodMetrics = remember(allTransactions, selectedPeriod) {
        val startTimestamp = when (selectedPeriod) {
            ReportPeriod.TODAY -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            ReportPeriod.THIS_WEEK -> Calendar.getInstance().apply {
                val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                val daysSinceSaturday = (dayOfWeek - Calendar.SATURDAY + 7) % 7
                add(Calendar.DAY_OF_YEAR, -daysSinceSaturday)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            ReportPeriod.THIS_MONTH -> Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            ReportPeriod.THIS_YEAR -> Calendar.getInstance().apply {
                set(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            ReportPeriod.ALL_TIME -> 0L
        }

        val txns = if (startTimestamp == 0L) allTransactions else allTransactions.filter { it.date >= startTimestamp }
        var credit = 0L
        var payment = 0L
        for (t in txns) {
            if (t.type == TransactionType.CREDIT.name) credit += t.amount
            else payment += t.amount
        }
        val net = credit - payment
        PeriodMetrics(txns, credit, payment, net)
    }
    val filteredTxns = periodMetrics.txns
    val periodCredit = periodMetrics.credit
    val periodPayment = periodMetrics.payment
    val netBalance = periodMetrics.net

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

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ReportPeriod.entries, key = { it.name }) { period ->
                        val isSelected = period == selectedPeriod
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedPeriod = period
                                    selectedAnalyticsIndex = null
                                }
                                .testTag("period_chip_${period.name}")
                        ) {
                            Text(
                                text = if (isBangla) period.banglaLabel else period.englishLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Summary Metrics Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isBangla) "আর্থিক সারসংক্ষেপ" else "Financial Summary",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = if (isBangla) "মোট পাওনা" else "Total Credit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = periodCredit,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 18,
                                    color = colors.credit
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "মোট জমা" else "Total Payment",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = periodPayment,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 18,
                                    color = colors.payment
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isBangla) "নিট বাকি" else "Net Balance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                                AmountText(
                                    amount = netBalance,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 16,
                                    color = if (netBalance > 0) colors.credit else if (netBalance < 0) colors.payment else colors.settled
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "মোট লেনদেন" else "Transactions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                                Text(
                                    text = if (isBangla) "${BanglaUtils.toBanglaDigits(filteredTxns.size.toLong())} টি" else "${filteredTxns.size} Txns",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TABULAR_NUMS),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Transaction Analytics Graph Card
            item {
                val periodChartData = remember(selectedPeriod, filteredTxns, isBangla) {
                    generatePeriodChartData(selectedPeriod, filteredTxns, isBangla)
                }
                val maxChartVal = periodChartData.maxOfOrNull { maxOf(it.creditAmount, it.paymentAmount) } ?: 0L
                val selectedData = selectedAnalyticsIndex?.let { periodChartData.getOrNull(it) }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_analytics_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        LedgerSectionHeader(
                            title = if (isBangla) "লেনদেন বিশ্লেষণ" else "Analytics",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.credit))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = if (isBangla) "পাওনা" else "Credit", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.payment))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = if (isBangla) "জমা" else "Payment", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        val totalFlow = periodCredit + periodPayment
                        if (totalFlow > 0L) {
                            val creditPercent = ((periodCredit.toDouble() / totalFlow) * 100).toInt()
                            val paymentPercent = 100 - creditPercent

                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    if (creditPercent > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(creditPercent.toFloat())
                                                .fillMaxSize()
                                                .background(colors.credit)
                                        )
                                    }
                                    if (paymentPercent > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(paymentPercent.toFloat())
                                                .fillMaxSize()
                                                .background(colors.payment)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(5.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = (if (isBangla) "পাওনা " else "Credit ") +
                                            (if (isBangla) BanglaUtils.toBanglaDigits(creditPercent.toLong()) else creditPercent.toString()) + "%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        color = colors.credit
                                    )
                                    Text(
                                        text = (if (isBangla) "জমা " else "Payment ") +
                                            (if (isBangla) BanglaUtils.toBanglaDigits(paymentPercent.toLong()) else paymentPercent.toString()) + "%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        color = colors.payment
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (selectedData != null) {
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
                                        text = selectedData.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = if (privacyMode) "••••" else (if (isBangla) "পাওনা " else "C: ") + BanglaUtils.formatTaka(selectedData.creditAmount, isBangla),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = TABULAR_NUMS
                                            ),
                                            color = colors.credit
                                        )
                                        Text(
                                            text = if (privacyMode) "••••" else (if (isBangla) "জমা " else "P: ") + BanglaUtils.formatTaka(selectedData.paymentAmount, isBangla),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = TABULAR_NUMS
                                            ),
                                            color = colors.payment
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (maxChartVal <= 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isBangla) "নির্বাচিত সময়ে কোনো তথ্য নেই" else "No analytics data for this period",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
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
                                        .height(92.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    periodChartData.forEachIndexed { idx, data ->
                                        val isSelected = selectedAnalyticsIndex == idx
                                        val creditTarget = if (data.creditAmount > 0L) {
                                            (58f * (data.creditAmount.toFloat() / maxChartVal).coerceIn(0.12f, 1f)).dp
                                        } else 0.dp
                                        val paymentTarget = if (data.paymentAmount > 0L) {
                                            (58f * (data.paymentAmount.toFloat() / maxChartVal).coerceIn(0.12f, 1f)).dp
                                        } else 0.dp

                                        val animCredit by animateDpAsState(
                                            targetValue = creditTarget,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "rep_credit_$idx"
                                        )
                                        val animPayment by animateDpAsState(
                                            targetValue = paymentTarget,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "rep_payment_$idx"
                                        )

                                        val barDesc = if (privacyMode) {
                                            data.label
                                        } else if (isBangla) {
                                            "${data.label}: পাওনা ${BanglaUtils.formatTaka(data.creditAmount, true)}, জমা ${BanglaUtils.formatTaka(data.paymentAmount, true)}"
                                        } else {
                                            "${data.label}: Credit ${BanglaUtils.formatTaka(data.creditAmount, false)}, Payment ${BanglaUtils.formatTaka(data.paymentAmount, false)}"
                                        }
                                        val isDenseChart = periodChartData.size >= 10
                                        val barWidth = if (isDenseChart) 5.dp else 7.dp

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                                                .semantics(mergeDescendants = true) {
                                                    contentDescription = barDesc
                                                }
                                                .clickable {
                                                    selectedAnalyticsIndex = if (isSelected) null else idx
                                                }
                                                .padding(vertical = 2.dp)
                                                .testTag("report_chart_bar_$idx")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .height(60.dp)
                                                    .fillMaxWidth(),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                if (data.creditAmount > 0L || data.paymentAmount > 0L) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(if (isDenseChart) 1.dp else 2.dp),
                                                        verticalAlignment = Alignment.Bottom
                                                    ) {
                                                        if (data.creditAmount > 0L) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(barWidth)
                                                                    .height(animCredit)
                                                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                                                    .background(colors.credit)
                                                            )
                                                        }
                                                        if (data.paymentAmount > 0L) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(barWidth)
                                                                    .height(animPayment)
                                                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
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
                                                    fontSize = if (isDenseChart) 8.sp else 9.sp,
                                                    fontWeight = if (data.isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = if (data.isToday) MaterialTheme.colorScheme.primary else colors.mutedText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isExportingCsv) return@Button
                            if (filteredTxns.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    if (isBangla) "এক্সপোর্ট করার মতো কোনো লেনদেন নেই" else "No transactions to export",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            isExportingCsv = true
                            scope.launch {
                                val csvFile = withContext(Dispatchers.IO) {
                                    CsvExportHelper.generateTransactionReportCsv(
                                        context = context,
                                        khataName = khataName,
                                        customersMap = customerMap,
                                        transactions = filteredTxns,
                                        isBangla = isBangla
                                    )
                                }
                                isExportingCsv = false
                                if (csvFile != null) {
                                    val title = if (isBangla) "টালি খাতা রিপোর্ট ($khataName)" else "Tally Khata Report ($khataName)"
                                    val shared = CsvExportHelper.shareCsvFile(context, csvFile, title, isBangla)
                                    if (!shared) {
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "CSV শেয়ার করা যায়নি" else "Could not share CSV file",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "CSV ফাইল তৈরি করা যায়নি" else "Failed to generate CSV",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = !isExportingCsv,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_csv_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (isExportingCsv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBangla) "CSV এক্সপোর্ট" else "Export CSV", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isExportingPdf) return@OutlinedButton
                            if (filteredTxns.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    if (isBangla) "PDF তৈরির মতো কোনো লেনদেন নেই" else "No transactions to export",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@OutlinedButton
                            }
                            isExportingPdf = true
                            val reportRows = filteredTxns.map { txn ->
                                ReportPdfRow(
                                    dateString = BanglaUtils.formatDate(txn.date, isBangla = isBangla),
                                    customerName = customerMap[txn.customerId]?.name
                                        ?: if (isBangla) "কাস্টমার" else "Customer",
                                    type = TransactionType.fromString(txn.type),
                                    amount = txn.amount,
                                    note = txn.note
                                )
                            }
                            val reportData = ReportPdfData(
                                businessName = businessName,
                                khataName = khataName,
                                periodLabel = if (isBangla) selectedPeriod.banglaLabel else selectedPeriod.englishLabel,
                                generatedAt = BanglaUtils.formatDateTime(System.currentTimeMillis(), isBangla = isBangla),
                                totalCredit = periodCredit,
                                totalPayment = periodPayment,
                                netBalance = netBalance,
                                totalTransactions = filteredTxns.size,
                                rows = reportRows
                            )
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    ReportPdfGenerator.generateReportPdf(context, reportData, isBangla)
                                }
                                isExportingPdf = false
                                if (file != null) {
                                    val title = if (isBangla) "রিপোর্ট - $khataName" else "Report - $khataName"
                                    val shared = ReportPdfGenerator.shareReportFile(context, file, title, isBangla)
                                    if (!shared) {
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "PDF শেয়ার করা যায়নি" else "Could not share PDF report",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "PDF রিপোর্ট তৈরি করা যায়নি" else "Failed to generate PDF report",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = !isExportingPdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBangla) "PDF রিপোর্ট" else "PDF Report", maxLines = 1)
                    }
                }
            }

            item {
                LedgerSectionHeader(
                    title = if (isBangla) "লেনদেনের তালিকা (${BanglaUtils.toBanglaDigits(filteredTxns.size.toLong())})" else "Transactions (${filteredTxns.size})"
                )
            }

            if (filteredTxns.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyStateView(
                            title = if (isBangla) "এই সময়ে কোনো লেনদেন নেই" else "No transactions in this period",
                            subtitle = if (isBangla) "অন্য কোনো সময়সীমা নির্বাচন করুন" else "Try selecting another time range",
                            icon = Icons.Outlined.BarChart
                        )
                    }
                }
            } else {
                itemsIndexed(filteredTxns, key = { _, txn -> txn.id }) { index, txn ->
                    val customer = customerMap[txn.customerId]
                    val isFirst = index == 0
                    val isLast = index == filteredTxns.lastIndex
                    val shape = when {
                        isFirst && isLast -> RoundedCornerShape(16.dp)
                        isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                        else -> RoundedCornerShape(0.dp)
                    }
                    Surface(
                        shape = shape,
                        color = MaterialTheme.colorScheme.surface,
                        border = if (isFirst || isLast) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TransactionRow(
                                transaction = txn,
                                customerName = customer?.name ?: if (isBangla) "কাস্টমার" else "Customer",
                                isPrivacyMode = privacyMode,
                                isBangla = isBangla,
                                onClick = { onTransactionClick(txn) },
                                asCard = false
                            )
                            if (!isLast) {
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

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private fun generatePeriodChartData(
    period: ReportPeriod,
    transactions: List<TransactionEntity>,
    isBangla: Boolean
): List<ChartBarData> {
    val cal = Calendar.getInstance()

    return when (period) {
        ReportPeriod.TODAY -> {
            val labels = arrayOf(
                if (isBangla) "ভোর" else "Dawn",
                if (isBangla) "সকাল" else "Morn",
                if (isBangla) "দুপুর" else "Noon",
                if (isBangla) "বিকাল" else "Eve",
                if (isBangla) "রাত" else "Night"
            )
            val credits = LongArray(5)
            val payments = LongArray(5)
            for (t in transactions) {
                cal.timeInMillis = t.date
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                val bucket = when {
                    hour < 6 -> 0
                    hour in 6 until 12 -> 1
                    hour in 12 until 16 -> 2
                    hour in 16 until 19 -> 3
                    else -> 4
                }
                if (t.type == TransactionType.CREDIT.name) credits[bucket] += t.amount
                else payments[bucket] += t.amount
            }
            List(5) { idx ->
                ChartBarData(label = labels[idx], creditAmount = credits[idx], paymentAmount = payments[idx])
            }
        }
        ReportPeriod.THIS_WEEK -> {
            val startBounds = LongArray(7)
            val endBounds = LongArray(7)
            val labels = arrayOfNulls<String>(7)
            val nowMs = System.currentTimeMillis()
            for (idx in 0 until 7) {
                val daysAgo = 6 - idx
                cal.timeInMillis = nowMs
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                startBounds[idx] = cal.timeInMillis

                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                endBounds[idx] = if (daysAgo == 0) Long.MAX_VALUE else cal.timeInMillis

                val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                labels[idx] = when {
                    daysAgo == 0 -> if (isBangla) "আজ" else "Today"
                    daysAgo == 1 -> if (isBangla) "গতকাল" else "Y'day"
                    else -> when (dayOfWeek) {
                        Calendar.SATURDAY -> if (isBangla) "শনি" else "Sat"
                        Calendar.SUNDAY -> if (isBangla) "রবি" else "Sun"
                        Calendar.MONDAY -> if (isBangla) "সোম" else "Mon"
                        Calendar.TUESDAY -> if (isBangla) "মঙ্গল" else "Tue"
                        Calendar.WEDNESDAY -> if (isBangla) "বুধ" else "Wed"
                        Calendar.THURSDAY -> if (isBangla) "বৃহ" else "Thu"
                        Calendar.FRIDAY -> if (isBangla) "শুক্র" else "Fri"
                        else -> ""
                    }
                }
            }
            val credits = LongArray(7)
            val payments = LongArray(7)
            for (t in transactions) {
                for (idx in 0 until 7) {
                    if (t.date >= startBounds[idx] && t.date <= endBounds[idx]) {
                        if (t.type == TransactionType.CREDIT.name) credits[idx] += t.amount
                        else payments[idx] += t.amount
                        break
                    }
                }
            }
            List(7) { idx ->
                ChartBarData(
                    label = labels[idx] ?: "",
                    creditAmount = credits[idx],
                    paymentAmount = payments[idx],
                    isToday = (idx == 6)
                )
            }
        }
        ReportPeriod.THIS_MONTH -> {
            val labels = arrayOf(
                if (isBangla) "সপ্তাহ ১" else "Wk 1",
                if (isBangla) "সপ্তাহ ২" else "Wk 2",
                if (isBangla) "সপ্তাহ ৩" else "Wk 3",
                if (isBangla) "সপ্তাহ ৪" else "Wk 4",
                if (isBangla) "সপ্তাহ ৫" else "Wk 5"
            )
            val credits = LongArray(5)
            val payments = LongArray(5)
            for (t in transactions) {
                cal.timeInMillis = t.date
                val day = cal.get(Calendar.DAY_OF_MONTH)
                val bucket = ((day - 1) / 7).coerceIn(0, 4)
                if (t.type == TransactionType.CREDIT.name) credits[bucket] += t.amount
                else payments[bucket] += t.amount
            }
            List(5) { idx ->
                ChartBarData(label = labels[idx], creditAmount = credits[idx], paymentAmount = payments[idx])
            }
        }
        ReportPeriod.THIS_YEAR -> {
            val monthLabelsBn = arrayOf("জা", "ফে", "মা", "এ", "মে", "জু", "জুল", "আ", "সে", "অ", "ন", "ডি")
            val monthLabelsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val currentYear = cal.get(Calendar.YEAR)
            val currentMonth = cal.get(Calendar.MONTH)
            val monthCredits = LongArray(12)
            val monthPayments = LongArray(12)
            for (t in transactions) {
                cal.timeInMillis = t.date
                if (cal.get(Calendar.YEAR) != currentYear) continue
                val m = cal.get(Calendar.MONTH)
                if (m in 0 until 12) {
                    if (t.type == TransactionType.CREDIT.name) monthCredits[m] += t.amount
                    else monthPayments[m] += t.amount
                }
            }
            List(12) { m ->
                val label = if (isBangla) monthLabelsBn[m] else monthLabelsEn[m]
                ChartBarData(
                    label = label,
                    creditAmount = monthCredits[m],
                    paymentAmount = monthPayments[m],
                    isToday = (m == currentMonth)
                )
            }
        }
        ReportPeriod.ALL_TIME -> {
            val monthLabelsBn = arrayOf("জানু", "ফেব", "মার", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্ট", "অক্টো", "নভে", "ডিসে")
            val monthLabelsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val nowCal = Calendar.getInstance()
            val years = IntArray(6)
            val months = IntArray(6)
            val labels = arrayOfNulls<String>(6)
            for (i in 0 until 6) {
                val c = nowCal.clone() as Calendar
                c.add(Calendar.MONTH, -(5 - i))
                val y = c.get(Calendar.YEAR)
                val m = c.get(Calendar.MONTH)
                years[i] = y
                months[i] = m
                val yrShort = (y % 100).toString().padStart(2, '0')
                labels[i] = if (isBangla) {
                    "${monthLabelsBn[m]} ${BanglaUtils.toBanglaDigits(yrShort)}"
                } else {
                    "${monthLabelsEn[m]} $yrShort"
                }
            }
            val credits = LongArray(6)
            val payments = LongArray(6)
            for (t in transactions) {
                cal.timeInMillis = t.date
                val y = cal.get(Calendar.YEAR)
                val m = cal.get(Calendar.MONTH)
                for (i in 0 until 6) {
                    if (years[i] == y && months[i] == m) {
                        if (t.type == TransactionType.CREDIT.name) credits[i] += t.amount
                        else payments[i] += t.amount
                        break
                    }
                }
            }
            List(6) { i ->
                ChartBarData(
                    label = labels[i] ?: "",
                    creditAmount = credits[i],
                    paymentAmount = payments[i],
                    isToday = (i == 5)
                )
            }
        }
    }
}
