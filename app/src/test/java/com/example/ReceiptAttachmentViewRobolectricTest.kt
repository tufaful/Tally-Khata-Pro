package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AppLanguage
import com.example.domain.model.ReceiptData
import com.example.domain.model.TransactionType
import com.example.domain.pdf.ReceiptPdfGenerator
import com.example.domain.storage.AttachmentDecodeResult
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.storage.DecodeErrorReason
import com.example.ui.receipt.ReceiptDialog
import com.example.ui.theme.TallyKhataTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReceiptAttachmentViewRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private fun createValidPngInAttachments(context: Context, name: String): File {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val file = File(dir, name)
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.CYAN)
        FileOutputStream(file).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
        return file
    }

    @Test
    fun decodeAttachmentBitmap_reportsAccurateSuccessAndFailureReasons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = createValidPngInAttachments(context, "txn_test_valid.png")
        val corruptFile = File(File(context.filesDir, "attachments").apply { mkdirs() }, "txn_test_corrupt.jpg").apply {
            writeText("not-a-real-image")
        }

        try {
            val ok = AttachmentStorageManager.decodeAttachmentBitmap(context, Uri.fromFile(validFile).toString(), 256)
            assertTrue("Expected valid PNG to decode cleanly, got $ok", ok is AttachmentDecodeResult.Success)
            (ok as AttachmentDecodeResult.Success).bitmap.recycle()

            // Relocated path fallback: old directory prefix, same file name inside filesDir/attachments
            val relocatedUri = "file:///data/user/999/old.pkg/files/attachments/${validFile.name}"
            val relocated = AttachmentStorageManager.decodeAttachmentBitmap(context, relocatedUri, 256)
            assertTrue("Expected relocated attachment fallback to decode cleanly, got $relocated", relocated is AttachmentDecodeResult.Success)
            (relocated as AttachmentDecodeResult.Success).bitmap.recycle()

            val missing = AttachmentStorageManager.decodeAttachmentBitmap(context, "file:///nonexistent/missing.jpg", 256)
            assertEquals(AttachmentDecodeResult.Failure(DecodeErrorReason.MISSING_FILE), missing)

            val corrupt = AttachmentStorageManager.decodeAttachmentBitmap(context, Uri.fromFile(corruptFile).toString(), 256)
            assertEquals(AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED), corrupt)

            val invalid = AttachmentStorageManager.decodeAttachmentBitmap(context, "ftp://example.com/photo.jpg", 256)
            assertEquals(AttachmentDecodeResult.Failure(DecodeErrorReason.INVALID_URI), invalid)
        } finally {
            validFile.delete()
            corruptFile.delete()
        }
    }

    @Test
    fun getShareableUri_returnsFileProviderUriForInternalAttachment() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = createValidPngInAttachments(context, "txn_test_share.png")
        try {
            val shareUri = AttachmentStorageManager.getShareableUri(context, Uri.fromFile(validFile).toString())
            assertNotNull("Expected FileProvider URI for internal attachment", shareUri)
            assertEquals("content", shareUri!!.scheme)
            assertEquals("${context.packageName}.fileprovider", shareUri.authority)
        } finally {
            validFile.delete()
        }
    }

    @Test
    fun receiptDialog_viewAttachmentOpensAndClosesPreviewDialog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = createValidPngInAttachments(context, "txn_test_receipt_preview.png")
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val activity = controller.get()

        try {
            val receipt = ReceiptData(
                receiptNo = "TK-42",
                businessName = "Test Store",
                khataName = "Main Ledger",
                customerName = "Karim",
                customerPhone = "01700000000",
                dateString = "26 Dec 2026",
                timeString = "10:00 AM",
                previousBalance = 100L,
                transactionAmount = 200L,
                transactionType = TransactionType.CREDIT,
                currentBalance = 300L,
                note = "Test note",
                category = "Goods",
                attachmentUri = Uri.fromFile(validFile).toString()
            )

            activity.setContent {
                TallyKhataTheme {
                    ReceiptDialog(
                        receipt = receipt,
                        language = AppLanguage.ENGLISH,
                        onDismiss = {}
                    )
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("btn_receipt_view_attachment")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("attachment_preview_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("btn_preview_open_external").assertIsDisplayed()

            composeTestRule.onNodeWithTag("btn_preview_close").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("attachment_preview_dialog").assertDoesNotExist()
        } finally {
            controller.pause().stop().destroy()
            validFile.delete()
        }
    }

    @Test
    fun receiptPdfGenerator_createsValidPdfWithAttachment() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validFile = createValidPngInAttachments(context, "txn_test_pdf_attach.png")
        var generatedWithAttach: File? = null
        var generatedWithoutAttach: File? = null
        try {
            val baseReceipt = ReceiptData(
                receiptNo = "TK-99",
                businessName = "Test Store",
                khataName = "Main",
                customerName = "Rahim",
                customerPhone = "01711111111",
                dateString = "26 Dec 2026",
                timeString = "10:30 AM",
                previousBalance = 0L,
                transactionAmount = 500L,
                transactionType = TransactionType.CREDIT,
                currentBalance = 500L,
                note = "Sale",
                category = "Goods",
                attachmentUri = Uri.fromFile(validFile).toString()
            )

            val probePdf = android.graphics.pdf.PdfDocument()
            val probeOk = try {
                val p = probePdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(400, 600, 1).create())
                probePdf.finishPage(p)
                val out = java.io.ByteArrayOutputStream()
                probePdf.writeTo(out)
                out.size() > 0
            } catch (_: Throwable) {
                false
            } finally {
                probePdf.close()
            }

            if (probeOk) {
                generatedWithAttach = ReceiptPdfGenerator.generateReceiptPdf(context, baseReceipt, isBangla = false)
                assertNotNull("Expected PDF with attachment to be generated", generatedWithAttach)
                assertTrue(generatedWithAttach!!.exists() && generatedWithAttach.length() > 0L)
                ParcelFileDescriptor.open(generatedWithAttach, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        assertEquals("PDF with attached photo should contain 2 pages", 2, renderer.pageCount)
                    }
                }

                generatedWithoutAttach = ReceiptPdfGenerator.generateReceiptPdf(
                    context,
                    baseReceipt.copy(attachmentUri = null),
                    isBangla = false
                )
                assertNotNull("Expected PDF without attachment to be generated", generatedWithoutAttach)
                assertTrue(generatedWithoutAttach!!.exists() && generatedWithoutAttach.length() > 0L)
                ParcelFileDescriptor.open(generatedWithoutAttach, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        assertEquals("PDF without attached photo should contain 1 page", 1, renderer.pageCount)
                    }
                }
            } else {
                // In JVM Robolectric without native libpdf, PdfDocument cannot write PDF bytes;
                // verify our attachment bitmap still decodes cleanly for Page 2 embedding.
                val decodeResult = AttachmentStorageManager.decodeAttachmentBitmap(
                    context = context,
                    uriString = baseReceipt.attachmentUri,
                    maxDimensionPx = 1200
                )
                assertTrue("Expected attachment bitmap to decode cleanly for PDF Page 2", decodeResult is AttachmentDecodeResult.Success)
                (decodeResult as AttachmentDecodeResult.Success).bitmap.recycle()
            }
        } finally {
            validFile.delete()
            generatedWithAttach?.delete()
            generatedWithoutAttach?.delete()
        }
    }
}
