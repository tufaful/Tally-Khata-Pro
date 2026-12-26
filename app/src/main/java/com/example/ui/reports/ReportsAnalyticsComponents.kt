package com.example.ui.reports

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

@Composable
fun ReportSecondaryFilterBar(
    typeFilter: ReportTypeFilter,
    onTypeFilterChange: (ReportTypeFilter) -> Unit,
    availableCategories: List<String>,
    selectedCategory: String?,
    onCategoryChange: (String?) -> Unit,
    selectedCustomerName: String?,
    onClearCustomerFilter: () -> Unit,
    isBangla: Boolean
) {
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    val colors = TallyTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Unified 3-segment tab bar for All / Credit / Payment
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("type_filter_segmented_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReportTypeFilter.entries.forEach { filter ->
                    val isSelected = typeFilter == filter
                    val targetBg = when {
                        isSelected && filter == ReportTypeFilter.CREDIT -> colors.creditContainer
                        isSelected && filter == ReportTypeFilter.PAYMENT -> colors.paymentContainer
                        isSelected -> MaterialTheme.colorScheme.surface
                        else -> Color.Transparent
                    }
                    val targetText = when {
                        isSelected && filter == ReportTypeFilter.CREDIT -> colors.onCreditContainer
                        isSelected && filter == ReportTypeFilter.PAYMENT -> colors.onPaymentContainer
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val targetBorder = when {
                        isSelected && filter == ReportTypeFilter.CREDIT -> colors.creditBorder
                        isSelected && filter == ReportTypeFilter.PAYMENT -> colors.paymentBorder
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        else -> Color.Transparent
                    }

                    val animBg by animateColorAsState(targetValue = targetBg, label = "seg_bg_${filter.name}")
                    val animText by animateColorAsState(targetValue = targetText, label = "seg_txt_${filter.name}")
                    val animBorder by animateColorAsState(targetValue = targetBorder, label = "seg_brd_${filter.name}")

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = animBg,
                        border = if (isSelected) BorderStroke(1.dp, animBorder) else null,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTypeFilterChange(filter) }
                            .testTag("type_filter_${filter.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (filter != ReportTypeFilter.ALL) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (filter == ReportTypeFilter.CREDIT) colors.credit else colors.payment)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (isBangla) filter.banglaLabel else filter.englishLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = animText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Secondary optional context chips (Category dropdown & active Customer drill-down)
        if (availableCategories.isNotEmpty() || !selectedCustomerName.isNullOrBlank()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (availableCategories.isNotEmpty()) {
                    item {
                        Box {
                            val hasCat = !selectedCategory.isNullOrBlank()
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (hasCat) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (hasCat) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { categoryMenuExpanded = true }
                                    .testTag("category_filter_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = null,
                                        tint = if (hasCat) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = selectedCategory ?: if (isBangla) "ক্যাটাগরি" else "Category",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (hasCat) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (hasCat) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = if (hasCat) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = categoryMenuExpanded,
                                onDismissRequest = { categoryMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isBangla) "সব ক্যাটাগরি" else "All Categories") },
                                    onClick = {
                                        onCategoryChange(null)
                                        categoryMenuExpanded = false
                                    }
                                )
                                availableCategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = {
                                            onCategoryChange(cat)
                                            categoryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (!selectedCustomerName.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onClearCustomerFilter() }
                                .testTag("clear_customer_filter_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedCustomerName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isBangla) "ফিল্টার মুছুন" else "Clear filter",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModernSummaryDashboardCard(
    metrics: PeriodMetrics,
    periodLabel: String,
    privacyMode: Boolean,
    isBangla: Boolean,
    onCustomRangeClick: (() -> Unit)? = null
) {
    val colors = TallyTheme.colors

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_summary_card")
    ) {
        Column {
            // Subtle accent top band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBangla) "আর্থিক সারসংক্ষেপ" else "Financial Summary",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onCustomRangeClick != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCustomRangeClick() }
                                .testTag("btn_edit_custom_range")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DateRange,
                                    contentDescription = if (isBangla) "তারিখ পরিবর্তন" else "Change dates",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isBangla) "বদলান" else "Edit",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                // Two KPI Tiles: Credit & Payment with comparison delta badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiDeltaTile(
                        title = if (isBangla) "মোট পাওনা" else "Total Credit",
                        amount = metrics.credit,
                        deltaPct = if (privacyMode) null else metrics.creditDeltaPct,
                        accentColor = colors.credit,
                        containerColor = colors.creditContainer.copy(alpha = 0.55f),
                        privacyMode = privacyMode,
                        isBangla = isBangla,
                        modifier = Modifier.weight(1f)
                    )
                    KpiDeltaTile(
                        title = if (isBangla) "মোট জমা" else "Total Payment",
                        amount = metrics.payment,
                        deltaPct = if (privacyMode) null else metrics.paymentDeltaPct,
                        accentColor = colors.payment,
                        containerColor = colors.paymentContainer.copy(alpha = 0.55f),
                        privacyMode = privacyMode,
                        isBangla = isBangla,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Net Balance & Collection Rate Insight Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBangla) "নিট বাকি" else "Net Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        AmountText(
                            amount = metrics.net,
                            isPrivacyMode = privacyMode,
                            isBangla = isBangla,
                            fontSize = 17,
                            color = when {
                                metrics.net > 0L -> colors.credit
                                metrics.net < 0L -> colors.payment
                                else -> colors.settled
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CompactMetaStat(
                                label = if (isBangla) "লেনদেন" else "Txns",
                                value = if (isBangla) BanglaUtils.toBanglaDigits(metrics.txns.size.toLong()) else metrics.txns.size.toString()
                            )
                            CompactMetaStat(
                                label = if (isBangla) "কাস্টমার" else "Customers",
                                value = if (isBangla) BanglaUtils.toBanglaDigits(metrics.activeCustomers.toLong()) else metrics.activeCustomers.toString()
                            )
                            CompactMetaStat(
                                label = if (isBangla) "গড়" else "Avg",
                                value = if (privacyMode) "•••" else BanglaUtils.formatTaka(metrics.averageTxnAmount, isBangla = isBangla)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    CollectionRateRing(
                        ratePct = if (privacyMode) null else metrics.collectionRatePct,
                        isBangla = isBangla,
                        ringColor = colors.payment,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiDeltaTile(
    title: String,
    amount: Long,
    deltaPct: Int?,
    accentColor: Color,
    containerColor: Color,
    privacyMode: Boolean,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        AmountText(
            amount = amount,
            isPrivacyMode = privacyMode,
            isBangla = isBangla,
            fontSize = 16,
            color = accentColor
        )
        if (deltaPct != null) {
            Spacer(modifier = Modifier.height(4.dp))
            val isUp = deltaPct >= 0
            val absStr = if (isBangla) BanglaUtils.toBanglaDigits(abs(deltaPct).toLong()) else abs(deltaPct).toString()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (isBangla) "$absStr% পূর্বের তুলনায়" else "$absStr% vs prev",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactMetaStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TallyTheme.colors.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TABULAR_NUMS
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun CollectionRateRing(
    ratePct: Int?,
    isBangla: Boolean,
    ringColor: Color,
    trackColor: Color
) {
    val sweepTarget = ((ratePct ?: 0).coerceIn(0, 100) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = sweepTarget,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "collection_ring_sweep"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(62.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(62.dp)) {
                val strokeWidth = 6.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (animatedSweep > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = when {
                    ratePct == null -> "—"
                    isBangla -> "${BanglaUtils.toBanglaDigits(ratePct.coerceAtMost(999).toLong())}%"
                    else -> "${ratePct.coerceAtMost(999)}%"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    fontFeatureSettings = TABULAR_NUMS
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (isBangla) "আদায় হার" else "Collection",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TallyTheme.colors.mutedText,
            maxLines = 1
        )
    }
}

@Composable
fun TopCustomersBreakdownCard(
    items: List<CustomerInsightItem>,
    selectedCustomerId: Long?,
    onCustomerToggle: (Long) -> Unit,
    privacyMode: Boolean,
    isBangla: Boolean
) {
    if (items.isEmpty()) return
    val colors = TallyTheme.colors

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_customers_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            LedgerSectionHeader(
                title = if (isBangla) "শীর্ষ কাস্টমার" else "Top Customers",
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.PeopleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            items.forEachIndexed { index, item ->
                val isSelected = selectedCustomerId == item.customerId
                val frac by animateFloatAsState(
                    targetValue = (item.sharePct / 100f).coerceIn(0.03f, 1f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "cust_bar_$index"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else Color.Transparent
                        )
                        .clickable { onCustomerToggle(item.customerId) }
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.customerName.take(1).ifEmpty { if (isBangla) "ক" else "C" },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.customerName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isBangla) {
                                        "${BanglaUtils.toBanglaDigits(item.txnCount.toLong())} টি লেনদেন"
                                    } else {
                                        "${item.txnCount} txns"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            AmountText(
                                amount = item.totalAmount,
                                isPrivacyMode = privacyMode,
                                isBangla = isBangla,
                                fontSize = 13,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = (if (isBangla) BanglaUtils.toBanglaDigits(item.sharePct.toLong()) else item.sharePct.toString()) + "%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TABULAR_NUMS),
                                color = colors.mutedText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryBreakdownCard(
    items: List<CategoryBreakdownItem>,
    selectedCategory: String?,
    onCategoryToggle: (String) -> Unit,
    privacyMode: Boolean,
    isBangla: Boolean
) {
    if (items.isEmpty()) return
    val colors = TallyTheme.colors
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        colors.payment,
        colors.credit,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.outline
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_breakdown_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            LedgerSectionHeader(
                title = if (isBangla) "ক্যাটাগরি বিশ্লেষণ" else "Category Breakdown",
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            items.forEachIndexed { idx, item ->
                val isSelected = selectedCategory == item.category
                val barColor = palette[idx % palette.size]
                val frac by animateFloatAsState(
                    targetValue = (item.sharePct / 100f).coerceIn(0.03f, 1f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "cat_bar_$idx"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) barColor.copy(alpha = 0.12f)
                            else Color.Transparent
                        )
                        .clickable { onCategoryToggle(item.category) }
                        .padding(vertical = 7.dp, horizontal = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(barColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AmountText(
                                amount = item.totalAmount,
                                isPrivacyMode = privacyMode,
                                isBangla = isBangla,
                                fontSize = 12,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = (if (isBangla) BanglaUtils.toBanglaDigits(item.sharePct.toLong()) else item.sharePct.toString()) + "%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TABULAR_NUMS),
                                color = colors.mutedText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

private enum class DatePreset(val banglaLabel: String, val englishLabel: String) {
    LAST_7_DAYS("গত ৭ দিন", "Last 7d"),
    LAST_30_DAYS("গত ৩০ দিন", "Last 30d"),
    LAST_90_DAYS("গত ৯০ দিন", "Last 90d"),
    THIS_QUARTER("এই কোয়ার্টার", "This Quarter"),
    LAST_YEAR("গত বছর", "Last Year")
}

private fun resolvePresetUtcBounds(preset: DatePreset): Pair<Long, Long> {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startCal = (today.clone() as Calendar)
    val endCal = (today.clone() as Calendar)

    when (preset) {
        DatePreset.LAST_7_DAYS -> startCal.add(Calendar.DAY_OF_YEAR, -6)
        DatePreset.LAST_30_DAYS -> startCal.add(Calendar.DAY_OF_YEAR, -29)
        DatePreset.LAST_90_DAYS -> startCal.add(Calendar.DAY_OF_YEAR, -89)
        DatePreset.THIS_QUARTER -> {
            val currentMonth = today.get(Calendar.MONTH)
            val quarterStartMonth = (currentMonth / 3) * 3
            startCal.set(Calendar.MONTH, quarterStartMonth)
            startCal.set(Calendar.DAY_OF_MONTH, 1)
        }
        DatePreset.LAST_YEAR -> {
            val prevYear = today.get(Calendar.YEAR) - 1
            startCal.set(prevYear, Calendar.JANUARY, 1)
            endCal.set(prevYear, Calendar.DECEMBER, 31)
        }
    }

    return localMsToUtcPickerDate(startCal.timeInMillis) to localMsToUtcPickerDate(endCal.timeInMillis)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportCustomDateRangeDialog(
    initialStartMs: Long?,
    initialEndMs: Long?,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val yearRange = remember(currentYear) { (currentYear - 10)..(currentYear + 1) }

    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartMs?.let(::localMsToUtcPickerDate),
        initialSelectedEndDateMillis = initialEndMs?.let(::localMsToUtcPickerDate),
        initialDisplayedMonthMillis = (initialEndMs ?: initialStartMs)?.let(::localMsToUtcPickerDate),
        yearRange = yearRange
    )

    var monthDropdownExpanded by remember { mutableStateOf(false) }
    var yearDropdownExpanded by remember { mutableStateOf(false) }

    val monthNames = if (isBangla) {
        listOf(
            "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
        )
    } else {
        listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
    }

    val displayedCal = remember(state.displayedMonthMillis) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = state.displayedMonthMillis
        }
    }
    val displayedYear = displayedCal.get(Calendar.YEAR)
    val displayedMonth = displayedCal.get(Calendar.MONTH)

    fun jumpToYearMonth(targetYear: Int, targetMonth: Int) {
        val clampedYear = targetYear.coerceIn(yearRange.first, yearRange.last)
        val clampedMonth = targetMonth.coerceIn(Calendar.JANUARY, Calendar.DECEMBER)
        val targetMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, clampedYear)
            set(Calendar.MONTH, clampedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        state.displayedMonthMillis = targetMillis
    }

    val selectedStartLocal = state.selectedStartDateMillis?.let(::utcPickerDateToLocalMs)
    val selectedEndLocal = state.selectedEndDateMillis?.let(::utcPickerDateToLocalMs)
    val headlineText = when {
        selectedStartLocal != null && selectedEndLocal != null ->
            "${BanglaUtils.formatDate(selectedStartLocal, isBangla = isBangla)} – ${BanglaUtils.formatDate(selectedEndLocal, isBangla = isBangla)}"
        selectedStartLocal != null ->
            "${BanglaUtils.formatDate(selectedStartLocal, isBangla = isBangla)} – ..."
        else -> if (isBangla) "শুরু ও শেষ তারিখ বাছাই করুন" else "Choose start & end dates"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 16.dp)
                .testTag("custom_date_range_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBangla) "তারিখ সীমা নির্বাচন করুন" else "Select Date Range",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("btn_close_custom_date_dialog")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                                )
                            }
                        }
                        Text(
                            text = headlineText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TABULAR_NUMS
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Preset Chips
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(DatePreset.entries, key = { it.name }) { preset ->
                        val (presetStartUtc, presetEndUtc) = remember(preset) {
                            resolvePresetUtcBounds(preset)
                        }
                        val isPresetActive =
                            state.selectedStartDateMillis == presetStartUtc &&
                                state.selectedEndDateMillis == presetEndUtc
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPresetActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isPresetActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    state.setSelection(presetStartUtc, presetEndUtc)
                                    state.displayedMonthMillis = if (preset == DatePreset.LAST_YEAR) {
                                        presetStartUtc
                                    } else {
                                        presetEndUtc
                                    }
                                }
                                .testTag("date_preset_${preset.name}")
                        ) {
                            Text(
                                text = if (isBangla) preset.banglaLabel else preset.englishLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isPresetActive) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isPresetActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Fast Year & Month Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { jumpToYearMonth(displayedYear - 1, displayedMonth) },
                        enabled = displayedYear > yearRange.first,
                        modifier = Modifier.testTag("btn_prev_year")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = if (isBangla) "আগের বছর" else "Previous year"
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Month Dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { monthDropdownExpanded = true }
                                    .testTag("btn_month_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = monthNames.getOrElse(displayedMonth) { "" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = monthDropdownExpanded,
                                onDismissRequest = { monthDropdownExpanded = false }
                            ) {
                                monthNames.forEachIndexed { idx, name ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = name,
                                                fontWeight = if (idx == displayedMonth) FontWeight.Bold else FontWeight.Normal,
                                                color = if (idx == displayedMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            jumpToYearMonth(displayedYear, idx)
                                            monthDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Year Dropdown
                        Box {
                            val yearLabel = if (isBangla) {
                                BanglaUtils.toBanglaDigits(displayedYear.toLong())
                            } else {
                                displayedYear.toString()
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { yearDropdownExpanded = true }
                                    .testTag("btn_year_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = yearLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = yearDropdownExpanded,
                                onDismissRequest = { yearDropdownExpanded = false }
                            ) {
                                yearRange.reversed().forEach { yr ->
                                    val yrText = if (isBangla) BanglaUtils.toBanglaDigits(yr.toLong()) else yr.toString()
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = yrText,
                                                fontWeight = if (yr == displayedYear) FontWeight.Bold else FontWeight.Normal,
                                                color = if (yr == displayedYear) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            jumpToYearMonth(yr, displayedMonth)
                                            yearDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { jumpToYearMonth(displayedYear + 1, displayedMonth) },
                        enabled = displayedYear < yearRange.last,
                        modifier = Modifier.testTag("btn_next_year")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isBangla) "পরের বছর" else "Next year"
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                DateRangePicker(
                    state = state,
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 240.dp, max = 380.dp)
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (isBangla) "বাতিল" else "Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val s = state.selectedStartDateMillis
                            val e = state.selectedEndDateMillis ?: s
                            if (s != null && e != null) {
                                onConfirm(utcPickerDateToLocalMs(s), utcPickerDateToLocalMs(e))
                            }
                        },
                        enabled = state.selectedStartDateMillis != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_apply_custom_range")
                    ) {
                        Text(
                            text = if (isBangla) "প্রয়োগ করুন" else "Apply",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun localMsToUtcPickerDate(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(Calendar.YEAR, localCal.get(Calendar.YEAR))
        set(Calendar.MONTH, localCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun utcPickerDateToLocalMs(utcMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
