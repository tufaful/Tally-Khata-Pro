package com.example.ui.reports

import android.widget.Toast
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.csv.CsvExportHelper
import com.example.domain.model.AppLanguage
import com.example.domain.model.ReportPdfData
import com.example.domain.model.ReportPdfRow
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionType
import com.example.domain.pdf.ReportPdfGenerator
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.common.PdfActionBottomSheet
import com.example.ui.common.TallyHeader
import com.example.ui.common.TransactionRow
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onTransactionClick: (TransactionEntity) -> Unit,
    ownerName: String = "",
    businessPhone: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    var customStartMs by remember { mutableStateOf<Long?>(null) }
    var customEndMs by remember { mutableStateOf<Long?>(null) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    var typeFilter by remember { mutableStateOf(ReportTypeFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }

    var selectedAnalyticsIndex by remember { mutableStateOf<Int?>(null) }
    var isExportingCsv by remember { mutableStateOf(false) }
    var showPdfSheet by remember { mutableStateOf(false) }

    val customerMap = remember(customers) { customers.associateBy { it.id } }

    val bounds = remember(selectedPeriod, customStartMs, customEndMs) {
        resolvePeriodBounds(selectedPeriod, customStartMs, customEndMs)
    }

    val periodLabel = remember(selectedPeriod, bounds, isBangla) {
        formatPeriodLabel(selectedPeriod, bounds, isBangla)
    }

    val availableCategories = remember(allTransactions, bounds) {
        val inPeriod = if (bounds.startMs == 0L && bounds.endMs == Long.MAX_VALUE) {
            allTransactions
        } else {
            allTransactions.filter { it.date in bounds.startMs..bounds.endMs }
        }
        inPeriod.mapNotNull { it.category.trim().takeIf { c -> c.isNotEmpty() } }
            .distinct()
            .sorted()
    }

    LaunchedEffect(customerMap) {
        val currentId = selectedCustomerId
        if (currentId != null && !customerMap.containsKey(currentId)) {
            selectedCustomerId = null
            selectedAnalyticsIndex = null
        }
    }

    LaunchedEffect(availableCategories) {
        val currentCategory = selectedCategory
        if (currentCategory != null && currentCategory !in availableCategories) {
            selectedCategory = null
            selectedAnalyticsIndex = null
        }
    }

    val baseMetrics = remember(allTransactions, selectedPeriod, bounds, typeFilter, selectedCategory) {
        computePeriodMetrics(
            allTransactions = allTransactions,
            period = selectedPeriod,
            bounds = bounds,
            typeFilter = typeFilter,
            selectedCategory = selectedCategory
        )
    }

    // Apply optional customer drill-down filter for KPIs, chart, export, and list
    val filteredTxns = remember(baseMetrics.txns, selectedCustomerId) {
        if (selectedCustomerId == null) baseMetrics.txns
        else baseMetrics.txns.filter { it.customerId == selectedCustomerId }
    }

    val displayMetrics = remember(baseMetrics, filteredTxns, selectedCustomerId) {
        if (selectedCustomerId == null) {
            baseMetrics
        } else {
            var credit = 0L
            var payment = 0L
            for (t in filteredTxns) {
                if (t.type == TransactionType.CREDIT.name) credit += t.amount else payment += t.amount
            }
            val collection = if (credit > 0L) ((payment.toDouble() / credit) * 100.0).toInt() else null
            val avg = if (filteredTxns.isNotEmpty()) (credit + payment) / filteredTxns.size else 0L
            baseMetrics.copy(
                txns = filteredTxns,
                credit = credit,
                payment = payment,
                net = credit - payment,
                creditDeltaPct = null,
                paymentDeltaPct = null,
                activeCustomers = if (filteredTxns.isNotEmpty()) 1 else 0,
                averageTxnAmount = avg,
                collectionRatePct = collection
            )
        }
    }

    val topCustomers = remember(baseMetrics.txns, customerMap, isBangla) {
        computeTopCustomers(baseMetrics.txns, customerMap, isBangla)
    }

    val categoryBreakdown = remember(filteredTxns, isBangla) {
        computeCategoryBreakdown(filteredTxns, isBangla)
    }

    val selectedCustomerName = selectedCustomerId?.let { customerMap[it]?.name }

    val periodChartData = remember(selectedPeriod, bounds, filteredTxns, isBangla) {
        generatePeriodChartData(selectedPeriod, bounds, filteredTxns, isBangla)
    }

    val exportPeriodLabel = buildString {
        append(periodLabel)
        if (typeFilter != ReportTypeFilter.ALL) {
            append(" • ")
            append(if (isBangla) typeFilter.banglaLabel else typeFilter.englishLabel)
        }
        if (!selectedCategory.isNullOrBlank()) {
            append(" • $selectedCategory")
        }
        if (!selectedCustomerName.isNullOrBlank()) {
            append(" • $selectedCustomerName")
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Period Chips + Secondary Type/Category/Customer Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(modifier = Modifier.height(2.dp))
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
                                        if (period == ReportPeriod.CUSTOM) {
                                            showCustomRangeDialog = true
                                        } else {
                                            selectedPeriod = period
                                            selectedAnalyticsIndex = null
                                        }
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

                    ReportSecondaryFilterBar(
                        typeFilter = typeFilter,
                        onTypeFilterChange = {
                            typeFilter = it
                            selectedAnalyticsIndex = null
                        },
                        availableCategories = availableCategories,
                        selectedCategory = selectedCategory,
                        onCategoryChange = {
                            selectedCategory = it
                            selectedAnalyticsIndex = null
                        },
                        selectedCustomerName = selectedCustomerName,
                        onClearCustomerFilter = {
                            selectedCustomerId = null
                            selectedAnalyticsIndex = null
                        },
                        isBangla = isBangla
                    )
                }
            }

            // Modern KPI Summary Dashboard with comparison deltas & collection ring
            item {
                ModernSummaryDashboardCard(
                    metrics = displayMetrics,
                    periodLabel = periodLabel,
                    privacyMode = privacyMode,
                    isBangla = isBangla,
                    onCustomRangeClick = if (selectedPeriod == ReportPeriod.CUSTOM) {
                        { showCustomRangeDialog = true }
                    } else null
                )
            }

            // Interactive Bar Chart Card
            item {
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

                        val totalFlow = displayMetrics.credit + displayMetrics.payment
                        if (totalFlow > 0L) {
                            val creditPercent = ((displayMetrics.credit.toDouble() / totalFlow) * 100).toInt()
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
                                        text = selectedData.fullDateLabel.ifEmpty { selectedData.label },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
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
                                            data.fullDateLabel.ifEmpty { data.label }
                                        } else if (isBangla) {
                                            "${data.fullDateLabel.ifEmpty { data.label }}: পাওনা ${BanglaUtils.formatTaka(data.creditAmount, true)}, জমা ${BanglaUtils.formatTaka(data.paymentAmount, true)}"
                                        } else {
                                            "${data.fullDateLabel.ifEmpty { data.label }}: Credit ${BanglaUtils.formatTaka(data.creditAmount, false)}, Payment ${BanglaUtils.formatTaka(data.paymentAmount, false)}"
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

            // Top Customers Breakdown (tap a customer to drill down)
            if (topCustomers.isNotEmpty()) {
                item {
                    TopCustomersBreakdownCard(
                        items = topCustomers,
                        selectedCustomerId = selectedCustomerId,
                        onCustomerToggle = { cid ->
                            selectedCustomerId = if (selectedCustomerId == cid) null else cid
                            selectedAnalyticsIndex = null
                        },
                        privacyMode = privacyMode,
                        isBangla = isBangla
                    )
                }
            }

            // Category Breakdown (tap a category to filter)
            if (categoryBreakdown.isNotEmpty()) {
                item {
                    CategoryBreakdownCard(
                        items = categoryBreakdown,
                        selectedCategory = selectedCategory,
                        onCategoryToggle = { cat ->
                            val fallbackLabel = if (isBangla) "সাধারণ" else "General"
                            if (cat != fallbackLabel) {
                                selectedCategory = if (selectedCategory == cat) null else cat
                                selectedAnalyticsIndex = null
                            }
                        },
                        privacyMode = privacyMode,
                        isBangla = isBangla
                    )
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
                            if (filteredTxns.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    if (isBangla) "PDF তৈরির মতো কোনো লেনদেন নেই" else "No transactions to export",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@OutlinedButton
                            }
                            showPdfSheet = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBangla) "PDF" else "PDF", maxLines = 1)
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
                            subtitle = if (isBangla) "অন্য সময়সীমা বা ফিল্টার নির্বাচন করুন" else "Try another date range or filter",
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

    if (showCustomRangeDialog) {
        ReportCustomDateRangeDialog(
            initialStartMs = customStartMs,
            initialEndMs = customEndMs,
            isBangla = isBangla,
            onDismiss = { showCustomRangeDialog = false },
            onConfirm = { startMs, endMs ->
                customStartMs = startMs
                customEndMs = endMs
                selectedPeriod = ReportPeriod.CUSTOM
                selectedAnalyticsIndex = null
                showCustomRangeDialog = false
            }
        )
    }

    if (showPdfSheet) {
        val buildReportData = {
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
            ReportPdfData(
                businessName = businessName,
                khataName = khataName,
                periodLabel = exportPeriodLabel,
                generatedAt = BanglaUtils.formatDateTime(System.currentTimeMillis(), isBangla = isBangla),
                totalCredit = displayMetrics.credit,
                totalPayment = displayMetrics.payment,
                netBalance = displayMetrics.net,
                totalTransactions = filteredTxns.size,
                rows = reportRows,
                ownerName = ownerName,
                businessPhone = businessPhone
            )
        }

        val countLabel = if (isBangla) {
            "${BanglaUtils.toBanglaDigits(filteredTxns.size.toLong())}টি লেনদেন"
        } else {
            "${filteredTxns.size} transactions"
        }

        PdfActionBottomSheet(
            title = if (isBangla) "রিপোর্ট PDF" else "Report PDF",
            subtitle = "$exportPeriodLabel • $countLabel",
            isBangla = isBangla,
            onDismiss = { showPdfSheet = false },
            onSharePdf = { useInkSaver ->
                val reportData = buildReportData()
                val file = withContext(Dispatchers.IO) {
                    ReportPdfGenerator.generateReportPdf(
                        context = context,
                        report = reportData,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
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
                    shared
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "PDF রিপোর্ট তৈরি করা যায়নি" else "Failed to generate PDF report",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            },
            onPrintPdf = { useInkSaver ->
                val reportData = buildReportData()
                val file = withContext(Dispatchers.IO) {
                    ReportPdfGenerator.generateReportPdf(
                        context = context,
                        report = reportData,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
                if (file != null) {
                    val title = if (isBangla) "রিপোর্ট - $khataName" else "Report - $khataName"
                    val printed = ReportPdfGenerator.printReportFile(context, file, title, isBangla)
                    if (!printed) {
                        Toast.makeText(
                            context,
                            if (isBangla) "প্রিন্ট সার্ভিস চালু করা যায়নি" else "Could not open print preview",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    printed
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "PDF রিপোর্ট তৈরি করা যায়নি" else "Failed to generate PDF report",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        )
    }
}
