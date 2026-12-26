package com.example

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.domain.storage.AttachmentStorageManager
import com.example.ui.theme.TallyKhataTheme
import com.example.ui.transaction.AddTransactionDialog
import com.example.ui.transaction.EditTransactionDialog
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptPickerRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val sampleCustomer = CustomerEntity(
        id = 1L,
        khataId = 1L,
        name = "Rahim Store",
        phone = "01700000000"
    )

    private val sampleTransaction = TransactionEntity(
        id = 10L,
        khataId = 1L,
        customerId = 1L,
        type = TransactionType.CREDIT.name,
        amount = 500L
    )

    @Test
    fun mainActivity_extendsFragmentActivity() {
        assertTrue(FragmentActivity::class.java.isAssignableFrom(MainActivity::class.java))
    }

    @Test
    fun addTransactionDialog_pickAttachment_launchesOnFragmentActivityWithout16BitCrash() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val activity = controller.get()
        var beforeLaunchCalled = false
        var abortedCalled = false

        activity.setContent {
            TallyKhataTheme {
                AddTransactionDialog(
                    initialType = TransactionType.CREDIT,
                    initialCustomerId = sampleCustomer.id,
                    customers = listOf(sampleCustomer),
                    language = AppLanguage.ENGLISH,
                    onDismiss = {},
                    onBeforeExternalLaunch = { beforeLaunchCalled = true },
                    onExternalLaunchAborted = { abortedCalled = true },
                    onSave = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_add_pick_attachment")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue("onBeforeExternalLaunch should fire before starting picker", beforeLaunchCalled)
        assertFalse("Picker launch should succeed without aborting", abortedCalled)

        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("Expected an image picker intent to be launched", started)
        assertTrue(
            "ActivityResultRegistry uses upper-16-bit request codes (>= 0x00010000); " +
                "FragmentActivity must accept them (fragment >= 1.3.0). Got: ${started.requestCode}",
            started.requestCode >= 0x00010000
        )
        val validAction = started.intent.action in setOf(
            MediaStore.ACTION_PICK_IMAGES,
            "androidx.activity.result.contract.action.PICK_IMAGES",
            Intent.ACTION_GET_CONTENT,
            Intent.ACTION_OPEN_DOCUMENT,
            Intent.ACTION_PICK
        )
        assertTrue("Unexpected picker action: ${started.intent.action}", validAction)

        controller.pause().stop().destroy()
    }

    @Test
    fun editTransactionDialog_pickAttachment_launchesOnFragmentActivityWithout16BitCrash() {
        val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
        val activity = controller.get()
        var beforeLaunchCalled = false

        activity.setContent {
            TallyKhataTheme {
                EditTransactionDialog(
                    transaction = sampleTransaction,
                    customers = listOf(sampleCustomer),
                    language = AppLanguage.BANGLA,
                    onDismiss = {},
                    onBeforeExternalLaunch = { beforeLaunchCalled = true },
                    onSave = { _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_pick_attachment")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(beforeLaunchCalled)
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("Expected an image picker intent from EditTransactionDialog", started)
        assertTrue(
            "FragmentActivity must accept upper-16-bit requestCode; got ${started.requestCode}",
            started.requestCode >= 0x00010000
        )

        controller.pause().stop().destroy()
    }

    @Test
    fun copyAttachmentToInternalStorage_copiesValidFileAndRejectsEmptyFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempValid = File(context.cacheDir, "valid_receipt.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4))
        }
        val tempEmpty = File(context.cacheDir, "empty_receipt.jpg").apply {
            writeBytes(ByteArray(0))
        }

        try {
            val saved = AttachmentStorageManager.copyAttachmentToInternalStorage(context, Uri.fromFile(tempValid))
            assertNotNull("Valid file URI should copy cleanly", saved)
            val savedFile = File(Uri.parse(saved).path!!)
            assertTrue("Copied file should exist in internal storage", savedFile.exists())
            assertEquals(tempValid.length(), savedFile.length())

            AttachmentStorageManager.deleteAttachmentIfInternal(context, saved)
            assertFalse("deleteAttachmentIfInternal should clean up copied file", savedFile.exists())

            val emptyResult = AttachmentStorageManager.copyAttachmentToInternalStorage(context, Uri.fromFile(tempEmpty))
            assertNull("Empty file should be rejected and cleaned up", emptyResult)
        } finally {
            tempValid.delete()
            tempEmpty.delete()
        }
    }
}
