package com.example.ui.transaction

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
    transaction: TransactionEntity,
    customers: List<CustomerEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        type: TransactionType,
        amount: Long,
        quantity: Double?,
        unitPrice: Long?,
        discount: Long?,
        note: String,
        category: String,
        attachmentUri: String?,
        date: Long,
        newCustomerId: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    var selectedType by remember {
        mutableStateOf(TransactionType.fromString(transaction.type))
    }
    var amountInput by remember {
        mutableStateOf(transaction.amount.toString())
    }
    var qtyInput by remember {
        mutableStateOf(transaction.quantity?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var unitPriceInput by remember {
        mutableStateOf(transaction.unitPrice?.toString() ?: "")
    }
    var discountInput by remember {
        mutableStateOf(transaction.discount?.toString() ?: "")
    }
    var noteInput by remember {
        mutableStateOf(transaction.note)
    }
    var selectedCategory by remember {
        mutableStateOf(
            transaction.category.ifEmpty {
                TransactionCategories.defaultFor(TransactionType.fromString(transaction.type), isBangla)
            }
        )
    }
    var attachmentUriStr by remember {
        mutableStateOf(transaction.attachmentUri)
    }
    var newlyCopiedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAttachmentPreview by remember { mutableStateOf(false) }

    val handleDismissWithCleanup: () -> Unit = {
        newlyCopiedUris.forEach { orphan ->
            AttachmentStorageManager.deleteAttachmentIfInternal(context, orphan)
        }
        newlyCopiedUris = emptySet()
        onDismiss()
    }

    val calendar = remember {
        Calendar.getInstance().apply { timeInMillis = transaction.date }
    }
    var currentTimestamp by remember { mutableLongStateOf(transaction.date) }

    val initialCustomer = customers.find { it.id == transaction.customerId }
    var allowCustomerChange by remember { mutableStateOf(false) }
    var selectedCustomerId by remember { mutableLongStateOf(transaction.customerId) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = AttachmentStorageManager.copyAttachmentToInternalStorage(context, uri)
                if (saved != null) {
                    val previous = attachmentUriStr
                    if (previous != null && previous in newlyCopiedUris) {
                        AttachmentStorageManager.deleteAttachmentIfInternal(context, previous)
                        newlyCopiedUris = newlyCopiedUris - previous
                    }
                    newlyCopiedUris = newlyCopiedUris + saved
                    attachmentUriStr = saved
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

    val activeCategories = TransactionCategories.forType(selectedType, isBangla)
    val parsedAmount = BanglaUtils.parseLongSafe(amountInput) ?: 0L
    val isValidAmount = parsedAmount > 0L

    Dialog(
        onDismissRequest = handleDismissWithCleanup,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp)
                .testTag("edit_transaction_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Dialog Title Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isBangla) "লেনদেন এডিট করুন" else "Edit Transaction",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBangla) {
                                "রসিদ নং: TK-${BanglaUtils.toBanglaDigits(transaction.id)}"
                            } else {
                                "Receipt: TK-${transaction.id}"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(
                        onClick = handleDismissWithCleanup,
                        modifier = Modifier.testTag("btn_close_edit_dialog")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 1. Safe Customer Association
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBangla) "কাস্টমার হিসাব" else "Customer Account",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val activeCustomer = customers.find { it.id == selectedCustomerId } ?: initialCustomer
                        Text(
                            text = activeCustomer?.name ?: if (isBangla) "অজানা কাস্টমার" else "Unknown Customer",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (activeCustomer?.phone?.isNotEmpty() == true) {
                            Text(
                                text = activeCustomer.phone,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { allowCustomerChange = !allowCustomerChange }
                        ) {
                            Checkbox(
                                checked = allowCustomerChange,
                                onCheckedChange = { allowCustomerChange = it },
                                modifier = Modifier.testTag("checkbox_allow_customer_change")
                            )
                            Text(
                                text = if (isBangla) "ভুল এন্ট্রি হলে কাস্টমার পরিবর্তন করুন" else "Change customer to fix an entry error",
                                fontSize = 12.sp,
                                color = if (allowCustomerChange) colors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (allowCustomerChange) {
                            Spacer(modifier = Modifier.height(6.dp))
                            ExposedDropdownMenuBox(
                                expanded = customerDropdownExpanded,
                                onExpandedChange = { customerDropdownExpanded = !customerDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = activeCustomer?.name ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(if (isBangla) "অন্য কাস্টমার নির্বাচন করুন" else "Select New Customer") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                        .testTag("dropdown_edit_customer"),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = customerDropdownExpanded,
                                    onDismissRequest = { customerDropdownExpanded = false }
                                ) {
                                    customers.forEach { cust ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(cust.name, fontWeight = FontWeight.SemiBold)
                                                    if (cust.phone.isNotEmpty()) {
                                                        Text(cust.phone, fontSize = 11.sp, color = colors.mutedText)
                                                    }
                                                }
                                            },
                                            onClick = {
                                                selectedCustomerId = cust.id
                                                customerDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Transaction Type Switcher
                Text(
                    text = if (isBangla) "লেনদেনের ধরন" else "Transaction Type",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedType = TransactionType.CREDIT
                                if (TransactionCategories.isPaymentCategory(selectedCategory)) {
                                    selectedCategory = TransactionCategories.defaultFor(TransactionType.CREDIT, isBangla)
                                }
                            }
                            .testTag("edit_type_credit"),
                        color = if (selectedType == TransactionType.CREDIT) colors.creditContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selectedType == TransactionType.CREDIT) BorderStroke(2.dp, colors.credit) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedType == TransactionType.CREDIT) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = colors.credit, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isBangla) "পাওনা" else "Credit",
                                fontWeight = FontWeight.Bold,
                                color = if (selectedType == TransactionType.CREDIT) colors.credit else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedType = TransactionType.PAYMENT
                                if (TransactionCategories.isCreditCategory(selectedCategory)) {
                                    selectedCategory = TransactionCategories.defaultFor(TransactionType.PAYMENT, isBangla)
                                }
                            }
                            .testTag("edit_type_payment"),
                        color = if (selectedType == TransactionType.PAYMENT) colors.paymentContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selectedType == TransactionType.PAYMENT) BorderStroke(2.dp, colors.payment) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedType == TransactionType.PAYMENT) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = colors.payment, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isBangla) "জমা" else "Payment",
                                fontWeight = FontWeight.Bold,
                                color = if (selectedType == TransactionType.PAYMENT) colors.payment else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Amount Field
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        amountInput = BanglaUtils.toEnglishDigits(input).filter { it.isDigit() }.take(12)
                    },
                    label = { Text(if (isBangla) "টাকার পরিমাণ *" else "Amount *") },
                    leadingIcon = {
                        Text(
                            text = "৳",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedType == TransactionType.CREDIT) colors.credit else colors.payment,
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_amount_input"),
                    singleLine = true
                )

                if (parsedAmount > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "= ${BanglaUtils.formatTaka(parsedAmount, isBangla = isBangla, showSymbol = true)}",
                        fontSize = 12.sp,
                        color = if (selectedType == TransactionType.CREDIT) colors.credit else colors.payment,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 4. Itemized Calculation Fields
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isBangla) "পণ্য বা হিসাবের বিস্তারিত (ঐচ্ছিক)" else "Itemized Details (Optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = qtyInput,
                                onValueChange = { qtyInput = filterDecimalInput(it) },
                                label = { Text(if (isBangla) "পরিমাণ" else "Qty", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_quantity_input"),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = unitPriceInput,
                                onValueChange = { unitPriceInput = BanglaUtils.toEnglishDigits(it).filter { ch -> ch.isDigit() }.take(12) },
                                label = { Text(if (isBangla) "একক দর" else "Price", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("edit_unit_price_input"),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = BanglaUtils.toEnglishDigits(it).filter { ch -> ch.isDigit() }.take(12) },
                                label = { Text(if (isBangla) "ছাড়" else "Discount", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_discount_input"),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true
                            )
                        }

                        val qVal = BanglaUtils.parseDoubleSafe(qtyInput)
                        val pVal = BanglaUtils.parseLongSafe(unitPriceInput)
                        val dVal = BanglaUtils.parseLongSafe(discountInput) ?: 0L

                        if (qVal != null && pVal != null) {
                            val calculatedTotal = CalculatorEngine.calculateItemTotal(qVal, pVal, dVal)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val formattedCalc = BanglaUtils.formatTaka(calculatedTotal, isBangla = isBangla)
                                Text(
                                    text = if (isBangla) "হিসাবকৃত মোট: $formattedCalc" else "Calculated: $formattedCalc",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = { amountInput = calculatedTotal.toString().take(12) },
                                    modifier = Modifier.testTag("btn_apply_calculated_amount")
                                ) {
                                    Text(
                                        text = if (isBangla) "মোট টাকায় বসান" else "Apply Total",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 5. Date and Time Editing
                Text(
                    text = if (isBangla) "তারিখ ও সময়" else "Date & Time",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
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
                                    currentTimestamp = calendar.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_date_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BanglaUtils.formatDate(currentTimestamp, isBangla = isBangla), fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                    calendar.set(Calendar.MINUTE, minute)
                                    currentTimestamp = calendar.timeInMillis
                                },
                                calendar.get(Calendar.HOUR_OF_DAY),
                                calendar.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("edit_time_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BanglaUtils.formatTime(currentTimestamp, isBangla = isBangla), fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 6. Category Chips
                Text(
                    text = if (isBangla) "ক্যাটাগরি" else "Category",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeCategories) { cat ->
                        val isSelected = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { selectedCategory = cat }
                                .testTag("edit_cat_$cat")
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 7. Note / Memo
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text(if (isBangla) "বিবরণ বা নোট" else "Note / Description") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_note_input"),
                    minLines = 2,
                    maxLines = 4
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 8. Attachment / Photo with Preview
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
                                    size = 46.dp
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
                                        if (isBangla) "গ্যালারি থেকে ছবি যুক্ত করুন" else "Attach image from gallery"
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
                                    modifier = Modifier.testTag("btn_remove_attachment")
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
                                modifier = Modifier.testTag("btn_pick_attachment")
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = handleDismissWithCleanup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_cancel_edit"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isBangla) "বাতিল" else "Cancel")
                    }

                    Button(
                        onClick = { if (isValidAmount) showConfirmDialog = true },
                        enabled = isValidAmount,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("btn_save_edit"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(if (isBangla) "সংরক্ষণ করুন" else "Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = {
                Icon(
                    Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = colors.warning,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = if (isBangla) "নিশ্চিতকরণ" else "Confirm Edit",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBangla) {
                            "আপনি কি এই লেনদেনের তথ্য পরিবর্তন করতে চান?"
                        } else {
                            "Are you sure you want to update this transaction?"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBangla) {
                            "সংশ্লিষ্ট কাস্টমারের জের স্বয়ংক্রিয়ভাবে পুনর্গণনা করা হবে।"
                        } else {
                            "The customer's balance will be recalculated automatically from transaction history."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        val qParsed = BanglaUtils.parseDoubleSafe(qtyInput)
                        val uPriceParsed = BanglaUtils.parseLongSafe(unitPriceInput)
                        val discParsed = BanglaUtils.parseLongSafe(discountInput)
                        val finalCustId = if (allowCustomerChange && selectedCustomerId != transaction.customerId) {
                            selectedCustomerId
                        } else {
                            null
                        }

                        val keptUri = attachmentUriStr
                        newlyCopiedUris
                            .filter { it != keptUri }
                            .forEach { AttachmentStorageManager.deleteAttachmentIfInternal(context, it) }
                        newlyCopiedUris = emptySet()

                        onSave(
                            transaction.id,
                            selectedType,
                            parsedAmount,
                            qParsed,
                            uPriceParsed,
                            discParsed,
                            noteInput.trim(),
                            selectedCategory,
                            keptUri,
                            currentTimestamp,
                            finalCustId
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_confirm_edit_transaction")
                ) {
                    Text(if (isBangla) "পরিবর্তন করুন" else "Confirm Change", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("btn_cancel_confirm_edit")
                ) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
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
