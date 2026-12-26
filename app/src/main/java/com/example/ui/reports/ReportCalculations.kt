package com.example.ui.reports

import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.ChartBarData
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionType
import com.example.domain.utils.BanglaUtils
import java.util.Calendar
import kotlin.math.roundToInt

enum class ReportTypeFilter(val banglaLabel: String, val englishLabel: String) {
    ALL("সব", "All"),
    CREDIT("পাওনা", "Credit"),
    PAYMENT("জমা", "Payment")
}

data class DateRangeBounds(
    val startMs: Long,
    val endMs: Long
)

data class PeriodMetrics(
    val txns: List<TransactionEntity>,
    val credit: Long,
    val payment: Long,
    val net: Long,
    val prevCredit: Long,
    val prevPayment: Long,
    val hasComparison: Boolean,
    val creditDeltaPct: Int?,
    val paymentDeltaPct: Int?,
    val activeCustomers: Int,
    val averageTxnAmount: Long,
    val collectionRatePct: Int?
)

data class CategoryBreakdownItem(
    val category: String,
    val totalAmount: Long,
    val creditAmount: Long,
    val paymentAmount: Long,
    val txnCount: Int,
    val sharePct: Int
)

data class CustomerInsightItem(
    val customerId: Long,
    val customerName: String,
    val creditAmount: Long,
    val paymentAmount: Long,
    val totalAmount: Long,
    val txnCount: Int,
    val sharePct: Int
)

private fun Calendar.startOfDay(): Calendar = apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun Calendar.endOfDay(): Calendar = apply {
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
    set(Calendar.MILLISECOND, 999)
}

fun resolvePeriodBounds(
    period: ReportPeriod,
    customStartMs: Long?,
    customEndMs: Long?
): DateRangeBounds {
    val now = Calendar.getInstance()
    return when (period) {
        ReportPeriod.TODAY -> {
            val start = (now.clone() as Calendar).startOfDay().timeInMillis
            val end = (now.clone() as Calendar).endOfDay().timeInMillis
            DateRangeBounds(start, end)
        }
        ReportPeriod.THIS_WEEK -> {
            val startCal = (now.clone() as Calendar).apply {
                val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                val daysSinceSaturday = (dayOfWeek - Calendar.SATURDAY + 7) % 7
                add(Calendar.DAY_OF_YEAR, -daysSinceSaturday)
                startOfDay()
            }
            val end = (now.clone() as Calendar).endOfDay().timeInMillis
            DateRangeBounds(startCal.timeInMillis, end)
        }
        ReportPeriod.THIS_MONTH -> {
            val start = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                startOfDay()
            }.timeInMillis
            val end = (now.clone() as Calendar).endOfDay().timeInMillis
            DateRangeBounds(start, end)
        }
        ReportPeriod.LAST_MONTH -> {
            val cal = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
                startOfDay()
            }
            val start = cal.timeInMillis
            val end = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                endOfDay()
            }.timeInMillis
            DateRangeBounds(start, end)
        }
        ReportPeriod.THIS_YEAR -> {
            val start = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_YEAR, 1)
                startOfDay()
            }.timeInMillis
            val end = (now.clone() as Calendar).endOfDay().timeInMillis
            DateRangeBounds(start, end)
        }
        ReportPeriod.ALL_TIME -> DateRangeBounds(0L, Long.MAX_VALUE)
        ReportPeriod.CUSTOM -> {
            val rawStart = customStartMs ?: (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -6)
            }.timeInMillis
            val rawEnd = customEndMs ?: now.timeInMillis
            val s = minOf(rawStart, rawEnd)
            val e = maxOf(rawStart, rawEnd)
            val start = Calendar.getInstance().apply { timeInMillis = s; startOfDay() }.timeInMillis
            val end = Calendar.getInstance().apply { timeInMillis = e; endOfDay() }.timeInMillis
            DateRangeBounds(start, end)
        }
    }
}

fun resolvePreviousBounds(
    period: ReportPeriod,
    currentBounds: DateRangeBounds
): DateRangeBounds? {
    return when (period) {
        ReportPeriod.ALL_TIME -> null
        ReportPeriod.TODAY -> {
            val s = Calendar.getInstance().apply { timeInMillis = currentBounds.startMs; add(Calendar.DAY_OF_YEAR, -1); startOfDay() }.timeInMillis
            val e = Calendar.getInstance().apply { timeInMillis = s; endOfDay() }.timeInMillis
            DateRangeBounds(s, e)
        }
        ReportPeriod.THIS_WEEK -> {
            val s = Calendar.getInstance().apply { timeInMillis = currentBounds.startMs; add(Calendar.DAY_OF_YEAR, -7); startOfDay() }.timeInMillis
            val e = Calendar.getInstance().apply { timeInMillis = currentBounds.startMs; add(Calendar.MILLISECOND, -1) }.timeInMillis
            DateRangeBounds(s, e)
        }
        ReportPeriod.THIS_MONTH, ReportPeriod.LAST_MONTH -> {
            val startCal = Calendar.getInstance().apply {
                timeInMillis = currentBounds.startMs
                add(Calendar.MONTH, -1)
                set(Calendar.DAY_OF_MONTH, 1)
                startOfDay()
            }
            val endCal = (startCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                endOfDay()
            }
            DateRangeBounds(startCal.timeInMillis, endCal.timeInMillis)
        }
        ReportPeriod.THIS_YEAR -> {
            val startCal = Calendar.getInstance().apply {
                timeInMillis = currentBounds.startMs
                add(Calendar.YEAR, -1)
                set(Calendar.DAY_OF_YEAR, 1)
                startOfDay()
            }
            val endCal = (startCal.clone() as Calendar).apply {
                set(Calendar.MONTH, Calendar.DECEMBER)
                set(Calendar.DAY_OF_MONTH, 31)
                endOfDay()
            }
            DateRangeBounds(startCal.timeInMillis, endCal.timeInMillis)
        }
        ReportPeriod.CUSTOM -> {
            val span = (currentBounds.endMs - currentBounds.startMs).coerceAtLeast(86_400_000L)
            val prevEnd = currentBounds.startMs - 1L
            val prevStart = (prevEnd - span).coerceAtLeast(0L)
            DateRangeBounds(prevStart, prevEnd)
        }
    }
}

private fun calcDeltaPct(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    return (((current - previous).toDouble() / previous.toDouble()) * 100.0).roundToInt()
}

fun filterTransactionsByTypeAndCategory(
    txns: List<TransactionEntity>,
    typeFilter: ReportTypeFilter,
    selectedCategory: String?
): List<TransactionEntity> {
    return txns.filter { txn ->
        val matchesType = when (typeFilter) {
            ReportTypeFilter.ALL -> true
            ReportTypeFilter.CREDIT -> txn.type == TransactionType.CREDIT.name
            ReportTypeFilter.PAYMENT -> txn.type == TransactionType.PAYMENT.name
        }
        val matchesCategory = selectedCategory.isNullOrBlank() || txn.category == selectedCategory
        matchesType && matchesCategory
    }
}

fun computePeriodMetrics(
    allTransactions: List<TransactionEntity>,
    period: ReportPeriod,
    bounds: DateRangeBounds,
    typeFilter: ReportTypeFilter,
    selectedCategory: String?
): PeriodMetrics {
    val inPeriodRaw = if (bounds.startMs == 0L && bounds.endMs == Long.MAX_VALUE) {
        allTransactions
    } else {
        allTransactions.filter { it.date in bounds.startMs..bounds.endMs }
    }
    val txns = filterTransactionsByTypeAndCategory(inPeriodRaw, typeFilter, selectedCategory)

    var credit = 0L
    var payment = 0L
    val customerIds = HashSet<Long>()
    for (t in txns) {
        if (t.type == TransactionType.CREDIT.name) credit += t.amount else payment += t.amount
        customerIds.add(t.customerId)
    }

    val prevBounds = resolvePreviousBounds(period, bounds)
    var prevCredit = 0L
    var prevPayment = 0L
    if (prevBounds != null) {
        val prevFiltered = filterTransactionsByTypeAndCategory(
            allTransactions.filter { it.date in prevBounds.startMs..prevBounds.endMs },
            typeFilter,
            selectedCategory
        )
        for (t in prevFiltered) {
            if (t.type == TransactionType.CREDIT.name) prevCredit += t.amount else prevPayment += t.amount
        }
    }

    val collectionRate = if (credit > 0L) {
        ((payment.toDouble() / credit.toDouble()) * 100.0).roundToInt()
    } else null

    val avgAmount = if (txns.isNotEmpty()) {
        ((credit + payment) / txns.size)
    } else 0L

    return PeriodMetrics(
        txns = txns,
        credit = credit,
        payment = payment,
        net = credit - payment,
        prevCredit = prevCredit,
        prevPayment = prevPayment,
        hasComparison = prevBounds != null && (prevCredit > 0L || prevPayment > 0L),
        creditDeltaPct = if (prevBounds != null) calcDeltaPct(credit, prevCredit) else null,
        paymentDeltaPct = if (prevBounds != null) calcDeltaPct(payment, prevPayment) else null,
        activeCustomers = customerIds.size,
        averageTxnAmount = avgAmount,
        collectionRatePct = collectionRate
    )
}

fun computeCategoryBreakdown(
    txns: List<TransactionEntity>,
    isBangla: Boolean
): List<CategoryBreakdownItem> {
    if (txns.isEmpty()) return emptyList()
    val fallbackLabel = if (isBangla) "সাধারণ" else "General"
    val grouped = txns.groupBy { it.category.trim().ifEmpty { fallbackLabel } }
    val grandTotal = txns.sumOf { it.amount }.coerceAtLeast(1L)

    return grouped.map { (cat, list) ->
        var credit = 0L
        var payment = 0L
        for (t in list) {
            if (t.type == TransactionType.CREDIT.name) credit += t.amount else payment += t.amount
        }
        val total = credit + payment
        CategoryBreakdownItem(
            category = cat,
            totalAmount = total,
            creditAmount = credit,
            paymentAmount = payment,
            txnCount = list.size,
            sharePct = ((total.toDouble() / grandTotal) * 100.0).roundToInt().coerceIn(0, 100)
        )
    }.sortedByDescending { it.totalAmount }.take(6)
}

fun computeTopCustomers(
    txns: List<TransactionEntity>,
    customerMap: Map<Long, CustomerEntity>,
    isBangla: Boolean
): List<CustomerInsightItem> {
    if (txns.isEmpty()) return emptyList()
    val grouped = txns.groupBy { it.customerId }
    val grandTotal = txns.sumOf { it.amount }.coerceAtLeast(1L)

    return grouped.map { (cid, list) ->
        var credit = 0L
        var payment = 0L
        for (t in list) {
            if (t.type == TransactionType.CREDIT.name) credit += t.amount else payment += t.amount
        }
        val total = credit + payment
        CustomerInsightItem(
            customerId = cid,
            customerName = customerMap[cid]?.name ?: if (isBangla) "কাস্টমার" else "Customer",
            creditAmount = credit,
            paymentAmount = payment,
            totalAmount = total,
            txnCount = list.size,
            sharePct = ((total.toDouble() / grandTotal) * 100.0).roundToInt().coerceIn(0, 100)
        )
    }.sortedByDescending { it.totalAmount }.take(5)
}

fun generatePeriodChartData(
    period: ReportPeriod,
    bounds: DateRangeBounds,
    transactions: List<TransactionEntity>,
    isBangla: Boolean
): List<ChartBarData> {
    val cal = Calendar.getInstance()
    val monthLabelsBn = arrayOf("জা", "ফে", "মা", "এ", "মে", "জু", "জুল", "আ", "সে", "অ", "ন", "ডি")
    val monthLabelsShortBn = arrayOf("জানু", "ফেব", "মার", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্ট", "অক্টো", "নভে", "ডিসে")
    val monthLabelsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    return when (period) {
        ReportPeriod.TODAY -> {
            val labels = arrayOf(
                if (isBangla) "ভোর" else "Dawn",
                if (isBangla) "সকাল" else "Morn",
                if (isBangla) "দুপুর" else "Noon",
                if (isBangla) "বিকাল" else "Eve",
                if (isBangla) "রাত" else "Night"
            )
            val fullLabels = arrayOf(
                if (isBangla) "ভোর (১২টা–৬টা)" else "Dawn (12am–6am)",
                if (isBangla) "সকাল (৬টা–১২টা)" else "Morning (6am–12pm)",
                if (isBangla) "দুপুর (১২টা–৪টা)" else "Noon (12pm–4pm)",
                if (isBangla) "বিকাল (৪টা–৭টা)" else "Evening (4pm–7pm)",
                if (isBangla) "রাত (৭টা–১২টা)" else "Night (7pm–12am)"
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
                ChartBarData(
                    label = labels[idx],
                    creditAmount = credits[idx],
                    paymentAmount = payments[idx],
                    fullDateLabel = fullLabels[idx]
                )
            }
        }
        ReportPeriod.THIS_WEEK -> {
            val startBounds = LongArray(7)
            val endBounds = LongArray(7)
            val labels = arrayOfNulls<String>(7)
            val fullLabels = arrayOfNulls<String>(7)
            val nowMs = System.currentTimeMillis()
            for (idx in 0 until 7) {
                val daysAgo = 6 - idx
                cal.timeInMillis = nowMs
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                cal.startOfDay()
                startBounds[idx] = cal.timeInMillis
                fullLabels[idx] = BanglaUtils.formatDate(cal.timeInMillis, isBangla = isBangla)

                cal.endOfDay()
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
                    if (t.date in startBounds[idx]..endBounds[idx]) {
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
                    fullDateLabel = fullLabels[idx] ?: "",
                    isToday = (idx == 6)
                )
            }
        }
        ReportPeriod.THIS_MONTH, ReportPeriod.LAST_MONTH -> {
            val labels = arrayOf(
                if (isBangla) "সপ্তা ১" else "Wk 1",
                if (isBangla) "সপ্তা ২" else "Wk 2",
                if (isBangla) "সপ্তা ৩" else "Wk 3",
                if (isBangla) "সপ্তা ৪" else "Wk 4",
                if (isBangla) "সপ্তা ৫" else "Wk 5"
            )
            val fullLabels = arrayOf(
                if (isBangla) "তারিখ ১–৭" else "Days 1–7",
                if (isBangla) "তারিখ ৮–১৪" else "Days 8–14",
                if (isBangla) "তারিখ ১৫–২১" else "Days 15–21",
                if (isBangla) "তারিখ ২২–২৮" else "Days 22–28",
                if (isBangla) "তারিখ ২৯–৩১" else "Days 29–31"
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
                ChartBarData(
                    label = labels[idx],
                    creditAmount = credits[idx],
                    paymentAmount = payments[idx],
                    fullDateLabel = fullLabels[idx]
                )
            }
        }
        ReportPeriod.THIS_YEAR -> {
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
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
                ChartBarData(
                    label = if (isBangla) monthLabelsBn[m] else monthLabelsEn[m],
                    creditAmount = monthCredits[m],
                    paymentAmount = monthPayments[m],
                    fullDateLabel = if (isBangla) monthLabelsShortBn[m] else monthLabelsEn[m],
                    isToday = (m == currentMonth)
                )
            }
        }
        ReportPeriod.ALL_TIME -> {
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
                    "${monthLabelsShortBn[m]} ${BanglaUtils.toBanglaDigits(yrShort)}"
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
                    fullDateLabel = labels[i] ?: "",
                    isToday = (i == 5)
                )
            }
        }
        ReportPeriod.CUSTOM -> {
            val totalDays = (((bounds.endMs - bounds.startMs) / 86_400_000L) + 1L).coerceAtLeast(1L)
            val bucketCount = when {
                totalDays <= 7L -> totalDays.toInt()
                totalDays <= 42L -> 6
                else -> 6
            }
            val spanMs = (bounds.endMs - bounds.startMs + 1L).coerceAtLeast(bucketCount.toLong())
            val stepMs = spanMs / bucketCount
            val credits = LongArray(bucketCount)
            val payments = LongArray(bucketCount)
            for (t in transactions) {
                val idx = (((t.date - bounds.startMs) / stepMs).toInt()).coerceIn(0, bucketCount - 1)
                if (t.type == TransactionType.CREDIT.name) credits[idx] += t.amount
                else payments[idx] += t.amount
            }
            List(bucketCount) { i ->
                val bStart = bounds.startMs + i * stepMs
                val bEnd = if (i == bucketCount - 1) bounds.endMs else (bStart + stepMs - 1L)
                val sCal = Calendar.getInstance().apply { timeInMillis = bStart }
                val shortLabel = if (isBangla) {
                    BanglaUtils.toBanglaDigits(sCal.get(Calendar.DAY_OF_MONTH).toLong()) + "/" +
                        BanglaUtils.toBanglaDigits((sCal.get(Calendar.MONTH) + 1).toLong())
                } else {
                    "${sCal.get(Calendar.DAY_OF_MONTH)}/${sCal.get(Calendar.MONTH) + 1}"
                }
                val fullLabel = if (totalDays <= 7L) {
                    BanglaUtils.formatDate(bStart, isBangla = isBangla)
                } else {
                    "${BanglaUtils.formatDate(bStart, isBangla = isBangla)} – ${BanglaUtils.formatDate(bEnd, isBangla = isBangla)}"
                }
                ChartBarData(
                    label = shortLabel,
                    creditAmount = credits[i],
                    paymentAmount = payments[i],
                    fullDateLabel = fullLabel
                )
            }
        }
    }
}

fun formatPeriodLabel(
    period: ReportPeriod,
    bounds: DateRangeBounds,
    isBangla: Boolean
): String {
    return if (period == ReportPeriod.CUSTOM) {
        "${BanglaUtils.formatDate(bounds.startMs, isBangla = isBangla)} – ${BanglaUtils.formatDate(bounds.endMs, isBangla = isBangla)}"
    } else {
        if (isBangla) period.banglaLabel else period.englishLabel
    }
}
