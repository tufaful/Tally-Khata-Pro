package com.example

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.app.ActivityOptionsCompat
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.domain.storage.AttachmentStorageManager
import com.example.ui.common.rememberSafeImagePicker
import com.example.ui.theme.TallyKhataTheme
import com.example.ui.transaction.AddTransactionDialog
import com.example.ui.transaction.EditTransactionDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptPickerRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `add transaction opens studio and creates digital receipt slip without external gallery`() {
        var savedAttachmentUri: String? = null
        composeRule.setContent {
            TallyKhataTheme {
                AddTransactionDialog(
                    customers = listOf(CustomerEntity(id = 1L, khataId = 1L, name = "রহিম")),
                    language = AppLanguage.BANGLA,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, attachmentUri, _ ->
                        savedAttachmentUri = attachmentUri
                    }
                )
            }
        }

        // Open redesigned Receipt & Photo Studio
        composeRule.onNodeWithTag("btn_add_pick_attachment")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_attachment_studio_dialog").assertIsDisplayed()

        // Create and attach an in-app Digital Receipt Slip
        composeRule.onNodeWithTag("digital_slip_note_input")
            .performScrollTo()
            .performTextInput("২ কেজি চাল")
        composeRule.onNodeWithTag("btn_attach_digital_slip")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("btn_add_remove_attachment").fetchSemanticsNodes().isNotEmpty()
        }

        // Enter amount and save transaction
        composeRule.onNodeWithTag("transaction_amount_input")
            .performScrollTo()
            .performTextInput("350")
        composeRule.onNodeWithTag("save_transaction_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertNotNull("Expected digital slip URI to be saved on transaction", savedAttachmentUri)
        val uri = AttachmentStorageManager.resolveUri(savedAttachmentUri)
        assertNotNull(uri)
        val savedFile = File(uri!!.path!!)
        assertTrue("Expected rendered PNG file to exist and be non-empty", savedFile.exists() && savedFile.length() > 0L)
        AttachmentStorageManager.deleteAttachmentIfInternal(composeRule.activity, savedAttachmentUri)
    }

    @Test
    fun `gallery unavailable inside studio shows inline banner instead of crashing`() {
        val failingRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                throw ActivityNotFoundException("No gallery installed")
            }
        }
        val fakeOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = failingRegistry
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides fakeOwner) {
                TallyKhataTheme {
                    AddTransactionDialog(
                        customers = listOf(CustomerEntity(id = 1L, khataId = 1L, name = "Karim")),
                        language = AppLanguage.ENGLISH,
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_add_pick_attachment")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("attachment_source_gallery")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("attachment_unavailable_banner").assertIsDisplayed()
        assertNull("Should show inline guidance banner instead of Toast", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `rememberSafeImagePicker falls back to ACTION_PICK when PickVisualMedia and GetContent fail`() {
        val launchedIntents = mutableListOf<Intent>()
        val fakeRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                when (contract) {
                    is ActivityResultContracts.PickVisualMedia,
                    is ActivityResultContracts.GetContent -> {
                        throw ActivityNotFoundException("Disabled on OEM")
                    }
                    is ActivityResultContracts.StartActivityForResult -> {
                        launchedIntents.add(input as Intent)
                    }
                    else -> throw ActivityNotFoundException("Unsupported")
                }
            }
        }
        val fakeOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = fakeRegistry
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides fakeOwner) {
                val launch = rememberSafeImagePicker(isBangla = false) {}
                Button(onClick = launch, modifier = Modifier.testTag("test_picker_trigger")) {
                    Text("Pick")
                }
            }
        }

        composeRule.onNodeWithTag("test_picker_trigger").performClick()
        composeRule.waitForIdle()

        assertEquals(1, launchedIntents.size)
        assertEquals(Intent.ACTION_PICK, launchedIntents.first().action)
        assertEquals(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, launchedIntents.first().data)
        assertTrue(
            (launchedIntents.first().flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
        )
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `edit transaction opens attachment studio and allows switching to sketch pad`() {
        val customer = CustomerEntity(id = 1L, khataId = 1L, name = "রহিম")
        val txn = TransactionEntity(
            id = 10L,
            khataId = 1L,
            customerId = 1L,
            type = TransactionType.CREDIT.name,
            amount = 500L,
            date = System.currentTimeMillis()
        )
        composeRule.setContent {
            TallyKhataTheme {
                EditTransactionDialog(
                    transaction = txn,
                    customers = listOf(customer),
                    language = AppLanguage.ENGLISH,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("btn_pick_attachment")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("receipt_attachment_studio_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_sketch_pad")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sketch_canvas_area")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_attach_sketch")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
