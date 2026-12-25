package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.CustomerFilter
import com.example.domain.model.CustomerSort
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.EmptyStateView
import com.example.ui.common.TallyHeader
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme
import kotlin.math.abs

@Composable
fun CustomerListScreen(
    khataName: String,
    businessName: String,
    customers: List<CustomerEntity>,
    searchQuery: String,
    currentFilter: CustomerFilter,
    currentSort: CustomerSort,
    language: AppLanguage,
    privacyMode: Boolean,
    onKhataClick: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CustomerFilter) -> Unit,
    onSortChange: (CustomerSort) -> Unit,
    onCustomerClick: (CustomerEntity) -> Unit,
    onAddCustomerClick: () -> Unit
) {
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TallyHeader(
                khataName = khataName,
                businessName = businessName,
                language = language,
                privacyMode = privacyMode,
                onKhataClick = onKhataClick,
                onTogglePrivacy = onTogglePrivacy,
                onToggleLanguage = onToggleLanguage
            )

            // Search Bar & Sort Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            if (isBangla) "নাম, মোবাইল বা প্রতিষ্ঠান খুঁজুন..." else "Search customer...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = if (isBangla) "খুঁজুন" else "Search",
                            tint = colors.mutedText
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = if (isBangla) "মুছুন" else "Clear",
                                    tint = colors.mutedText
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_search_input")
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable { sortMenuExpanded = true }
                            .testTag("customer_sort_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = if (isBangla) "সাজান" else "Sort",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        CustomerSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isBangla) sort.banglaLabel else sort.englishLabel,
                                        fontWeight = if (sort == currentSort) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSortChange(sort)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Filter Chips Bar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CustomerFilter.entries, key = { it.name }) { filter ->
                    val isSelected = filter == currentFilter
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onFilterChange(filter) }
                            .testTag("filter_chip_${filter.name}")
                    ) {
                        Text(
                            text = if (isBangla) filter.banglaLabel else filter.englishLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val hasActiveFilter = searchQuery.isNotBlank() || currentFilter != CustomerFilter.ALL
            if (customers.isEmpty()) {
                if (hasActiveFilter) {
                    EmptyStateView(
                        title = if (isBangla) "মিল পাওয়া যায়নি" else "No matching customers",
                        subtitle = if (isBangla) "অন্য নাম লিখে খুঁজুন অথবা ফিল্টার পরিষ্কার করুন" else "Try a different search or clear your filters",
                        buttonText = if (isBangla) "ফিল্টার মুছুন" else "Clear Filters",
                        onButtonClick = {
                            onSearchChange("")
                            onFilterChange(CustomerFilter.ALL)
                        },
                        icon = Icons.Outlined.PeopleOutline
                    )
                } else {
                    EmptyStateView(
                        title = if (isBangla) "কোনো কাস্টমার পাওয়া যায়নি" else "No customers found",
                        subtitle = if (isBangla) "নতুন কাস্টমার যোগ করতে নিচের বাটনে ট্যাপ করুন" else "Tap below to add a new customer",
                        buttonText = if (isBangla) "+ কাস্টমার যোগ করুন" else "+ Add Customer",
                        onButtonClick = onAddCustomerClick,
                        icon = Icons.Outlined.PeopleOutline
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                customers.forEachIndexed { index, customer ->
                                    CustomerListItemRow(
                                        customer = customer,
                                        privacyMode = privacyMode,
                                        isBangla = isBangla,
                                        onClick = { onCustomerClick(customer) }
                                    )
                                    if (index < customers.lastIndex) {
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
                        Spacer(modifier = Modifier.height(84.dp))
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddCustomerClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_customer_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = if (isBangla) "কাস্টমার যোগ করুন" else "Add Customer"
            )
        }
    }
}

@Composable
fun CustomerListItemRow(
    customer: CustomerEntity,
    privacyMode: Boolean,
    isBangla: Boolean,
    onClick: () -> Unit
) {
    val colors = TallyTheme.colors
    val isDue = customer.currentBalance > 0
    val isAdvance = customer.currentBalance < 0

    val statusColor = when {
        isDue -> colors.credit
        isAdvance -> colors.payment
        else -> colors.settled
    }

    val badgeBg = when {
        isDue -> colors.creditContainer
        isAdvance -> colors.paymentContainer
        else -> colors.settledContainer
    }

    val badgeTextColor = when {
        isDue -> colors.onCreditContainer
        isAdvance -> colors.onPaymentContainer
        else -> colors.settled
    }

    val statusLabel = when {
        isDue -> if (isBangla) "পাওনা" else "Due"
        isAdvance -> if (isBangla) "দেনা" else "Advance"
        else -> if (isBangla) "পরিশোধিত" else "Settled"
    }

    val formattedBalance = if (privacyMode) {
        "••••••"
    } else {
        "${if (isAdvance) "−" else ""}${BanglaUtils.formatTaka(abs(customer.currentBalance), isBangla = isBangla, showSymbol = true)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("customer_card_${customer.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = customer.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = statusColor
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val secondaryText = when {
                    customer.businessName.isNotEmpty() -> customer.businessName
                    customer.phone.isNotEmpty() -> customer.phone
                    else -> ""
                }
                if (secondaryText.isNotEmpty()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (customer.businessName.isNotEmpty()) MaterialTheme.colorScheme.primary else colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formattedBalance,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TABULAR_NUMS
                ),
                color = statusColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeBg
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = badgeTextColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
