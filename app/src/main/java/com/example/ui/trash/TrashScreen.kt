package com.example.ui.trash

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.EmptyStateView
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashCustomers: List<CustomerEntity>,
    trashTransactions: List<TransactionEntity>,
    customerNamesMap: Map<Long, String> = emptyMap(),
    language: AppLanguage,
    onBackClick: () -> Unit,
    onRestoreCustomer: (Long) -> Unit,
    onPermanentDeleteCustomer: (Long) -> Unit,
    onRestoreTransaction: (Long) -> Unit,
    onPermanentDeleteTransaction: (Long) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val context = LocalContext.current
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var customerToDeleteForever by remember { mutableStateOf<CustomerEntity?>(null) }
    var txnToDeleteForever by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        if (isBangla) "রিসাইকেল বিন" else "Recycle Bin",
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
                actions = {
                    if (trashCustomers.isNotEmpty() || trashTransactions.isNotEmpty()) {
                        IconButton(onClick = { showEmptyConfirm = true }) {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                contentDescription = if (isBangla) "বিন খালি করুন" else "Empty Trash",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            if (isBangla) "কাস্টমার (${BanglaUtils.toBanglaDigits(trashCustomers.size.toLong())})"
                            else "Customers (${trashCustomers.size})"
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            if (isBangla) "লেনদেন (${BanglaUtils.toBanglaDigits(trashTransactions.size.toLong())})"
                            else "Transactions (${trashTransactions.size})"
                        )
                    }
                )
            }

            if (selectedTab == 0) {
                if (trashCustomers.isEmpty()) {
                    EmptyStateView(
                        title = if (isBangla) "রিসাইকেল বিনে কোনো কাস্টমার নেই" else "No deleted customers",
                        subtitle = if (isBangla) "মুছে ফেলা কাস্টমার এখানে জমা হবে" else "Deleted customers will appear here",
                        icon = Icons.Outlined.PeopleOutline
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(trashCustomers, key = { it.id }) { customer ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = customer.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        if (customer.phone.isNotEmpty()) {
                                            Text(
                                                text = customer.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.mutedText,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = (if (isBangla) "জের: " else "Balance: ") + BanglaUtils.formatTaka(customer.currentBalance, isBangla),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TABULAR_NUMS),
                                            color = if (customer.currentBalance > 0) colors.credit else if (customer.currentBalance < 0) colors.payment else colors.settled
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = {
                                                onRestoreCustomer(customer.id)
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "কাস্টমার পুনরুদ্ধার করা হয়েছে" else "Customer restored",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("restore_customer_${customer.id}")
                                        ) {
                                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isBangla) "পুনরুদ্ধার" else "Restore", fontSize = 11.sp)
                                        }

                                        IconButton(onClick = { customerToDeleteForever = customer }) {
                                            Icon(
                                                Icons.Outlined.DeleteForever,
                                                contentDescription = if (isBangla) "চিরতরে মুছুন" else "Delete Forever",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (trashTransactions.isEmpty()) {
                    EmptyStateView(
                        title = if (isBangla) "রিসাইকেল বিনে কোনো লেনদেন নেই" else "No deleted transactions",
                        subtitle = if (isBangla) "মুছে ফেলা লেনদেন এখানে জমা হবে" else "Deleted transactions will appear here",
                        icon = Icons.Outlined.ReceiptLong
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(trashTransactions, key = { it.id }) { txn ->
                            val isCredit = txn.type == TransactionType.CREDIT.name
                            val customerName = customerNamesMap[txn.customerId]
                                ?: if (isBangla) "কাস্টমার" else "Customer"
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = customerName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = (if (isCredit) (if (isBangla) "পাওনা: " else "Credit: ") else (if (isBangla) "জমা: " else "Payment: ")) + BanglaUtils.formatTaka(txn.amount, isBangla),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TABULAR_NUMS),
                                            color = if (isCredit) colors.credit else colors.payment
                                        )
                                        Text(
                                            text = "${BanglaUtils.formatDate(txn.date, isBangla)}${if (txn.note.isNotEmpty()) " • ${txn.note}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedText,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = {
                                                onRestoreTransaction(txn.id)
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "লেনদেন পুনরুদ্ধার করা হয়েছে" else "Transaction restored",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("restore_txn_${txn.id}")
                                        ) {
                                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isBangla) "পুনরুদ্ধার" else "Restore", fontSize = 11.sp)
                                        }

                                        IconButton(onClick = { txnToDeleteForever = txn }) {
                                            Icon(
                                                Icons.Outlined.DeleteForever,
                                                contentDescription = if (isBangla) "চিরতরে মুছুন" else "Delete Forever",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    customerToDeleteForever?.let { customer ->
        AlertDialog(
            onDismissRequest = { customerToDeleteForever = null },
            title = { Text(if (isBangla) "চিরতরে মুছে ফেলবেন?" else "Delete Permanently?") },
            text = {
                Text(
                    if (isBangla) {
                        "‘${customer.name}’ এবং সংশ্লিষ্ট তথ্য চিরতরে মুছে যাবে। এটি আর ফিরিয়ে আনা যাবে না।"
                    } else {
                        "'${customer.name}' and all related transactions and reminders will be permanently deleted. This action cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPermanentDeleteCustomer(customer.id)
                        customerToDeleteForever = null
                        Toast.makeText(
                            context,
                            if (isBangla) "স্থায়ীভাবে মুছে ফেলা হয়েছে" else "Deleted permanently",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "চিরতরে মুছুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { customerToDeleteForever = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    txnToDeleteForever?.let { txn ->
        AlertDialog(
            onDismissRequest = { txnToDeleteForever = null },
            title = { Text(if (isBangla) "লেনদেন চিরতরে মুছবেন?" else "Delete Transaction Forever?") },
            text = {
                val amt = BanglaUtils.formatTaka(txn.amount, isBangla)
                Text(
                    if (isBangla) {
                        "$amt টাকার এই লেনদেনটি চিরতরে মুছে যাবে। এটি আর ফিরিয়ে আনা যাবে না।"
                    } else {
                        "This transaction of $amt will be permanently deleted. This cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPermanentDeleteTransaction(txn.id)
                        txnToDeleteForever = null
                        Toast.makeText(
                            context,
                            if (isBangla) "স্থায়ীভাবে মুছে ফেলা হয়েছে" else "Deleted permanently",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "চিরতরে মুছুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { txnToDeleteForever = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text(if (isBangla) "রিসাইকেল বিন খালি করবেন?" else "Empty Recycle Bin?") },
            text = {
                Text(
                    if (isBangla) {
                        "রিসাইকেল বিনের সমস্ত কাস্টমার এবং লেনদেন চিরতরে মুছে ফেলা হবে। এটি আর ফিরিয়ে আনা যাবে না।"
                    } else {
                        "All deleted items will be permanently erased. This cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEmptyTrash()
                        showEmptyConfirm = false
                        Toast.makeText(
                            context,
                            if (isBangla) "রিসাইকেল বিন খালি করা হয়েছে" else "Recycle bin emptied",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "চিরতরে মুছুন" else "Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
