package com.example.ui.reminders

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.CustomerEntity
import com.example.data.entities.ReminderEntity
import com.example.domain.model.AppLanguage
import com.example.domain.scheduler.ReminderNotificationScheduler
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AmountText
import com.example.ui.common.EmptyStateView
import com.example.ui.common.LedgerSectionHeader
import com.example.ui.common.TallyHeader
import com.example.ui.theme.TallyTheme
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    khataName: String,
    businessName: String,
    reminders: List<ReminderEntity>,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    privacyMode: Boolean,
    onKhataClick: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLanguage: () -> Unit,
    onMarkCompleted: (Long) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onNavigateToCustomer: (Long) -> Unit = {},
    onAddReminder: (customerId: Long, dateTime: Long, note: String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors
    val customerMap = remember(customers) { customers.associateBy { it.id } }
    val now = System.currentTimeMillis()

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingReminder by remember { mutableStateOf<Triple<Long, Long, String>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                if (isBangla) {
                    "রিমাইন্ডার অ্যালার্ট পেতে নোটিফিকেশন অনুমতি প্রয়োজন।"
                } else {
                    "Notification permission is needed to receive reminder alerts."
                },
                Toast.LENGTH_LONG
            ).show()
        }
        pendingReminder?.let { (cid, dt, note) ->
            onAddReminder(cid, dt, note)
            pendingReminder = null
            showAddDialog = false
            Toast.makeText(
                context,
                if (isBangla) "রিমাইন্ডার সেট করা হয়েছে" else "Reminder scheduled",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (customers.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_reminder_fab")
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = if (isBangla) "রিমাইন্ডার যোগ করুন" else "Add Reminder"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    LedgerSectionHeader(
                        title = if (isBangla) {
                            "বকেয়া তাগাদার তালিকা (${BanglaUtils.toBanglaDigits(reminders.size.toLong())})"
                        } else {
                            "Reminders (${reminders.size})"
                        }
                    )
                }

                if (reminders.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EmptyStateView(
                                title = if (isBangla) "কোনো তাগাদা রিমাইন্ডার নেই" else "No pending reminders",
                                subtitle = if (isBangla) {
                                    "নিচের + বাটন অথবা কাস্টমার প্রোফাইল থেকে তাগাদার সময় সেট করুন"
                                } else {
                                    "Tap + below or set a payment reminder from a customer profile"
                                },
                                icon = Icons.Outlined.NotificationsNone
                            )
                        }
                    }
                } else {
                    items(reminders, key = { it.id }) { reminder ->
                        val customer = customerMap[reminder.customerId]
                        val isOverdue = reminder.dateTime < now
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = customer != null) {
                                    customer?.let { onNavigateToCustomer(it.id) }
                                }
                                .testTag("reminder_item_${reminder.id}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isOverdue) {
                                    colors.paymentContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isOverdue) colors.paymentBorder else MaterialTheme.colorScheme.outlineVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (isOverdue) colors.paymentContainer else colors.warningContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Alarm,
                                                contentDescription = null,
                                                tint = if (isOverdue) colors.payment else colors.warning,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = customer?.name ?: if (isBangla) "কাস্টমার" else "Customer",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (isOverdue) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = colors.payment
                                                    ) {
                                                        Text(
                                                            text = if (isBangla) "সময় পার" else "Overdue",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.onPayment,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = BanglaUtils.formatDateTime(reminder.dateTime, isBangla),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isOverdue) colors.payment else colors.mutedText
                                            )
                                        }
                                    }

                                    if (customer != null) {
                                        AmountText(
                                            amount = customer.currentBalance,
                                            isPrivacyMode = privacyMode,
                                            isBangla = isBangla,
                                            fontSize = 16,
                                            color = when {
                                                customer.currentBalance > 0 -> colors.credit
                                                customer.currentBalance < 0 -> colors.payment
                                                else -> colors.settled
                                            }
                                        )
                                    }
                                }

                                if (reminder.note.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = reminder.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val cleanPhone = if (customer != null) {
                                        SecurityUtils.sanitizePhoneForUri(customer.phone)
                                    } else ""
                                    if (customer != null && cleanPhone.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                try {
                                                    val dialIntent = Intent(
                                                        Intent.ACTION_DIAL,
                                                        Uri.fromParts("tel", cleanPhone, null)
                                                    )
                                                    context.startActivity(dialIntent)
                                                } catch (_: Exception) {
                                                    Toast.makeText(
                                                        context,
                                                        if (isBangla) "কল অ্যাপ পাওয়া যায়নি" else "No dialer app available",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isBangla) "কল" else "Call", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val balanceMsg = BanglaUtils.formatBalanceForMessage(customer.currentBalance, isBangla)
                                                val smsText = if (isBangla) {
                                                    "প্রিয় ${customer.name}, $businessName-এ আপনার হিসাব: $balanceMsg। অনুগ্রহ করে পরিশোধ করুন। ধন্যবাদ।"
                                                } else {
                                                    "Dear ${customer.name}, your account status at $businessName: $balanceMsg. Please settle when convenient. Thank you."
                                                }
                                                try {
                                                    val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                                        data = Uri.fromParts("smsto", cleanPhone, null)
                                                        putExtra("sms_body", smsText)
                                                    }
                                                    context.startActivity(smsIntent)
                                                } catch (_: Exception) {
                                                    Toast.makeText(
                                                        context,
                                                        if (isBangla) "এসএমএস অ্যাপ পাওয়া যায়নি" else "No messaging app available",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isBangla) "এসএমএস" else "SMS", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    IconButton(
                                        onClick = {
                                            onMarkCompleted(reminder.id)
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "রিমাইন্ডার সম্পন্ন হয়েছে" else "Reminder marked done",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = if (isBangla) "সম্পন্ন" else "Mark Done",
                                            tint = colors.credit,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onDeleteReminder(reminder)
                                            Toast.makeText(
                                                context,
                                                if (isBangla) "রিমাইন্ডার মুছে ফেলা হয়েছে" else "Reminder deleted",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = if (isBangla) "মুছে ফেলুন" else "Delete",
                                            tint = colors.mutedText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    if (showAddDialog) {
        var selectedCustomerId by remember { mutableLongStateOf(customers.firstOrNull()?.id ?: 0L) }
        var dropdownExpanded by remember { mutableStateOf(false) }
        val cal = remember {
            Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        var triggerTimeMs by remember { mutableLongStateOf(cal.timeInMillis) }
        var noteText by remember {
            mutableStateOf(if (isBangla) "বকেয়া টাকার তাগাদা" else "Payment follow-up")
        }
        val selectedCustomer = customers.find { it.id == selectedCustomerId }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isBangla) "নতুন রিমাইন্ডার" else "New Reminder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (isBangla) "কাস্টমার" else "Customer") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            customers.forEach { cust ->
                                DropdownMenuItem(
                                    text = { Text(cust.name) },
                                    onClick = {
                                        selectedCustomerId = cust.id
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        cal.set(Calendar.YEAR, y)
                                        cal.set(Calendar.MONTH, m)
                                        cal.set(Calendar.DAY_OF_MONTH, d)
                                        triggerTimeMs = cal.timeInMillis
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(BanglaUtils.formatDate(triggerTimeMs, isBangla), fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, min ->
                                        cal.set(Calendar.HOUR_OF_DAY, h)
                                        cal.set(Calendar.MINUTE, min)
                                        triggerTimeMs = cal.timeInMillis
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(BanglaUtils.formatTime(triggerTimeMs, isBangla), fontSize = 12.sp)
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(300) },
                        label = { Text(if (isBangla) "রিমাইন্ডার নোট" else "Reminder Note") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    val isPastTime = triggerTimeMs <= System.currentTimeMillis() - 60_000L
                    if (isPastTime) {
                        Text(
                            text = if (isBangla) {
                                "অনুগ্রহ করে ভবিষ্যতের তারিখ ও সময় নির্বাচন করুন"
                            } else {
                                "Please select a future date and time"
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                val isPastTime = triggerTimeMs <= System.currentTimeMillis() - 60_000L
                Button(
                    onClick = {
                        if (selectedCustomerId > 0L && !isPastTime) {
                            val trimmedNote = noteText.trim()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !ReminderNotificationScheduler.hasNotificationPermission(context)
                            ) {
                                pendingReminder = Triple(selectedCustomerId, triggerTimeMs, trimmedNote)
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onAddReminder(selectedCustomerId, triggerTimeMs, trimmedNote)
                                showAddDialog = false
                                Toast.makeText(
                                    context,
                                    if (isBangla) "রিমাইন্ডার সেট করা হয়েছে" else "Reminder scheduled",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    enabled = selectedCustomerId > 0L && !isPastTime
                ) {
                    Text(if (isBangla) "সেট করুন" else "Set Reminder")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
