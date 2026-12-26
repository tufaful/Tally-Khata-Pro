package com.example.ui.khata

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.dao.KhataStatsRow
import com.example.data.entities.KhataEntity
import com.example.domain.model.AppLanguage
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KhataManagementScreen(
    activeKhataId: Long,
    khatas: List<KhataEntity>,
    pinnedKhataIds: Set<Long>,
    khataStatsMap: Map<Long, KhataStatsRow>,
    language: AppLanguage,
    privacyMode: Boolean,
    onBackClick: () -> Unit,
    onSwitchKhata: (Long) -> Unit,
    onTogglePinKhata: (Long) -> Unit,
    onSetDefaultKhata: (Long) -> Unit,
    onCreateKhata: (
        name: String,
        description: String,
        businessName: String,
        isDefault: Boolean,
        switchImmediately: Boolean
    ) -> Unit,
    onUpdateKhata: (KhataEntity) -> Unit,
    onDeleteKhata: (Long) -> Unit
) {
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingKhata by remember { mutableStateOf<KhataEntity?>(null) }
    var khataToDelete by remember { mutableStateOf<KhataEntity?>(null) }

    val sortedKhatas = remember(khatas, pinnedKhataIds, searchQuery) {
        val query = searchQuery.trim()
        khatas
            .filter { khata ->
                query.isEmpty() ||
                    khata.name.contains(query, ignoreCase = true) ||
                    khata.businessName.contains(query, ignoreCase = true) ||
                    khata.description.contains(query, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<KhataEntity> { pinnedKhataIds.contains(it.id) }
                    .thenByDescending { it.isDefault }
                    .thenBy { it.createdAt }
            )
    }

    val totalCustomersAll = remember(khatas, khataStatsMap) {
        khatas.sumOf { khataStatsMap[it.id]?.customerCount ?: 0 }
    }
    val totalReceivableAll = remember(khatas, khataStatsMap) {
        khatas.sumOf { khataStatsMap[it.id]?.totalReceivable ?: 0L }
    }
    val totalPayableAll = remember(khatas, khataStatsMap) {
        khatas.sumOf { khataStatsMap[it.id]?.totalPayable ?: 0L }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = if (isBangla) "খাতা ম্যানেজমেন্ট" else "Khata Management",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBangla)
                                "${BanglaUtils.toBanglaDigits(khatas.size.toLong())}টি খাতা সংরক্ষিত"
                            else
                                "${khatas.size} ledger${if (khatas.size == 1) "" else "s"} configured",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("khata_management_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBangla) "পেছনে যান" else "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = if (isBangla) "নতুন খাতা" else "New Khata",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_khata")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Overall Multi-Khata Overview Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBangla) "সকল খাতার সারসংক্ষেপ" else "All Ledgers Overview",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (isBangla)
                                        "${BanglaUtils.toBanglaDigits(totalCustomersAll.toLong())} কাস্টমার"
                                    else
                                        "$totalCustomersAll Customers",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TABULAR_NUMS
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBangla) "সর্বমোট পাওনা" else "Total Receivable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = totalReceivableAll,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 18,
                                    color = colors.credit
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = if (isBangla) "সর্বমোট দেনা / অগ্রিম" else "Total Payable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amount = totalPayableAll,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    fontSize = 18,
                                    color = colors.payment
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar (shown when there are 2+ khatas or active query)
            if (khatas.size > 1 || searchQuery.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isBangla) "খাতার নাম, দোকান বা নোট দিয়ে খুঁজুন..." else "Search by khata, shop, or note...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = if (isBangla) "খুঁজুন" else "Search",
                                tint = colors.mutedText
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = if (isBangla) "মুছুন" else "Clear"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("khata_search_input")
                    )
                }
            }

            // Empty search result
            if (sortedKhatas.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isBangla) "কোনো খাতা পাওয়া যায়নি" else "No matching khata found",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isBangla) "অন্য নাম বা নোট দিয়ে চেষ্টা করুন" else "Try a different name or clear search",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            if (searchQuery.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                TextButton(onClick = { searchQuery = "" }) {
                                    Text(if (isBangla) "অনুসন্ধান মুছুন" else "Clear Search")
                                }
                            }
                        }
                    }
                }
            } else {
                items(sortedKhatas, key = { it.id }) { khata ->
                    val isActive = khata.id == activeKhataId
                    val isPinned = pinnedKhataIds.contains(khata.id)
                    val stats = khataStatsMap[khata.id] ?: KhataStatsRow(khataId = khata.id)

                    KhataManagementCard(
                        khata = khata,
                        stats = stats,
                        isActive = isActive,
                        isPinned = isPinned,
                        canDelete = khatas.size > 1,
                        isBangla = isBangla,
                        privacyMode = privacyMode,
                        onSwitch = { onSwitchKhata(khata.id) },
                        onTogglePin = { onTogglePinKhata(khata.id) },
                        onSetDefault = { onSetDefaultKhata(khata.id) },
                        onEdit = { editingKhata = khata },
                        onDelete = { khataToDelete = khata }
                    )
                }
            }
        }
    }

    // Create Khata Dialog
    if (showCreateDialog) {
        KhataEditorDialog(
            initialKhata = null,
            isOnlyKhata = false,
            isBangla = isBangla,
            onDismiss = { showCreateDialog = false },
            onSave = { name, businessName, description, isDefault, switchImmediately ->
                onCreateKhata(name, description, businessName, isDefault, switchImmediately)
                showCreateDialog = false
            }
        )
    }

    // Edit Khata Dialog
    editingKhata?.let { khata ->
        KhataEditorDialog(
            initialKhata = khata,
            isOnlyKhata = khatas.size <= 1,
            isBangla = isBangla,
            onDismiss = { editingKhata = null },
            onSave = { name, businessName, description, isDefault, _ ->
                onUpdateKhata(
                    khata.copy(
                        name = name,
                        businessName = businessName,
                        description = description,
                        isDefault = isDefault
                    )
                )
                editingKhata = null
            }
        )
    }

    // Delete Confirmation Dialog
    khataToDelete?.let { khata ->
        val stats = khataStatsMap[khata.id]
        val customerCount = stats?.customerCount ?: 0
        AlertDialog(
            onDismissRequest = { khataToDelete = null },
            title = {
                Text(
                    text = if (isBangla) "খাতা মুছে ফেলবেন?" else "Delete Khata?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBangla) {
                        val countStr = BanglaUtils.toBanglaDigits(customerCount.toLong())
                        "আপনি কি নিশ্চিত যে '${khata.name}' খাতাটি মুছে ফেলতে চান? এই খাতায় $countStr জন কাস্টমার রয়েছে এবং মুছে ফেললে এটি আর তালিকায় দেখা যাবে না।"
                    } else {
                        "Are you sure you want to delete '${khata.name}'? It currently has $customerCount customer${if (customerCount == 1) "" else "s"} and will be removed from active ledgers."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteKhata(khata.id)
                        khataToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (isBangla) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { khataToDelete = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KhataManagementCard(
    khata: KhataEntity,
    stats: KhataStatsRow,
    isActive: Boolean,
    isPinned: Boolean,
    canDelete: Boolean,
    isBangla: Boolean,
    privacyMode: Boolean,
    onSwitch: () -> Unit,
    onTogglePin: () -> Unit,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = TallyTheme.colors

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("khata_manage_card_${khata.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row: Icon + Name + Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isPinned -> colors.warningContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = null,
                        tint = when {
                            isActive -> MaterialTheme.colorScheme.onPrimary
                            isPinned -> colors.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = khata.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isActive || isPinned || khata.isDefault) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isActive) {
                                KhataBadgePill(
                                    label = if (isBangla) "সক্রিয়" else "Active",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            if (isPinned) {
                                KhataBadgePill(
                                    label = if (isBangla) "পিন করা" else "Pinned",
                                    containerColor = colors.warningContainer,
                                    contentColor = colors.onWarningContainer
                                )
                            }
                            if (khata.isDefault) {
                                KhataBadgePill(
                                    label = if (isBangla) "ডিফল্ট" else "Default",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (khata.businessName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                tint = colors.mutedText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = khata.businessName,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (khata.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Outlined.Notes,
                                contentDescription = null,
                                tint = colors.mutedText,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = khata.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3-Column Stats Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text(
                            text = if (isBangla) "কাস্টমার" else "Customers",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isBangla) BanglaUtils.toBanglaDigits(stats.customerCount.toLong())
                            else stats.customerCount.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TABULAR_NUMS
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1.1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isBangla) "মোট পাওনা" else "Receivable",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            amount = stats.totalReceivable,
                            isPrivacyMode = privacyMode,
                            isBangla = isBangla,
                            fontSize = 14,
                            color = colors.credit
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1.1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = if (isBangla) "দেনা / অগ্রিম" else "Payable",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            amount = stats.totalPayable,
                            isPrivacyMode = privacyMode,
                            isBangla = isBangla,
                            fontSize = 14,
                            color = colors.payment
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Actions Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBangla) "বর্তমানে চালু" else "Currently Active",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = onSwitch,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_switch_khata_${khata.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBangla) "এই খাতায় যান" else "Switch",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.testTag("btn_pin_khata_${khata.id}")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) {
                                if (isBangla) "পিন সরান" else "Unpin khata"
                            } else {
                                if (isBangla) "উপরে পিন করুন" else "Pin khata"
                            },
                            tint = if (isPinned) colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { if (!khata.isDefault) onSetDefault() },
                        enabled = !khata.isDefault,
                        modifier = Modifier.testTag("btn_default_khata_${khata.id}")
                    ) {
                        Icon(
                            imageVector = if (khata.isDefault) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (khata.isDefault) {
                                if (isBangla) "ডিফল্ট খাতা" else "Default khata"
                            } else {
                                if (isBangla) "ডিফল্ট হিসেবে সেট করুন" else "Set as default"
                            },
                            tint = if (khata.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("btn_edit_khata_${khata.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = if (isBangla) "খাতা এডিট করুন" else "Edit khata",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("btn_delete_khata_${khata.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = if (isBangla) "খাতা মুছে ফেলুন" else "Delete khata",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KhataBadgePill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun KhataEditorDialog(
    initialKhata: KhataEntity?,
    isOnlyKhata: Boolean,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        businessName: String,
        description: String,
        isDefault: Boolean,
        switchImmediately: Boolean
    ) -> Unit
) {
    val isEditing = initialKhata != null
    var name by remember(initialKhata) { mutableStateOf(initialKhata?.name ?: "") }
    var businessName by remember(initialKhata) { mutableStateOf(initialKhata?.businessName ?: "") }
    var description by remember(initialKhata) { mutableStateOf(initialKhata?.description ?: "") }
    var isDefault by remember(initialKhata) { mutableStateOf(initialKhata?.isDefault ?: false) }
    var switchImmediately by remember { mutableStateOf(true) }
    var nameError by remember { mutableStateOf(false) }

    val canToggleDefault = !(isEditing && (initialKhata?.isDefault == true || isOnlyKhata))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    isEditing && isBangla -> "খাতার তথ্য এডিট করুন"
                    isEditing -> "Edit Khata Details"
                    isBangla -> "নতুন খাতা তৈরি করুন"
                    else -> "Create New Khata"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = {
                        Text(if (isBangla) "খাতার নাম *" else "Khata Name *")
                    },
                    placeholder = {
                        Text(if (isBangla) "যেমন: পাইকারি খাতা" else "e.g. Wholesale Ledger")
                    },
                    isError = nameError,
                    supportingText = if (nameError) {
                        {
                            Text(if (isBangla) "খাতার নাম আবশ্যক" else "Khata name is required")
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("khata_editor_name_input")
                )

                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = {
                        Text(if (isBangla) "দোকান / ব্যবসার নাম (ঐচ্ছিক)" else "Shop / Business Name (Optional)")
                    },
                    placeholder = {
                        Text(if (isBangla) "যেমন: মদিনা স্টোর" else "e.g. Madina Store")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("khata_editor_business_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = {
                        Text(if (isBangla) "সংক্ষিপ্ত নোট / বিবরণ (ঐচ্ছিক)" else "Short Note / Description (Optional)")
                    },
                    placeholder = {
                        Text(if (isBangla) "এই খাতার উদ্দেশ্য বা নোট লিখুন" else "Purpose or short note for this khata")
                    },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("khata_editor_note_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canToggleDefault) { isDefault = !isDefault }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isBangla) "ডিফল্ট খাতা" else "Default Khata",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !canToggleDefault && isBangla -> "অন্য খাতাকে ডিফল্ট করলে এটি স্বয়ংক্রিয়ভাবে বদলাবে"
                                !canToggleDefault -> "Set another khata as default to change this"
                                isBangla -> "অ্যাপ খুললে বা রিস্টোরে অগ্রাধিকার পাবে"
                                else -> "Prioritized as the primary ledger"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TallyTheme.colors.mutedText
                        )
                    }
                    Switch(
                        checked = isDefault,
                        onCheckedChange = { if (canToggleDefault) isDefault = it },
                        enabled = canToggleDefault
                    )
                }

                if (!isEditing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { switchImmediately = !switchImmediately }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = if (isBangla) "তৈরির পর এই খাতায় যান" else "Switch to khata after creating",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = switchImmediately,
                            onCheckedChange = { switchImmediately = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isBlank()) {
                        nameError = true
                    } else {
                        onSave(
                            trimmed,
                            businessName.trim(),
                            description.trim(),
                            isDefault,
                            switchImmediately
                        )
                    }
                },
                modifier = Modifier.testTag("khata_editor_save_btn")
            ) {
                Text(
                    if (isEditing) (if (isBangla) "সংরক্ষণ" else "Save")
                    else (if (isBangla) "তৈরি করুন" else "Create")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}
