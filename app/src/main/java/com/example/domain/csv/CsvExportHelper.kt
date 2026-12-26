package com.example.domain.csv

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

object CsvExportHelper {

    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun generateTransactionReportCsv(
        context: Context,
        khataName: String,
        customersMap: Map<Long, CustomerEntity>,
        transactions: List<TransactionEntity>,
        isBangla: Boolean = true
    ): File? {
        return try {
            val outputDir = File(context.cacheDir, "reports").apply { mkdirs() }
            cleanupOldCacheFiles(outputDir)

            val safeKhata = SecurityUtils.sanitizeFileNameToken(khataName, 20)
            val outputFile = File(outputDir, "tally_report_${safeKhata}_${System.currentTimeMillis()}.csv")
            if (!SecurityUtils.isFileInsideDirectory(outputFile, outputDir)) {
                return null
            }

            BufferedOutputStream(FileOutputStream(outputFile)).use { bos ->
                // UTF-8 BOM so Excel opens Bangla text without mojibake
                bos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

                val header = if (isBangla) {
                    "তারিখ,সময়,কাস্টমার,মোবাইল,লেনদেনের ধরন,পরিমাণ (৳),পূর্বের বাকি (৳),বর্তমান বাকি (৳),নোট\n"
                } else {
                    "Date,Time,Customer,Phone,Type,Amount (BDT),Previous Balance (BDT),New Balance (BDT),Note\n"
                }
                bos.write(header.toByteArray(Charsets.UTF_8))

                val sb = StringBuilder(256)
                for (tx in transactions) {
                    val customer = customersMap[tx.customerId]
                    val customerName = SecurityUtils.sanitizeCsvCell(
                        customer?.name ?: if (isBangla) "অজানা" else "Unknown"
                    )
                    val customerPhone = SecurityUtils.sanitizeCsvCell(customer?.phone ?: "")
                    val dateStr = SecurityUtils.sanitizeCsvCell(BanglaUtils.formatDate(tx.date, isBangla = false))
                    val timeStr = SecurityUtils.sanitizeCsvCell(BanglaUtils.formatTime(tx.date, isBangla = false))
                    val typeStr = SecurityUtils.sanitizeCsvCell(
                        if (tx.type == TransactionType.CREDIT.name) {
                            if (isBangla) "পাওনা" else "Credit"
                        } else {
                            if (isBangla) "জমা" else "Payment"
                        }
                    )
                    val cleanNote = SecurityUtils.sanitizeCsvCell(tx.note)

                    sb.setLength(0)
                    sb.append(dateStr).append(',')
                        .append(timeStr).append(',')
                        .append(customerName).append(',')
                        .append(customerPhone).append(',')
                        .append(typeStr).append(',')
                        .append(tx.amount).append(',')
                        .append(tx.previousBalance).append(',')
                        .append(tx.newBalance).append(',')
                        .append(cleanNote).append('\n')

                    bos.write(sb.toString().toByteArray(Charsets.UTF_8))
                }
                bos.flush()
            }
            outputFile
        } catch (_: Exception) {
            null
        }
    }

    fun shareCsvFile(context: Context, file: File, title: String, isBangla: Boolean = true): Boolean {
        return try {
            val reportsDir = File(context.cacheDir, "reports")
            if (!SecurityUtils.isFileInsideDirectory(file, reportsDir)) return false

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(
                    Intent.EXTRA_TEXT,
                    if (isBangla) "$title — টালি খাতা প্রো" else "$title — Tally Khata Pro"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isBangla) "রিপোর্ট শেয়ার করুন" else "Share Report"
            )
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun cleanupOldCacheFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - TEMP_FILE_MAX_AGE_MS
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) {
                f.delete()
            }
        }
    }
}
