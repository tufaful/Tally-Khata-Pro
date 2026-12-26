package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.preferences.PinVerificationResult
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.ui.common.TallyHeader
import com.example.ui.security.BiometricAuthHelper
import com.example.ui.security.BiometricAvailability
import com.example.ui.theme.TallyTheme

@Composable
fun SettingsScreen(
    khataName: String,
    khataCount: Int = 1,
    businessName: String,
    ownerName: String,
    phone: String,
    address: String,
    language: AppLanguage,
    themeMode: AppThemeMode,
    pinLockEnabled: Boolean,
    biometricEnabled: Boolean = false,
    privacyMode: Boolean,
    onKhataClick: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onUpdateProfile: (businessName: String, ownerName: String, phone: String, address: String) -> Unit,
    onSetPinLock: (enabled: Boolean, pin: String) -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit = {},
    onVerifyPin: (pin: String, onResult: (PinVerificationResult) -> Unit) -> Unit,
    onNavigateToKhataManagement: () -> Unit = {},
    onNavigateToBackup: () -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToAuditLogs: () -> Unit
) {
    val isBangla = language == AppLanguage.BANGLA
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var biometricAvailability by remember(context) {
        mutableStateOf(BiometricAuthHelper.checkAvailability(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricAvailability = BiometricAuthHelper.checkAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showBiometricEnrollDialog by remember { mutableStateOf(false) }
    var showBiometricUnavailableDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))

                // Business Profile Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showProfileDialog = true }
                        .testTag("settings_profile_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = businessName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${if (ownerName.isNotEmpty()) "$ownerName • " else ""}$phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TallyTheme.colors.mutedText
                                )
                            }
                        }

                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TallyTheme.colors.mutedText)
                    }
                }
            }

            item {
                Text(
                    text = if (isBangla) "খাতা ও ব্যবসা" else "Ledgers & Business",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                val countLabel = if (isBangla) {
                    val countBn = com.example.domain.utils.BanglaUtils.toBanglaDigits(khataCount.toLong())
                    "সক্রিয়: $khataName • মোট $countBn টি খাতা"
                } else {
                    "Active: $khataName • $khataCount ledger${if (khataCount == 1) "" else "s"}"
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    SettingsItemRow(
                        icon = Icons.Outlined.Book,
                        title = if (isBangla) "খাতা ম্যানেজমেন্ট" else "Khata Management",
                        subtitle = countLabel,
                        onClick = onNavigateToKhataManagement,
                        testTag = "btn_nav_khata_management"
                    )
                }
            }

            item {
                Text(
                    text = if (isBangla) "সাধারণ" else "General",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column {
                        SettingsItemRow(
                            icon = Icons.Outlined.Language,
                            title = if (isBangla) "ভাষা" else "Language",
                            subtitle = if (isBangla) "বাংলা" else "English",
                            onClick = onToggleLanguage
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        SettingsItemRow(
                            icon = Icons.Outlined.DarkMode,
                            title = if (isBangla) "থিম মোড" else "Theme Mode",
                            subtitle = if (isBangla) themeMode.banglaLabel else themeMode.englishLabel,
                            onClick = {
                                val nextTheme = when (themeMode) {
                                    AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                                    AppThemeMode.LIGHT -> AppThemeMode.DARK
                                    AppThemeMode.DARK -> AppThemeMode.SYSTEM
                                }
                                onSetThemeMode(nextTheme)
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (isBangla) "গোপনীয়তা মোড" else "Privacy Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isBangla) "ব্যালেন্স •••••• দিয়ে আড়াল করুন" else "Mask balances on screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TallyTheme.colors.mutedText
                                    )
                                }
                            }
                            Switch(
                                checked = privacyMode,
                                onCheckedChange = { onTogglePrivacy() },
                                modifier = Modifier.testTag("privacy_mode_switch")
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (isBangla) "পিন লক" else "App PIN Lock",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (pinLockEnabled) (if (isBangla) "সক্রিয়" else "Enabled") else (if (isBangla) "নিষ্ক্রিয়" else "Disabled"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TallyTheme.colors.mutedText
                                    )
                                }
                            }
                            Switch(
                                checked = pinLockEnabled,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        showPinDialog = true
                                    } else {
                                        showDisablePinDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("pin_lock_switch")
                            )
                        }

                        if (pinLockEnabled) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                            SettingsItemRow(
                                icon = Icons.Outlined.LockReset,
                                title = if (isBangla) "পিন পরিবর্তন করুন" else "Change PIN",
                                subtitle = if (isBangla) "বর্তমান পিন যাচাই করে নতুন পিন দিন" else "Verify current PIN and set a new one",
                                onClick = { showChangePinDialog = true },
                                testTag = "btn_change_pin"
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.padding(end = 8.dp)) {
                                        Text(
                                            text = if (isBangla) "ফিঙ্গারপ্রিন্ট ও বায়োমেট্রিক লক" else "Fingerprint & Biometric",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when (biometricAvailability) {
                                                BiometricAvailability.AVAILABLE -> {
                                                    if (biometricEnabled) {
                                                        if (isBangla) "ফিঙ্গারপ্রিন্ট, ফেস বা ডিভাইস লক সক্রিয়"
                                                        else "Fingerprint, face & device lock enabled"
                                                    } else {
                                                        if (isBangla) "অ্যাপ খুললে বায়োমেট্রিক দিয়ে আনলক করুন"
                                                        else "Unlock with fingerprint, face, or device lock"
                                                    }
                                                }
                                                BiometricAvailability.NOT_ENROLLED -> {
                                                    if (isBangla) "ফোনে কোনো ফিঙ্গারপ্রিন্ট বা স্ক্রিন লক সেট করা নেই"
                                                    else "No biometric or screen lock enrolled on device"
                                                }
                                                BiometricAvailability.UNAVAILABLE -> {
                                                    if (isBangla) "এই ডিভাইসে বায়োমেট্রিক সুবিধা উপলব্ধ নয়"
                                                    else "Biometric hardware unavailable on this device"
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TallyTheme.colors.mutedText
                                        )
                                    }
                                }
                                Switch(
                                    checked = biometricEnabled && biometricAvailability == BiometricAvailability.AVAILABLE,
                                    onCheckedChange = { isChecked ->
                                        if (!isChecked) {
                                            onSetBiometricEnabled(false)
                                        } else {
                                            val latest = BiometricAuthHelper.checkAvailability(context)
                                            biometricAvailability = latest
                                            when (latest) {
                                                BiometricAvailability.AVAILABLE -> {
                                                    onSetBiometricEnabled(true)
                                                    Toast.makeText(
                                                        context,
                                                        if (isBangla) "বায়োমেট্রিক আনলক চালু হয়েছে"
                                                        else "Biometric unlock enabled",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                BiometricAvailability.NOT_ENROLLED -> {
                                                    showBiometricEnrollDialog = true
                                                }
                                                BiometricAvailability.UNAVAILABLE -> {
                                                    showBiometricUnavailableDialog = true
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("biometric_lock_switch")
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isBangla) "ডেটা ও ব্যাকআপ" else "Data & Backup",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column {
                        SettingsItemRow(
                            icon = Icons.Outlined.Backup,
                            title = if (isBangla) "ব্যাকআপ ও রিস্টোর" else "Backup & Restore",
                            subtitle = if (isBangla) "অফলাইন ফাইল সংরক্ষণ ও পুনরুদ্ধার" else "Manage offline snapshots",
                            onClick = onNavigateToBackup,
                            testTag = "btn_nav_backup"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        SettingsItemRow(
                            icon = Icons.Outlined.Delete,
                            title = if (isBangla) "রিসাইকেল বিন" else "Recycle Bin",
                            subtitle = if (isBangla) "মুছে ফেলা কাস্টমার ও লেনদেন পুনরুদ্ধার" else "Restore deleted items",
                            onClick = onNavigateToTrash,
                            testTag = "btn_nav_trash"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        SettingsItemRow(
                            icon = Icons.Outlined.History,
                            title = if (isBangla) "অ্যাক্টিভিটি লগ" else "Audit Logs",
                            subtitle = if (isBangla) "লেনদেন ও পরিবর্তনের ইতিহাস" else "Track app operations",
                            onClick = onNavigateToAuditLogs
                        )
                    }
                }
            }

            item {
                Text(
                    text = if (isBangla) "সম্পর্কে" else "About",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    SettingsItemRow(
                        icon = Icons.Outlined.Info,
                        title = if (isBangla) "টালি খাতা প্রো সম্পর্কে" else "About Tally Khata Pro",
                        subtitle = if (isBangla) "অফলাইন হিসাবরক্ষক" else "Offline Ledger",
                        onClick = { showAboutDialog = true }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }

    // Profile Edit Dialog
    if (showProfileDialog) {
        var bName by remember { mutableStateOf(businessName) }
        var oName by remember { mutableStateOf(ownerName) }
        var pNum by remember { mutableStateOf(phone) }
        var addr by remember { mutableStateOf(address) }

        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text(if (isBangla) "ব্যবসা প্রোফাইল পরিবর্তন" else "Edit Business Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bName,
                        onValueChange = { bName = it },
                        label = { Text(if (isBangla) "দোকানের নাম" else "Business Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = oName,
                        onValueChange = { oName = it },
                        label = { Text(if (isBangla) "মালিকের নাম" else "Owner Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pNum,
                        onValueChange = { pNum = it },
                        label = { Text(if (isBangla) "মোবাইল" else "Phone") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addr,
                        onValueChange = { addr = it },
                        label = { Text(if (isBangla) "ঠিকানা" else "Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (bName.isNotBlank()) {
                            onUpdateProfile(bName.trim(), oName.trim(), pNum.trim(), addr.trim())
                            showProfileDialog = false
                        }
                    }
                ) {
                    Text(if (isBangla) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // PIN Setup Dialog (masked input + confirmation)
    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        val pinsMatch = newPin.length == 4 && newPin == confirmPin
        val showMismatch = confirmPin.length == 4 && newPin != confirmPin

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isBangla) "৪ ডিজিটের পিন কোড সেট করুন" else "Set 4-Digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBangla) "অ্যাপ খোলার সময় এই পিন প্রয়োজন হবে:" else "This PIN will be required to open the app:")
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'9' }) newPin = it },
                        label = { Text(if (isBangla) "নতুন পিন" else "New PIN") },
                        placeholder = { Text("••••") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'9' }) confirmPin = it },
                        label = { Text(if (isBangla) "পিন নিশ্চিত করুন" else "Confirm PIN") },
                        placeholder = { Text("••••") },
                        singleLine = true,
                        isError = showMismatch,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showMismatch) {
                        Text(
                            text = if (isBangla) "পিন দুটি মেলেনি" else "PINs do not match",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinsMatch) {
                            onSetPinLock(true, newPin)
                            showPinDialog = false
                        }
                    },
                    enabled = pinsMatch
                ) {
                    Text(if (isBangla) "পিন চালু করুন" else "Enable PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Disable PIN Verification Dialog
    if (showDisablePinDialog) {
        var currentPinInput by remember { mutableStateOf("") }
        var pinErrorMsg by remember { mutableStateOf<String?>(null) }
        var isChecking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isChecking) showDisablePinDialog = false },
            title = { Text(if (isBangla) "পিন লক বন্ধ করুন" else "Disable PIN Lock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBangla) "পিন লক বন্ধ করতে আপনার বর্তমান ৪ ডিজিটের পিন দিন:" else "Enter your current 4-digit PIN to disable PIN lock:")
                    OutlinedTextField(
                        value = currentPinInput,
                        onValueChange = {
                            if (it.length <= 4 && it.all { c -> c in '0'..'9' }) {
                                currentPinInput = it
                                pinErrorMsg = null
                            }
                        },
                        placeholder = { Text("••••") },
                        singleLine = true,
                        isError = pinErrorMsg != null,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinErrorMsg?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (currentPinInput.length == 4 && !isChecking) {
                            isChecking = true
                            onVerifyPin(currentPinInput) { result ->
                                isChecking = false
                                when (result) {
                                    is PinVerificationResult.Success -> {
                                        onSetPinLock(false, "")
                                        showDisablePinDialog = false
                                    }
                                    is PinVerificationResult.Invalid -> {
                                        pinErrorMsg = if (isBangla) "ভুল পিন কোড" else "Incorrect PIN"
                                        currentPinInput = ""
                                    }
                                    is PinVerificationResult.LockedOut -> {
                                        pinErrorMsg = if (isBangla) "অতিরিক্ত ভুল চেষ্টা! কিছুক্ষণ পর চেষ্টা করুন" else "Too many attempts. Try again later."
                                        currentPinInput = ""
                                    }
                                }
                            }
                        }
                    },
                    enabled = currentPinInput.length == 4 && !isChecking
                ) {
                    Text(if (isBangla) "নিশ্চিত করুন" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isChecking) showDisablePinDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Change PIN Verification + Update Dialog
    if (showChangePinDialog) {
        var currentVerified by remember { mutableStateOf(false) }
        var currentPinInput by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var pinErrorMsg by remember { mutableStateOf<String?>(null) }
        var isChecking by remember { mutableStateOf(false) }
        val pinsMatch = newPin.length == 4 && newPin == confirmPin
        val showMismatch = confirmPin.length == 4 && newPin != confirmPin

        AlertDialog(
            onDismissRequest = { if (!isChecking) showChangePinDialog = false },
            title = {
                Text(if (isBangla) "পিন পরিবর্তন করুন" else "Change PIN")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!currentVerified) {
                        Text(
                            if (isBangla) "প্রথমে আপনার বর্তমান ৪ ডিজিটের পিন দিন:"
                            else "First enter your current 4-digit PIN:"
                        )
                        OutlinedTextField(
                            value = currentPinInput,
                            onValueChange = {
                                if (it.length <= 4 && it.all { c -> c in '0'..'9' }) {
                                    currentPinInput = it
                                    pinErrorMsg = null
                                }
                            },
                            label = { Text(if (isBangla) "বর্তমান পিন" else "Current PIN") },
                            placeholder = { Text("••••") },
                            singleLine = true,
                            isError = pinErrorMsg != null,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        pinErrorMsg?.let { err ->
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text(
                            if (isBangla) "নতুন ৪ ডিজিটের পিন সেট করুন:"
                            else "Enter your new 4-digit PIN:"
                        )
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'9' }) newPin = it },
                            label = { Text(if (isBangla) "নতুন পিন" else "New PIN") },
                            placeholder = { Text("••••") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'9' }) confirmPin = it },
                            label = { Text(if (isBangla) "নতুন পিন নিশ্চিত করুন" else "Confirm New PIN") },
                            placeholder = { Text("••••") },
                            singleLine = true,
                            isError = showMismatch,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (showMismatch) {
                            Text(
                                text = if (isBangla) "পিন দুটি মেলেনি" else "PINs do not match",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!currentVerified) {
                    Button(
                        onClick = {
                            if (currentPinInput.length == 4 && !isChecking) {
                                isChecking = true
                                onVerifyPin(currentPinInput) { result ->
                                    isChecking = false
                                    when (result) {
                                        is PinVerificationResult.Success -> {
                                            currentVerified = true
                                            pinErrorMsg = null
                                        }
                                        is PinVerificationResult.Invalid -> {
                                            pinErrorMsg = if (isBangla) "ভুল পিন কোড" else "Incorrect PIN"
                                            currentPinInput = ""
                                        }
                                        is PinVerificationResult.LockedOut -> {
                                            pinErrorMsg = if (isBangla) "অতিরিক্ত ভুল চেষ্টা! কিছুক্ষণ পর চেষ্টা করুন" else "Too many attempts. Try again later."
                                            currentPinInput = ""
                                        }
                                    }
                                }
                            }
                        },
                        enabled = currentPinInput.length == 4 && !isChecking
                    ) {
                        Text(if (isBangla) "যাচাই করুন" else "Verify")
                    }
                } else {
                    Button(
                        onClick = {
                            if (pinsMatch) {
                                onSetPinLock(true, newPin)
                                showChangePinDialog = false
                                Toast.makeText(
                                    context,
                                    if (isBangla) "পিন সফলভাবে পরিবর্তন করা হয়েছে" else "PIN changed successfully",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = pinsMatch
                    ) {
                        Text(if (isBangla) "সংরক্ষণ করুন" else "Save PIN")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isChecking) showChangePinDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Biometric Enrollment Required Dialog
    if (showBiometricEnrollDialog) {
        AlertDialog(
            onDismissRequest = { showBiometricEnrollDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = if (isBangla) "ডিভাইস লক সেট করা প্রয়োজন" else "Device Security Required",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBangla) {
                        "এই সুবিধাটি ব্যবহার করতে প্রথমে আপনার ফোনের সেটিংস থেকে ফিঙ্গারপ্রিন্ট, ফেস আনলক বা স্ক্রিন লক যুক্ত করুন।"
                    } else {
                        "To use biometric unlock, please set up a fingerprint, face unlock, or screen lock in your phone's Security settings first."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBiometricEnrollDialog = false
                        BiometricAuthHelper.openSecurityOrBiometricEnrollSettings(context)
                    }
                ) {
                    Text(if (isBangla) "সেটিংস খুলুন" else "Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBiometricEnrollDialog = false }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Biometric Unavailable Dialog
    if (showBiometricUnavailableDialog) {
        AlertDialog(
            onDismissRequest = { showBiometricUnavailableDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (isBangla) "বায়োমেট্রিক উপলব্ধ নয়" else "Biometric Unavailable",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBangla) {
                        "এই ডিভাইসে বর্তমানে ফিঙ্গারপ্রিন্ট বা বায়োমেট্রিক হার্ডওয়্যার সক্রিয় নয়।"
                    } else {
                        "Biometric authentication hardware is not available or disabled on this device."
                    }
                )
            },
            confirmButton = {
                Button(onClick = { showBiometricUnavailableDialog = false }) {
                    Text(if (isBangla) "ঠিক আছে" else "OK")
                }
            }
        )
    }

    // About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_app_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isBangla) "টালি খাতা প্রো" else "Tally Khata Pro",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) "আপনার ব্যবসার সব হিসাব, কাস্টমার ও রসিদ সম্পূর্ণ অফলাইনে আপনার ফোনেই নিরাপদে সংরক্ষিত থাকে।" else "All your ledgers, customers, and receipts are stored safely offline on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                try {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/tufaful/Tally-Khata-Pro")
                                    )
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "ব্রাউজার অ্যাপ পাওয়া যায়নি" else "No browser app available",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .testTag("about_github_link"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = if (isBangla) "গিটহাব লিংক" else "GitHub repository",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBangla) "নির্মাতা" else "Developed by",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TallyTheme.colors.mutedText
                                )
                                Text(
                                    text = "Tufaful Ambia",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "github.com/tufaful/Tally-Khata-Pro",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = TallyTheme.colors.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) {
                    Text(if (isBangla) "ঠিক আছে" else "OK")
                }
            }
        )
    }
}

@Composable
fun SettingsItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(14.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TallyTheme.colors.mutedText
            )
        }
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TallyTheme.colors.mutedText,
            modifier = Modifier.size(20.dp)
        )
    }
}
