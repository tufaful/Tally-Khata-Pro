package com.example.ui.audit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.entities.AuditLogEntity
import com.example.domain.model.AppLanguage
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.EmptyStateView
import com.example.ui.theme.TallyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(
    logs: List<AuditLogEntity>,
    language: AppLanguage,
    onBackClick: () -> Unit
) {
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        if (isBangla) "অ্যাক্টিভিটি লগ" else "Audit Logs",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBangla) "পেছনে" else "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary)
            )
        }
    ) { innerPadding ->
        if (logs.isEmpty()) {
            EmptyStateView(
                title = if (isBangla) "কোনো লগ রেকর্ড নেই" else "No audit logs yet",
                subtitle = if (isBangla) "অ্যাপে লেনদেন বা পরিবর্তন হলে তা এখানে সংরক্ষিত থাকবে" else "App actions will be recorded here automatically",
                icon = Icons.Outlined.History,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(12.dp)) }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            logs.forEachIndexed { index, log ->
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
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formatAuditActionTitle(log.action, isBangla),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = log.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = BanglaUtils.formatDateTime(log.timestamp, isBangla),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedText
                                        )
                                    }
                                }
                                if (index < logs.lastIndex) {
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

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

private fun formatAuditActionTitle(action: String, isBangla: Boolean): String = when (action) {
    "KHATA_CREATED" -> if (isBangla) "নতুন খাতা তৈরি" else "Ledger Created"
    "KHATA_UPDATED" -> if (isBangla) "খাতা আপডেট" else "Ledger Updated"
    "KHATA_DELETED" -> if (isBangla) "খাতা মুছে ফেলা" else "Ledger Deleted"
    "CUSTOMER_CREATED" -> if (isBangla) "নতুন কাস্টমার" else "Customer Added"
    "CUSTOMER_UPDATED" -> if (isBangla) "কাস্টমার আপডেট" else "Customer Updated"
    "CUSTOMER_DELETED" -> if (isBangla) "কাস্টমার ট্র্যাশে পাঠানো" else "Customer Moved to Trash"
    "CUSTOMER_RESTORED" -> if (isBangla) "কাস্টমার পুনরুদ্ধার" else "Customer Restored"
    "TRANSACTION_ADDED" -> if (isBangla) "নতুন লেনদেন" else "Transaction Added"
    "TRANSACTION_EDITED" -> if (isBangla) "লেনদেন পরিবর্তন" else "Transaction Edited"
    "TRANSACTION_DELETED" -> if (isBangla) "লেনদেন ট্র্যাশে পাঠানো" else "Transaction Moved to Trash"
    "TRANSACTION_RESTORED" -> if (isBangla) "লেনদেন পুনরুদ্ধার" else "Transaction Restored"
    "TRASH_EMPTIED" -> if (isBangla) "রিসাইকেল বিন খালি" else "Recycle Bin Emptied"
    "DATA_CLEARED" -> if (isBangla) "সকল ডেটা মোছা হয়েছে" else "All Data Cleared"
    "RESTORE_MERGE" -> if (isBangla) "ব্যাকআপ মার্জ রিস্টোর" else "Backup Merge Restored"
    "RESTORE_FULL" -> if (isBangla) "ব্যাকআপ সম্পূর্ণ রিস্টোর" else "Backup Full Restored"
    else -> action.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
}
