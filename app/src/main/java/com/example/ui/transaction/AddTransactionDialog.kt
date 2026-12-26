package com.example.ui.transaction

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.entities.CustomerEntity
import com.example.domain.calculator.CalculatorEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionCategories
import com.example.domain.model.TransactionType
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AttachmentPreviewDialog
import com.example.ui.common.AttachmentThumbnail
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun AddTransactionDialog(
    initialType: TransactionType = TransactionType.CREDIT,
    initialCustomerId: Long? = null,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onAddCustomerClick: (() -> Unit)? = null,
    onSave: (
        customerId: Long,
        type: TransactionType,
        amount: Long,
        quantity: Double?,
        unitPrice: Long?,
        discount: Long?,
        note: String,
        category: String,
        attachmentUri: String?,
        date: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    var selectedType by remember { mutableStateOf(initialType) }
    var selectedCustomerId by remember {
        mutableLongStateOf(initialCustomerId ?: customers.firstOrNull()?.id ?: 0L)
    }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var selectedCategory by remember {
        mutableStateOf(TransactionCategories.defaultFor(initialType, isBangla))
    }

    // Date & Time state
    val calendar = remember { Calendar.getInstance() }
    var selectedTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Attachment state — track newly copied files so we delete orphans on replace/remove/cancel
    var attachmentUriStr by remember { mutableStateOf<String?>(null) }
    var newlyCopiedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAttachmentPreview by remember { mutableStateOf(false) }

    val handleDismissWithCleanup: () -> Unit = {
        newlyCopiedUris.forEach { orphan ->
            AttachmentStorageManager.deleteAttachmentIfInternal(context, orphan)
        }
        newlyCopiedUris = emptySet()
        onDismiss()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedUri = AttachmentStorageManager.copyAttachmentToInternalStorage(context, uri)
                if (savedUri != null) {
                    val previous = attachmentUriStr
                    if (previous != null && previous in newlyCopiedUris) {
                        AttachmentStorageManager.deleteAttachmentIfInternal(context, previous)
                        newlyCopiedUris = newlyCopiedUris - previous
                    }
                    newlyCopiedUris = newlyCopiedUris + savedUri
                    attachmentUriStr = savedUri
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "ছবি সংরক্ষণ করা যায়নি" else "Could not save photo",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    // Smart Calculator State
    var showCalculator by remember { mutableStateOf(false) }
    var calcModeItemized by remember { mutableStateOf(false) }
    var calcQtyInput by remember { mutableStateOf("1") }
    var calcPriceInput by remember { mutableStateOf("") }
    var calcDiscountInput by remember { mutableStateOf("0") }
    var calcExprInput by remember { mutableStateOf("") }

    // Searchable Customer Picker State
    var showCustomerPicker by remember { mutableStateOf(false) }
    var customerSearchQuery by remember { mutableStateOf("") }
    val selectedCustomer = customers.find { it.id == selectedCustomerId }

    val categories = TransactionCategories.forType(selectedType, isBangla)
    val parsedAmount = BanglaUtils.parseLongSafe(amountInput) ?: 0L

    Dialog(
        onDismissRequest = handleDismissWithCleanup,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "নতুন লেনদেন" else "New Transaction",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = handleDismissWithCleanup) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Type Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedType == TransactionType.CREDIT) colors.credit else Color.Transparent)
                            .clickable {
                                selectedType = TransactionType.CREDIT
                                selectedCategory = TransactionCategories.defaultFor(TransactionType.CREDIT, isBangla)
                            }
                            .padding(vertical = 10.dp)
                            .testTag("type_credit_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isBangla) "পাওনা" else "Credit",
                            color = if (selectedType == TransactionType.CREDIT) colors.onCredit else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selectedType == TransactionType.PAYMENT) colors.payment else Color.Transparent)
                            .clickable {
                                selectedType = TransactionType.PAYMENT
                                selectedCategory = TransactionCategories.defaultFor(TransactionType.PAYMENT, isBangla)
                            }
                            .padding(vertical = 10.dp)
                            .testTag("type_payment_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isBangla) "জমা" else "Payment",
                            color = if (selectedType == TransactionType.PAYMENT) colors.onPayment else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Customer Selection
                if (initialCustomerId == null) {
                    Text(
                        text = if (isBangla) "কাস্টমার নির্বাচন করুন *" else "Select Customer *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (customers.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.warningContainer),
                            border = BorderStroke(1.dp, colors.warningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isBangla) {
                                        "এখনো কোনো কাস্টমার যোগ করা হয়নি। লেনদেন যুক্ত করতে আগে একজন কাস্টমার তৈরি করুন।"
                                    } else {
                                        "No customers yet. Add a customer first to record a transaction."
                                    },
                                    fontSize = 13.sp,
                                    color = colors.onWarningContainer
                                )
                                if (onAddCustomerClick != null) {
                                    Button(
                                        onClick = onAddCustomerClick,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("empty_add_customer_shortcut")
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isBangla) "কাস্টমার যোগ করুন" else "Add Customer")
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showCustomerPicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("select_customer_dropdown"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = selectedCustomer?.name
                                            ?: if (isBangla) "কাস্টমার নির্বাচন করুন" else "Choose Customer",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!selectedCustomer?.phone.isNullOrBlank()) {
                                        Text(
                                            text = selectedCustomer?.phone.orEmpty(),
                                            fontSize = 12.sp,
                                            color = colors.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = if (isBangla) "কাস্টমার খুঁজুন" else "Search customer",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                } else {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBangla) "কাস্টমার: " else "Customer: ",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = selectedCustomer?.name ?: "",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Amount Field + Calculator toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBangla) "টাকার পরিমাণ (৳) *" else "Amount (৳) *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    TextButton(
                        onClick = { showCalculator = !showCalculator },
                        modifier = Modifier.testTag("toggle_calculator_button")
                    ) {
                        Icon(
                            Icons.Default.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showCalculator) {
                                if (isBangla) "ক্যালকুলেটর বন্ধ" else "Hide Calc"
                            } else {
                                if (isBangla) "ক্যালকুলেটর" else "Calculator"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                val showAmountError = amountInput.isNotEmpty() && parsedAmount <= 0L
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        amountInput = BanglaUtils.toEnglishDigits(input).filter { it.isDigit() }.take(12)
                    },
                    placeholder = { Text(if (isBangla) "০" else "0", fontSize = 20.sp) },
                    prefix = { Text("৳ ", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                    isError = showAmountError,
                    supportingText = if (showAmountError) {
                        {
                            Text(
                                if (isBangla) "০-এর বেশি টাকার পরিমাণ লিখুন"
                                else "Enter an amount greater than 0"
                            )
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_amount_input"),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    singleLine = true
                )

                if (showCalculator) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { calcModeItemized = false }) {
                                    Text(
                                        text = if (isBangla) "হিসাব" else "Expression",
                                        fontWeight = if (!calcModeItemized) FontWeight.Bold else FontWeight.Normal,
                                        color = if (!calcModeItemized) MaterialTheme.colorScheme.primary else colors.mutedText
                                    )
                                }
                                TextButton(onClick = { calcModeItemized = true }) {
                                    Text(
                                        text = if (isBangla) "পরিমাণ × দর" else "Qty × Price",
                                        fontWeight = if (calcModeItemized) FontWeight.Bold else FontWeight.Normal,
                                        color = if (calcModeItemized) MaterialTheme.colorScheme.primary else colors.mutedText
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            if (!calcModeItemized) {
                                OutlinedTextField(
                                    value = calcExprInput,
                                    onValueChange = {
                                        calcExprInput = it
                                        val result = CalculatorEngine.evaluateExpression(it)
                                        if (result != null && result >= 0L) {
                                            amountInput = result.toString().take(12)
                                        }
                                    },
                                    placeholder = {
                                        Text(if (isBangla) "যেমন: ৫ * ২৫০ + ৫০০" else "e.g. 5 * 250 + 500")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = calcQtyInput,
                                        onValueChange = { raw ->
                                            val clean = filterDecimalInput(raw)
                                            calcQtyInput = clean
                                            amountInput = calculateItemizedAmount(clean, calcPriceInput, calcDiscountInput)
                                        },
                                        label = { Text(if (isBangla) "পরিমাণ" else "Qty", fontSize = 11.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = calcPriceInput,
                                        onValueChange = { raw ->
                                            val clean = BanglaUtils.toEnglishDigits(raw).filter { it.isDigit() }.take(12)
                                            calcPriceInput = clean
                                            amountInput = calculateItemizedAmount(calcQtyInput, clean, calcDiscountInput)
                                        },
                                        label = { Text(if (isBangla) "দর" else "Price", fontSize = 11.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1.2f),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = calcDiscountInput,
                                        onValueChange = { raw ->
                                            val clean = BanglaUtils.toEnglishDigits(raw).filter { it.isDigit() }.take(12)
                                            calcDiscountInput = clean
                                            amountInput = calculateItemizedAmount(calcQtyInput, calcPriceInput, clean)
                                        },
                                        label = { Text(if (isBangla) "ছাড়" else "Disc", fontSize = 11.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Date & Time picker
                Text(
                    text = if (isBangla) "তারিখ ও সময়" else "Date & Time",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    calendar.set(Calendar.YEAR, year)
                                    calendar.set(Calendar.MONTH, month)
                                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                    selectedTimestamp = calendar.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_date_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BanglaUtils.formatDate(selectedTimestamp, isBangla), fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                    calendar.set(Calendar.MINUTE, minute)
                                    selectedTimestamp = calendar.timeInMillis
                                },
                                calendar.get(Calendar.HOUR_OF_DAY),
                                calendar.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("add_time_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BanglaUtils.formatTime(selectedTimestamp, isBangla), fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Categories Chips
                Text(
                    text = if (isBangla) "ক্যাটাগরি" else "Category",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Note Field
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text(if (isBangla) "বিবরণ বা পণ্যের নাম (ঐচ্ছিক)" else "Note / Description (Optional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_note_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Attachment Card
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val currentUri = attachmentUriStr
                            if (currentUri != null) {
                                AttachmentThumbnail(
                                    uriString = currentUri,
                                    contentDescription = if (isBangla) "সংযুক্ত ছবি দেখুন" else "View attached photo",
                                    onClick = { showAttachmentPreview = true },
                                    size = 44.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (attachmentUriStr != null) {
                                        if (isBangla) "ছবি সংযুক্ত আছে" else "Photo Attached"
                                    } else {
                                        if (isBangla) "রসিদ / পণ্যের ছবি" else "Receipt / Product Photo"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (attachmentUriStr != null) {
                                        if (isBangla) "বড় করে দেখতে ছবিতে ট্যাপ করুন" else "Tap thumbnail to preview"
                                    } else {
                                        if (isBangla) "গ্যালারি থেকে যুক্ত করুন (ঐচ্ছিক)" else "Optional from gallery"
                                    },
                                    fontSize = 11.sp,
                                    color = colors.mutedText
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (attachmentUriStr != null) {
                                IconButton(
                                    onClick = {
                                        val current = attachmentUriStr
                                        if (current != null && current in newlyCopiedUris) {
                                            AttachmentStorageManager.deleteAttachmentIfInternal(context, current)
                                            newlyCopiedUris = newlyCopiedUris - current
                                        }
                                        attachmentUriStr = null
                                    },
                                    modifier = Modifier.testTag("btn_add_remove_attachment")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = if (isBangla) "ছবি মুছুন" else "Remove photo",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("btn_add_pick_attachment")
                            ) {
                                Text(
                                    text = if (attachmentUriStr != null) {
                                        if (isBangla) "পরিবর্তন" else "Change"
                                    } else {
                                        if (isBangla) "যুক্ত করুন" else "Add"
                                    },
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = handleDismissWithCleanup) {
                        Text(if (isBangla) "বাতিল" else "Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))

                    val isValid = selectedCustomerId != 0L && parsedAmount > 0L
                    Button(
                        onClick = {
                            if (isValid) {
                                val qty = BanglaUtils.parseDoubleSafe(calcQtyInput)
                                val unitPrice = BanglaUtils.parseLongSafe(calcPriceInput)
                                val discount = BanglaUtils.parseLongSafe(calcDiscountInput)
                                val keptUri = attachmentUriStr
                                newlyCopiedUris
                                    .filter { it != keptUri }
                                    .forEach { AttachmentStorageManager.deleteAttachmentIfInternal(context, it) }
                                newlyCopiedUris = emptySet()
                                onSave(
                                    selectedCustomerId,
                                    selectedType,
                                    parsedAmount,
                                    if (showCalculator && calcModeItemized) qty else null,
                                    if (showCalculator && calcModeItemized) unitPrice else null,
                                    if (showCalculator && calcModeItemized) discount else null,
                                    noteInput.trim(),
                                    selectedCategory,
                                    keptUri,
                                    selectedTimestamp
                                )
                            }
                        },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedType == TransactionType.CREDIT) colors.credit else colors.payment,
                            contentColor = if (selectedType == TransactionType.CREDIT) colors.onCredit else colors.onPayment
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("save_transaction_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBangla) "সংরক্ষণ করুন" else "Save Transaction",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showCustomerPicker) {
        val filtered = remember(customers, customerSearchQuery) {
            val q = customerSearchQuery.trim()
            val qDigits = BanglaUtils.toEnglishDigits(q)
            if (q.isEmpty()) customers
            else customers.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.phone.contains(q) ||
                    it.phone.contains(qDigits) ||
                    it.businessName.contains(q, ignoreCase = true)
            }
        }
        Dialog(onDismissRequest = {
            showCustomerPicker = false
            customerSearchQuery = ""
        }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isBangla) "কাস্টমার নির্বাচন" else "Select Customer",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customerSearchQuery,
                        onValueChange = { customerSearchQuery = it },
                        placeholder = { Text(if (isBangla) "নাম বা মোবাইল খুঁজুন" else "Search name or phone") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.id }) { cust ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCustomerId = cust.id
                                        showCustomerPicker = false
                                        customerSearchQuery = ""
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp)
                            ) {
                                Text(
                                    text = cust.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (cust.id == selectedCustomerId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (cust.phone.isNotEmpty()) {
                                    Text(cust.phone, fontSize = 12.sp, color = colors.mutedText)
                                }
                            }
                            HorizontalDivider(color = colors.divider)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            showCustomerPicker = false
                            customerSearchQuery = ""
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(if (isBangla) "বন্ধ করুন" else "Close")
                    }
                }
            }
        }
    }

    if (showAttachmentPreview) {
        attachmentUriStr?.let { uri ->
            AttachmentPreviewDialog(
                uriString = uri,
                isBangla = isBangla,
                onDismiss = { showAttachmentPreview = false }
            )
        }
    }
}

internal fun filterDecimalInput(raw: String): String {
    val eng = BanglaUtils.toEnglishDigits(raw)
    val sb = StringBuilder(eng.length)
    var seenDot = false
    for (ch in eng) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            sb.append(ch)
            seenDot = true
        }
    }
    return sb.toString().take(10)
}

private fun calculateItemizedAmount(qtyStr: String, priceStr: String, discStr: String): String {
    val q = BanglaUtils.parseDoubleSafe(qtyStr) ?: 0.0
    val p = BanglaUtils.parseLongSafe(priceStr) ?: 0L
    val d = BanglaUtils.parseLongSafe(discStr) ?: 0L
    val tot = CalculatorEngine.calculateItemTotal(q, p, d)
    return tot.toString().take(12)
}
