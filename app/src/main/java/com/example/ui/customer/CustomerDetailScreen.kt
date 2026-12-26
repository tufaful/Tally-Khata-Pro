package com.example.ui.customer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.pdf.CustomerStatementPdfGenerator
import com.example.domain.scheduler.ReminderNotificationScheduler
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.common.PdfActionBottomSheet
import com.example.ui.common.TransactionRow
import com.example.ui.theme.TABULAR_NUMS
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: CustomerEntity,
    transactions: List<TransactionEntity>,
    businessName: String,
    language: AppLanguage,
    privacyMode: Boolean,
    onBackClick: () -> Unit,
    onAddCreditClick: () -> Unit,
    onAddPaymentClick: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onUpdateCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onAddReminder: (customerId: Long, dateTime: Long, note: String) -> Unit,
    khataName: String = "",
    ownerName: String = "",
    businessPhone: String = ""
) {
    val context = LocalContext.current
    val isBangla = language == AppLanguage.BANGLA

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showStatementSheet by remember { mutableStateOf(false) }

    val colors = TallyTheme.colors
    val isDue = customer.currentBalance > 0
    val isAdvance = customer.currentBalance < 0
    val statusColor = when {
        isDue -> colors.credit
        isAdvance -> colors.payment
        else -> colors.settled
    }
    val heroBg = when {
        isDue -> colors.creditContainer
        isAdvance -> colors.paymentContainer
        else -> colors.settledContainer
    }
    val heroBorder = when {
        isDue -> colors.creditBorder
        isAdvance -> colors.paymentBorder
        else -> colors.settledBorder
    }
    val heroLabel = when {
        isDue -> if (isBangla) "বর্তমান মোট পাওনা" else "Current Due"
        isAdvance -> if (isBangla) "বর্তমান মোট দেনা" else "Current Advance"
        else -> if (isBangla) "হিসাব পরিশোধিত" else "Account Settled"
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = customer.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitleText = when {
                            customer.businessName.isNotEmpty() && customer.phone.isNotEmpty() -> "${customer.businessName} • ${customer.phone}"
                            customer.businessName.isNotEmpty() -> customer.businessName
                            customer.phone.isNotEmpty() -> customer.phone
                            else -> null
                        }
                        if (subtitleText != null) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBangla) "ফিরে যান" else "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = if (isBangla) "কাস্টমার সম্পাদনা" else "Edit Customer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = if (isBangla) "কাস্টমার মুছে ফেলুন" else "Delete Customer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 0.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onAddCreditClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_add_credit_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.credit)
                        ) {
                            Text(
                                text = if (isBangla) "+ পাওনা" else "+ Credit",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Button(
                            onClick = onAddPaymentClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_add_payment_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.payment)
                        ) {
                            Text(
                                text = if (isBangla) "− জমা" else "− Payment",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = heroBg),
                    border = BorderStroke(1.dp, heroBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = heroLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AmountText(
                            amount = abs(customer.currentBalance),
                            isPrivacyMode = privacyMode,
                            isBangla = isBangla,
                            fontSize = 32,
                            color = statusColor
                        )
                    }
                }
            }

            // Quick Contact / Communication Buttons
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CustomerActionTile(
                            icon = Icons.Default.Call,
                            label = if (isBangla) "কল" else "Call",
                            iconTint = colors.credit,
                            containerColor = colors.creditContainer,
                            testTag = "btn_call_customer",
                            onClick = {
                                val cleanPhone = SecurityUtils.sanitizePhoneForUri(customer.phone)
                                if (cleanPhone.isNotEmpty()) {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", cleanPhone, null))
                                    try {
                                        context.startActivity(dialIntent)
                                    } catch (_: Exception) {
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "কল করার অ্যাপ পাওয়া যায়নি" else "No dialer app available",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "মোবাইল নম্বর দেওয়া নেই" else "No phone number available",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CustomerActionTile(
                            icon = Icons.Default.Sms,
                            label = if (isBangla) "এসএমএস" else "SMS",
                            iconTint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            testTag = "btn_sms_customer",
                            onClick = {
                                val cleanPhone = SecurityUtils.sanitizePhoneForUri(customer.phone)
                                if (cleanPhone.isNotEmpty()) {
                                    val balanceSummary = BanglaUtils.formatBalanceForMessage(customer.currentBalance, isBangla)
                                    val smsBody = if (isBangla) {
                                        "প্রিয় ${customer.name}, ${businessName}-এ আপনার $balanceSummary। ধন্যবাদ।"
                                    } else {
                                        "Dear ${customer.name}, your account at $businessName shows $balanceSummary. Thank you."
                                    }
                                    val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", cleanPhone, null)).apply {
                                        putExtra("sms_body", smsBody)
                                    }
                                    try {
                                        context.startActivity(smsIntent)
                                    } catch (_: Exception) {
                                        try {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, smsBody)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    sendIntent,
                                                    if (isBangla) "শেয়ার করুন" else "Share"
                                                )
                                            )
                                        } catch (_: Exception) {
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "এসএমএস বা শেয়ার অ্যাপ পাওয়া যায়নি" else "No SMS or share app available",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "মোবাইল নম্বর দেওয়া নেই" else "No phone number available",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        CustomerActionTile(
                            icon = Icons.Default.Alarm,
                            label = if (isBangla) "তাগাদা" else "Alert",
                            iconTint = colors.warning,
                            containerColor = colors.warningContainer,
                            testTag = "btn_reminder_customer",
                            onClick = { showReminderDialog = true },
                            modifier = Modifier.weight(1f)
                        )

                        CustomerActionTile(
                            icon = Icons.Default.Share,
                            label = if (isBangla) "শেয়ার" else "Share",
                            iconTint = colors.settled,
                            containerColor = colors.settledContainer,
                            testTag = "btn_share_customer",
                            onClick = {
                                val balanceSummary = BanglaUtils.formatBalanceForMessage(customer.currentBalance, isBangla)
                                val totalCreditFormatted = BanglaUtils.formatTaka(customer.totalCredit, isBangla = isBangla, showSymbol = true)
                                val totalPaymentFormatted = BanglaUtils.formatTaka(customer.totalPayment, isBangla = isBangla, showSymbol = true)
                                val shareText = if (isBangla) {
                                    "হিসাবের বিবরণ: ${customer.name}\n${businessName}\n$balanceSummary\nমোট পাওনা: $totalCreditFormatted\nমোট জমা: $totalPaymentFormatted"
                                } else {
                                    "Account Summary: ${customer.name}\n${businessName}\nBalance: $balanceSummary\nTotal Credit: $totalCreditFormatted\nTotal Payment: $totalPaymentFormatted"
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                try {
                                    context.startActivity(
                                        Intent.createChooser(
                                            sendIntent,
                                            if (isBangla) "শেয়ার করুন" else "Share"
                                        )
                                    )
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "শেয়ার করার অ্যাপ পাওয়া যায়নি" else "No app available to share",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        CustomerActionTile(
                            icon = Icons.Outlined.PictureAsPdf,
                            label = if (isBangla) "পিডিএফ" else "PDF",
                            iconTint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            testTag = "btn_statement_customer",
                            onClick = { showStatementSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Statistics Strip: Total Credit, Total Payment, Total Txns
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isBangla) "মোট পাওনা" else "Total Credit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            AmountText(
                                amount = customer.totalCredit,
                                isPrivacyMode = privacyMode,
                                isBangla = isBangla,
                                fontSize = 14,
                                fontWeight = FontWeight.Bold,
                                color = colors.credit
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isBangla) "মোট জমা" else "Total Payment",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            AmountText(
                                amount = customer.totalPayment,
                                isPrivacyMode = privacyMode,
                                isBangla = isBangla,
                                fontSize = 14,
                                fontWeight = FontWeight.Bold,
                                color = colors.payment
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isBangla) "মোট লেনদেন" else "Total Txns",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (isBangla) "${BanglaUtils.toBanglaDigits(customer.totalTransactions.toLong())} টি" else "${customer.totalTransactions} Txns",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TABULAR_NUMS),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                LedgerSectionHeader(
                    title = if (isBangla) "লেনদেনের ইতিহাস (${BanglaUtils.toBanglaDigits(transactions.size.toLong())})" else "Transaction History (${transactions.size})"
                )
            }

            if (transactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyStateView(
                            title = if (isBangla) "কোনো লেনদেন পাওয়া যায়নি" else "No transactions yet",
                            subtitle = if (isBangla) "নিচের বাটন দিয়ে পাওনা বা জমা এন্ট্রি করুন" else "Add credit or payment using buttons below",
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
                            transactions.forEachIndexed { index, txn ->
                                TransactionRow(
                                    transaction = txn,
                                    customerName = customer.name,
                                    isPrivacyMode = privacyMode,
                                    isBangla = isBangla,
                                    onClick = { onTransactionClick(txn) },
                                    showCustomerName = false,
                                    asCard = false
                                )
                                if (index < transactions.lastIndex) {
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
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }

    // Edit Customer Dialog
    if (showEditDialog) {
        var editName by remember { mutableStateOf(customer.name) }
        var editPhone by remember { mutableStateOf(customer.phone) }
        var editAddress by remember { mutableStateOf(customer.address) }
        var editBusiness by remember { mutableStateOf(customer.businessName) }
        var editNotes by remember { mutableStateOf(customer.notes) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (isBangla) "কাস্টমার তথ্য পরিবর্তন" else "Edit Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(if (isBangla) "নাম" else "Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text(if (isBangla) "মোবাইল" else "Phone") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBusiness,
                        onValueChange = { editBusiness = it },
                        label = { Text(if (isBangla) "দোকান / প্রতিষ্ঠান" else "Business") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editAddress,
                        onValueChange = { editAddress = it },
                        label = { Text(if (isBangla) "ঠিকানা" else "Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text(if (isBangla) "মন্তব্য" else "Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            onUpdateCustomer(
                                customer.copy(
                                    name = editName.trim(),
                                    phone = editPhone.trim(),
                                    businessName = editBusiness.trim(),
                                    address = editAddress.trim(),
                                    notes = editNotes.trim()
                                )
                            )
                            showEditDialog = false
                        }
                    },
                    enabled = editName.isNotBlank()
                ) {
                    Text(if (isBangla) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Delete Confirmation
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isBangla) "কাস্টমার মুছে ফেলবেন?" else "Delete Customer?") },
            text = {
                Text(
                    if (isBangla)
                        "কাস্টমারকে রিসাইকেল বিনে পাঠানো হবে। পরবর্তীতে পুনরুদ্ধার করতে পারবেন।"
                    else
                        "The customer will be moved to the Recycle Bin."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(customer.id)
                        showDeleteConfirm = false
                        onBackClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Add Reminder Dialog
    if (showReminderDialog) {
        var reminderNote by remember(isBangla) {
            mutableStateOf(if (isBangla) "বাকি টাকার তাগাদা" else "Payment reminder")
        }
        var reminderDays by remember { mutableStateOf(3) }

        val saveReminderWithToast: (Boolean) -> Unit = { hasPermission ->
            val futureTime = System.currentTimeMillis() + (reminderDays * 86400000L)
            onAddReminder(customer.id, futureTime, reminderNote.trim())
            showReminderDialog = false
            Toast.makeText(
                context,
                when {
                    !hasPermission && isBangla -> "রিমাইন্ডার সেট হয়েছে। নোটিফিকেশন চালু না থাকায় অ্যালার্ট দেখানো হবে না।"
                    !hasPermission -> "Reminder saved. Notifications are disabled so no alert will appear."
                    isBangla -> "তাগাদা রিমাইন্ডার সেট করা হয়েছে"
                    else -> "Reminder set successfully"
                },
                Toast.LENGTH_SHORT
            ).show()
        }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            saveReminderWithToast(granted)
        }

        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text(if (isBangla) "তাগাদা রিমাইন্ডার সেট করুন" else "Set Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isBangla) "কাস্টমার: ${customer.name}" else "Customer: ${customer.name}",
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = reminderNote,
                        onValueChange = { reminderNote = it },
                        label = { Text(if (isBangla) "মন্তব্য" else "Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 3, 7, 15).forEach { d ->
                            val isSelected = reminderDays == d
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { reminderDays = d }
                            ) {
                                Text(
                                    text = if (isBangla) "${BanglaUtils.toBanglaDigits(d.toLong())} দিন" else "${d}d",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !ReminderNotificationScheduler.hasNotificationPermission(context)
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            saveReminderWithToast(true)
                        }
                    }
                ) {
                    Text(if (isBangla) "সেট করুন" else "Set Reminder")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showStatementSheet) {
        val safeKhataName = khataName.ifBlank { if (isBangla) "খাতা" else "Ledger" }
        val countLabel = if (isBangla) {
            "${BanglaUtils.toBanglaDigits(transactions.size.toLong())}টি লেনদেন"
        } else {
            "${transactions.size} transactions"
        }

        PdfActionBottomSheet(
            title = if (isBangla) "কাস্টমার স্টেটমেন্ট PDF" else "Customer Statement PDF",
            subtitle = "${customer.name} • $countLabel",
            isBangla = isBangla,
            onDismiss = { showStatementSheet = false },
            onSharePdf = { useInkSaver ->
                val file = withContext(Dispatchers.IO) {
                    val statementData = CustomerStatementPdfGenerator.buildStatementData(
                        businessName = businessName,
                        ownerName = ownerName,
                        businessPhone = businessPhone,
                        khataName = safeKhataName,
                        customer = customer,
                        transactions = transactions,
                        generatedAt = BanglaUtils.formatDateTime(System.currentTimeMillis(), isBangla = isBangla),
                        isBangla = isBangla
                    )
                    CustomerStatementPdfGenerator.generateStatementPdf(
                        context = context,
                        statement = statementData,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
                if (file != null) {
                    val shared = CustomerStatementPdfGenerator.shareStatementFile(
                        context = context,
                        file = file,
                        customerName = customer.name,
                        isBangla = isBangla
                    )
                    if (!shared) {
                        Toast.makeText(
                            context,
                            if (isBangla) "স্টেটমেন্ট শেয়ার করা যায়নি" else "Could not share statement PDF",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    shared
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "PDF স্টেটমেন্ট তৈরি করা যায়নি" else "Failed to generate statement PDF",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            },
            onPrintPdf = { useInkSaver ->
                val file = withContext(Dispatchers.IO) {
                    val statementData = CustomerStatementPdfGenerator.buildStatementData(
                        businessName = businessName,
                        ownerName = ownerName,
                        businessPhone = businessPhone,
                        khataName = safeKhataName,
                        customer = customer,
                        transactions = transactions,
                        generatedAt = BanglaUtils.formatDateTime(System.currentTimeMillis(), isBangla = isBangla),
                        isBangla = isBangla
                    )
                    CustomerStatementPdfGenerator.generateStatementPdf(
                        context = context,
                        statement = statementData,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
                if (file != null) {
                    val printed = CustomerStatementPdfGenerator.printStatementFile(
                        context = context,
                        file = file,
                        customerName = customer.name,
                        isBangla = isBangla
                    )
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
                        if (isBangla) "PDF স্টেটমেন্ট তৈরি করা যায়নি" else "Failed to generate statement PDF",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        )
    }
}

@Composable
private fun CustomerActionTile(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

