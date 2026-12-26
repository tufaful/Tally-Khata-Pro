package com.example.ui.voice

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.entities.CustomerEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.domain.parser.VoiceTransactionParser
import com.example.domain.utils.BanglaUtils
import com.example.ui.theme.TallyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceEntryDialog(
    customers: List<CustomerEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onBeforeExternalLaunch: () -> Unit = {},
    onExternalLaunchAborted: () -> Unit = {},
    onSaveTransaction: (customerId: Long, type: TransactionType, amount: Long, note: String) -> Unit
) {
    val context = LocalContext.current
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    var inputText by remember { mutableStateOf("") }
    var showConfirmation by remember { mutableStateOf(false) }

    // Editable confirmation state (never silently fall back to first customer or 1L!)
    var selectedCustomerId by remember { mutableLongStateOf(0L) }
    var customerWasMatched by remember { mutableStateOf(false) }
    var detectedNameHint by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TransactionType.CREDIT) }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var customerDropdownExpanded by remember { mutableStateOf(false) }

    var customerSearchQuery by remember { mutableStateOf("") }

    fun applyParsedResult(text: String) {
        val parsed = VoiceTransactionParser.parse(text, customers, isBangla = isBangla)
        selectedCustomerId = parsed.matchedCustomer?.id ?: 0L
        customerWasMatched = parsed.matchedCustomer != null
        detectedNameHint = parsed.detectedCustomerName
        selectedType = parsed.type
        amountInput = if (parsed.amount > 0L) parsed.amount.toString().take(12) else ""
        val prefix = if (isBangla) "ভয়েস এন্ট্রি: " else "Voice entry: "
        noteInput = (prefix + parsed.rawText).take(500)
        showConfirmation = true
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                applyParsedResult(spoken)
            }
        }
    }

    val samplePhrases = if (isBangla) {
        listOf(
            "রহিমকে পাঁচ হাজার টাকা দিলাম",
            "করিম ৫০০ টাকা জমা দিল",
            "সুমন বাকিতে ২০০০ টাকার মাল নিল"
        )
    } else {
        listOf(
            "Rahim paid 500",
            "Karim received 1200",
            "Sumon credit 2000"
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "ভয়েস লেনদেন এন্ট্রি" else "Voice Entry",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!showConfirmation) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable {
                                onBeforeExternalLaunch()
                                try {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE,
                                            if (isBangla) "bn-BD" else "en-US"
                                        )
                                        putExtra(
                                            RecognizerIntent.EXTRA_PROMPT,
                                            if (isBangla) {
                                                "কথা বলুন: যেমন 'রহিম ৫০০ টাকা জমা দিল'"
                                            } else {
                                                "Speak: e.g. 'Rahim paid 500'"
                                            }
                                        )
                                    }
                                    speechLauncher.launch(intent)
                                } catch (_: android.content.ActivityNotFoundException) {
                                    onExternalLaunchAborted()
                                    Toast.makeText(
                                        context,
                                        if (isBangla) {
                                            "এই ডিভাইসে ভয়েস রিকগনিশন পাওয়া যায়নি। নিচে লিখে বা উদাহরণে ট্যাপ করুন।"
                                        } else {
                                            "Speech recognition is unavailable on this device. Please type or tap a sample below."
                                        },
                                        Toast.LENGTH_LONG
                                    ).show()
                                } catch (_: SecurityException) {
                                    onExternalLaunchAborted()
                                    Toast.makeText(
                                        context,
                                        if (isBangla) {
                                            "ভয়েস রিকগনিশন চালানোর অনুমতি নেই। নিচে লিখে ব্যবহার করুন।"
                                        } else {
                                            "Permission denied for speech recognition. Please type instead."
                                        },
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                            .testTag("voice_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = if (isBangla) "কথা বলতে ট্যাপ করুন" else "Tap to speak",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isBangla) "মাইক্রোফোনে ট্যাপ করে কথা বলুন" else "Tap microphone to speak",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBangla) "অথবা নিচে লিখুন বা উদাহরণ বেছে নিন" else "Or type a phrase or select a sample",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(if (isBangla) "বাংলায় বলুন বা লিখুন..." else "Speak or type transaction...")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isBangla) "উদাহরণ বাক্য:" else "Sample phrases:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        samplePhrases.forEach { phrase ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        inputText = phrase
                                        applyParsedResult(phrase)
                                    }
                            ) {
                                Text(
                                    text = "“$phrase”",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                applyParsedResult(inputText)
                            }
                        },
                        enabled = inputText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isBangla) "লেনদেন শনাক্ত করুন" else "Analyze Entry")
                    }
                } else {
                    val selectedCustomer = customers.find { it.id == selectedCustomerId }
                    val parsedAmount = BanglaUtils.parseLongSafe(amountInput) ?: 0L
                    val canSave = selectedCustomer != null && parsedAmount > 0L

                    if (customers.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.warningContainer),
                            border = BorderStroke(1.dp, colors.warningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBangla) {
                                        "এখনো কোনো কাস্টমার যোগ করা হয়নি। লেনদেন সংরক্ষণ করতে আগে একজন কাস্টমার তৈরি করুন।"
                                    } else {
                                        "No customers exist yet. Please add a customer before saving a voice entry."
                                    },
                                    fontSize = 12.sp,
                                    color = colors.onWarningContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    } else if (!customerWasMatched || parsedAmount <= 0L) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.warningContainer),
                            border = BorderStroke(1.dp, colors.warningBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        !customerWasMatched && parsedAmount <= 0L -> if (isBangla) {
                                            "কাস্টমার ও টাকার পরিমাণ শনাক্ত হয়নি। সংরক্ষণের আগে নিজে নির্বাচন করুন।"
                                        } else {
                                            "Customer and amount could not be matched. Please select them before saving."
                                        }
                                        !customerWasMatched -> if (isBangla) {
                                            "‘$detectedNameHint’ নামে কোনো কাস্টমার পাওয়া যায়নি। সঠিক কাস্টমার বেছে নিন।"
                                        } else {
                                            "No customer matched '$detectedNameHint'. Please choose the right customer."
                                        }
                                        else -> if (isBangla) {
                                            "টাকার পরিমাণ শনাক্ত হয়নি। নিচে সঠিক পরিমাণ লিখুন।"
                                        } else {
                                            "Amount was not detected. Please enter a valid amount below."
                                        }
                                    },
                                    fontSize = 12.sp,
                                    color = colors.onWarningContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Searchable Customer selector button
                    OutlinedButton(
                        onClick = {
                            if (customers.isNotEmpty()) {
                                customerDropdownExpanded = true
                            }
                        },
                        enabled = customers.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selectedCustomer == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_customer_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = selectedCustomer?.name
                                        ?: if (isBangla) "কাস্টমার নির্বাচন করুন *" else "Select Customer *",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedCustomer == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (!selectedCustomer?.phone.isNullOrBlank()) {
                                    Text(
                                        text = selectedCustomer?.phone.orEmpty(),
                                        fontSize = 11.sp,
                                        color = colors.mutedText,
                                        maxLines = 1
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

                    Spacer(modifier = Modifier.height(12.dp))

                    // Editable type toggle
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
                                .clickable { selectedType = TransactionType.CREDIT }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBangla) "পাওনা" else "Credit",
                                color = if (selectedType == TransactionType.CREDIT) colors.onCredit else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedType == TransactionType.PAYMENT) colors.payment else Color.Transparent)
                                .clickable { selectedType = TransactionType.PAYMENT }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBangla) "জমা" else "Payment",
                                color = if (selectedType == TransactionType.PAYMENT) colors.onPayment else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Editable amount
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { raw ->
                            amountInput = BanglaUtils.toEnglishDigits(raw).filter { it.isDigit() }.take(12)
                        },
                        label = { Text(if (isBangla) "টাকার পরিমাণ (৳) *" else "Amount (৳) *") },
                        prefix = { Text("৳ ") },
                        isError = parsedAmount <= 0L,
                        supportingText = if (amountInput.isNotEmpty() && parsedAmount <= 0L) {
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
                            .testTag("voice_amount_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Editable note
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it.take(500) },
                        label = { Text(if (isBangla) "বিবরণ" else "Note") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showConfirmation = false },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (isBangla) "আবার বলুন" else "Retry")
                        }

                        Button(
                            onClick = {
                                if (canSave) {
                                    onSaveTransaction(
                                        selectedCustomerId,
                                        selectedType,
                                        parsedAmount,
                                        noteInput.trim()
                                    )
                                }
                            },
                            enabled = canSave,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("confirm_voice_save_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedType == TransactionType.CREDIT) colors.credit else colors.payment,
                                contentColor = if (selectedType == TransactionType.CREDIT) colors.onCredit else colors.onPayment
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBangla) "সংরক্ষণ করুন" else "Save",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (customerDropdownExpanded) {
        val filteredCustomers = remember(customers, customerSearchQuery) {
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
            customerDropdownExpanded = false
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
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filteredCustomers, key = { it.id }) { cust ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCustomerId = cust.id
                                        customerWasMatched = true
                                        customerDropdownExpanded = false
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
                            customerDropdownExpanded = false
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
}
