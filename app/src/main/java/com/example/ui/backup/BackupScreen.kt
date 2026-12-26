package com.example.ui.backup

import android.net.Uri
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
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entities.BackupEntity
import com.example.domain.backup.BackupPreviewInfo
import com.example.domain.backup.LocalBackupManager
import com.example.domain.model.AppLanguage
import com.example.domain.model.AutoBackupSchedule
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.EmptyStateView
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    backups: List<BackupEntity>,
    autoBackupSchedule: AutoBackupSchedule,
    lastAutoBackupAt: Long = 0L,
    language: AppLanguage,
    onBackClick: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (file: File, merge: Boolean) -> Unit,
    onImportBackup: (uri: Uri, onPreview: (BackupPreviewInfo) -> Unit, onError: () -> Unit) -> Unit = { _, _, _ -> },
    onDeleteBackup: (BackupEntity) -> Unit,
    onSetAutoBackup: (AutoBackupSchedule) -> Unit,
    onRefreshBackups: () -> Unit = {},
    onBeforeExternalLaunch: () -> Unit = {},
    onExternalLaunchAborted: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBangla = language == AppLanguage.BANGLA
    val colors = TallyTheme.colors

    LaunchedEffect(Unit) {
        onRefreshBackups()
    }

    var previewBackupInfo by remember { mutableStateOf<BackupPreviewInfo?>(null) }
    var backupToDelete by remember { mutableStateOf<BackupEntity?>(null) }
    var isInspectingBackup by remember { mutableStateOf(false) }
    var isBackupTriggerBusy by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportBackup(
                uri,
                { preview -> previewBackupInfo = preview },
                {
                    Toast.makeText(
                        context,
                        if (isBangla) "অবৈধ বা ক্ষতিগ্রস্ত ব্যাকআপ ফাইল" else "Invalid or corrupted backup file",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        if (isBangla) "ব্যাকআপ ও রিস্টোর" else "Backup & Restore",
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Backup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isBangla) "নিরাপদ অফলাইন ব্যাকআপ" else "Safe Offline Backup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isBangla) {
                                "আপনার সমস্ত খাতা, কাস্টমার এবং লেনদেনের পূর্ণাঙ্গ কপি ডিভাইসের 'Documents/TallyKhata' ফোল্ডারে সংরক্ষিত থাকবে।"
                            } else {
                                "Store a full snapshot of your ledgers, customers, and transactions safely in 'Documents/TallyKhata'."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (isBackupTriggerBusy) return@Button
                                    isBackupTriggerBusy = true
                                    onCreateBackup()
                                    scope.launch {
                                        kotlinx.coroutines.delay(800L)
                                        isBackupTriggerBusy = false
                                    }
                                },
                                enabled = !isBackupTriggerBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("create_backup_button")
                            ) {
                                Icon(Icons.Outlined.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBangla) "ব্যাকআপ নিন" else "Backup Now", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    onBeforeExternalLaunch()
                                    try {
                                        importLauncher.launch(arrayOf("application/json", "*/*"))
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        onExternalLaunchAborted()
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "ফাইল বাছাই করার কোনো অ্যাপ পাওয়া যায়নি"
                                            else "No file picker app available",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (_: SecurityException) {
                                        onExternalLaunchAborted()
                                        Toast.makeText(
                                            context,
                                            if (isBangla) "ফাইল খোলার অনুমতি নেই"
                                            else "Permission denied while opening file picker",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_backup_button")
                            ) {
                                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBangla) "ইমপোর্ট" else "Import")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isBangla) "অটো ব্যাকআপ সময়সূচী" else "Auto Backup Schedule",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AutoBackupSchedule.entries.forEach { sched ->
                                val isSelected = sched == autoBackupSchedule
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clickable { onSetAutoBackup(sched) }
                                ) {
                                    Text(
                                        text = if (isBangla) sched.banglaLabel else sched.englishLabel,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (autoBackupSchedule != AutoBackupSchedule.OFF) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (lastAutoBackupAt > 0L) {
                                    val dt = BanglaUtils.formatDateTime(lastAutoBackupAt, isBangla)
                                    if (isBangla) "সর্বশেষ অটো ব্যাকআপ: $dt" else "Last auto backup: $dt"
                                } else {
                                    if (isBangla) "ব্যাকগ্রাউন্ড অটো ব্যাকআপ চালু আছে" else "Background auto backup is scheduled"
                                },
                                fontSize = 11.sp,
                                color = colors.mutedText
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isBangla) {
                        "সংরক্ষিত ব্যাকআপ ফাইল (${BanglaUtils.toBanglaDigits(backups.size.toLong())})"
                    } else {
                        "Backup Records (${backups.size})"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (backups.isEmpty()) {
                item {
                    EmptyStateView(
                        title = if (isBangla) "কোনো ব্যাকআপ ফাইল নেই" else "No backup files yet",
                        subtitle = if (isBangla) {
                            "উপরে 'ব্যাকআপ নিন' বাটনে ট্যাপ করে ব্যাকআপ তৈরি করুন"
                        } else {
                            "Tap 'Backup Now' above to generate a backup"
                        },
                        icon = Icons.Outlined.Backup
                    )
                }
            } else {
                items(backups, key = { it.id }) { record ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Text(
                                text = record.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val sizeStr = BanglaUtils.formatFileSize(record.sizeBytes, isBangla)
                            val dateStr = BanglaUtils.formatDateTime(record.createdAt, isBangla)
                            Text(
                                text = if (isBangla) "তারিখ: $dateStr • সাইজ: $sizeStr" else "Date: $dateStr • Size: $sizeStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                            Text(
                                text = if (isBangla) {
                                    "${BanglaUtils.toBanglaDigits(record.customerCount.toLong())} কাস্টমার • ${BanglaUtils.toBanglaDigits(record.transactionCount.toLong())} লেনদেন"
                                } else {
                                    "${record.customerCount} customers • ${record.transactionCount} transactions"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (isInspectingBackup) return@OutlinedButton
                                        isInspectingBackup = true
                                        val file = File(record.filePath)
                                        scope.launch {
                                            val preview = LocalBackupManager.inspectBackupFile(context, file)
                                            isInspectingBackup = false
                                            if (preview != null) {
                                                previewBackupInfo = preview
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "ব্যাকআপ ফাইলটি পড়া যায়নি বা ক্ষতিগ্রস্ত" else "Backup file is unreadable or corrupted",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    enabled = !isInspectingBackup,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("restore_btn_${record.id}")
                                ) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isBangla) "রিস্টোর" else "Restore", fontSize = 12.sp)
                                }

                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val shared = LocalBackupManager.shareBackupFile(
                                                context,
                                                File(record.filePath),
                                                isBangla
                                            )
                                            if (!shared) {
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "ফাইল শেয়ার করা যায়নি" else "Could not share backup file",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Outlined.Share,
                                        contentDescription = if (isBangla) "শেয়ার করুন" else "Share",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(onClick = { backupToDelete = record }) {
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
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    backupToDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { backupToDelete = null },
            title = { Text(if (isBangla) "ব্যাকআপ ফাইল ডিলিট করবেন?" else "Delete Backup File?") },
            text = {
                Text(
                    text = if (isBangla) {
                        "ফাইল: ${record.fileName}\n\nএই ব্যাকআপ ফাইলটি 'Documents/TallyKhata' ফোল্ডার থেকে স্থায়ীভাবে মুছে যাবে।"
                    } else {
                        "File: ${record.fileName}\n\nThis backup file will be permanently removed from 'Documents/TallyKhata'."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBackup(record)
                        backupToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isBangla) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { backupToDelete = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }

    previewBackupInfo?.let { preview ->
        AlertDialog(
            onDismissRequest = { previewBackupInfo = null },
            title = { Text(if (isBangla) "ব্যাকআপ রিস্টোর" else "Restore Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBangla) "ব্যাকআপ ফাইলের বিবরণ:" else "Backup Details:",
                        fontWeight = FontWeight.Bold
                    )
                    val kText = if (isBangla) BanglaUtils.toBanglaDigits(preview.khataCount.toLong()) else preview.khataCount.toString()
                    val cText = if (isBangla) BanglaUtils.toBanglaDigits(preview.customerCount.toLong()) else preview.customerCount.toString()
                    val tText = if (isBangla) BanglaUtils.toBanglaDigits(preview.transactionCount.toLong()) else preview.transactionCount.toString()
                    val localizedDate = if (preview.timestampMs > 0L) {
                        BanglaUtils.formatDateTime(preview.timestampMs, isBangla)
                    } else {
                        if (isBangla) BanglaUtils.toBanglaDigits(preview.dateString) else preview.dateString
                    }
                    Text(
                        text = if (isBangla) "• তারিখ: $localizedDate" else "• Date: $localizedDate",
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (isBangla) "• খাতা: $kText" else "• Ledgers: $kText",
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (isBangla) "• কাস্টমার: $cText" else "• Customers: $cText",
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (isBangla) "• লেনদেন: $tText" else "• Transactions: $tText",
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isBangla) {
                            "সম্পূর্ণ রিস্টোর বর্তমান ডেটা প্রতিস্থাপন করবে। মার্জ রিস্টোর বর্তমান ডেটার সাথে যুক্ত করবে।"
                        } else {
                            "Full Restore replaces current data. Merge Restore combines with existing records."
                        },
                        fontSize = 12.sp,
                        color = colors.mutedText
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onRestoreBackup(preview.file, false)
                            previewBackupInfo = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isBangla) "সম্পূর্ণ রিস্টোর" else "Full Restore")
                    }
                    OutlinedButton(
                        onClick = {
                            onRestoreBackup(preview.file, true)
                            previewBackupInfo = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isBangla) "মার্জ রিস্টোর" else "Merge Restore")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewBackupInfo = null }) {
                    Text(if (isBangla) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
