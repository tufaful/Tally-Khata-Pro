package com.example.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.preferences.PinVerificationResult
import com.example.domain.model.AppLanguage
import com.example.domain.utils.BanglaUtils
import kotlinx.coroutines.delay

@Composable
fun PinLockScreen(
    lockoutUntilMs: Long,
    language: AppLanguage,
    biometricEnabled: Boolean = false,
    onVerifyPin: (pin: String, onResult: (PinVerificationResult) -> Unit) -> Unit,
    onBiometricSuccess: () -> Unit = {},
    onSuccess: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var remainingAttempts by remember { mutableStateOf<Int?>(null) }
    var activeLockoutUntil by remember(lockoutUntilMs) { mutableLongStateOf(lockoutUntilMs) }
    var remainingLockSeconds by remember { mutableLongStateOf(0L) }

    val isBangla = language == AppLanguage.BANGLA
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val fragmentActivity = remember(context) { context.findFragmentActivity() }

    var biometricAvailability by remember(context) {
        mutableStateOf(BiometricAuthHelper.checkAvailability(context))
    }
    var isBiometricPromptOpen by remember { mutableStateOf(false) }
    var hasAutoPrompted by remember { mutableStateOf(false) }
    var biometricInfoMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricAvailability = BiometricAuthHelper.checkAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val canUseBiometric = biometricEnabled &&
        biometricAvailability == BiometricAvailability.AVAILABLE &&
        fragmentActivity != null

    fun triggerBiometricPrompt() {
        val activity = fragmentActivity ?: return
        if (isBiometricPromptOpen) return
        isBiometricPromptOpen = true
        biometricInfoMessage = null
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = if (isBangla) "টালি খাতা প্রো আনলক করুন" else "Unlock Tally Khata Pro",
            subtitle = if (isBangla) {
                "ফিঙ্গারপ্রিন্ট, ফেস আনলক বা ডিভাইস লক ব্যবহার করুন"
            } else {
                "Use your fingerprint, face, or device screen lock"
            },
            onSuccess = {
                isBiometricPromptOpen = false
                enteredPin = ""
                isError = false
                remainingAttempts = null
                onBiometricSuccess()
            },
            onError = { isUserCancel, message ->
                isBiometricPromptOpen = false
                if (!isUserCancel && message.isNotBlank()) {
                    biometricInfoMessage = message
                }
            }
        )
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric && !hasAutoPrompted) {
            hasAutoPrompted = true
            delay(180L)
            triggerBiometricPrompt()
        }
    }

    LaunchedEffect(activeLockoutUntil) {
        while (true) {
            val remainingMs = activeLockoutUntil - System.currentTimeMillis()
            if (remainingMs <= 0L) {
                remainingLockSeconds = 0L
                break
            }
            remainingLockSeconds = (remainingMs + 999L) / 1000L
            delay(500L)
        }
    }

    val isLockedOut = remainingLockSeconds > 0L
    val keypadEnabled = !isLockedOut && !isVerifying

    val statusText = when {
        isLockedOut -> {
            val secStr = if (isBangla) BanglaUtils.toBanglaDigits(remainingLockSeconds) else remainingLockSeconds.toString()
            if (isBangla) "অতিরিক্ত ভুল চেষ্টা! $secStr সেকেন্ড পর আবার চেষ্টা করুন"
            else "Too many failed attempts. Try again in ${secStr}s"
        }
        isError -> {
            val rem = remainingAttempts
            if (rem != null && rem > 0) {
                val remStr = if (isBangla) BanglaUtils.toBanglaDigits(rem.toLong()) else rem.toString()
                if (isBangla) "ভুল পিন! আর $remStr বার চেষ্টা করতে পারবেন"
                else "Incorrect PIN! $remStr attempts remaining"
            } else {
                if (isBangla) "ভুল পিন! আবার চেষ্টা করুন" else "Incorrect PIN! Try again"
            }
        }
        !biometricInfoMessage.isNullOrBlank() -> biometricInfoMessage!!
        else -> {
            if (isBangla) "আপনার ৪ ডিজিটের পিন কোড দিন" else "Enter your 4-digit PIN"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // App Lock Icon
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = if (isBangla) "পিন লক" else "PIN Lock",
                tint = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = if (isBangla) "টালি খাতা প্রো সুরক্ষিত" else "Tally Khata Pro Locked",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = statusText,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            color = if (isError || isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(30.dp))

        // 4 Pin Dots Indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until 4) {
                val isFilled = i < enteredPin.length
                val accentColor = if (isError || isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (isFilled) accentColor else Color.Transparent)
                        .border(2.dp, accentColor, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Numeric Keypad Grid
        val keys = remember {
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )
        }

        Column(
            modifier = Modifier.alpha(if (keypadEnabled) 1f else 0.45f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            keys.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { key ->
                        if (key.isEmpty()) {
                            Box(modifier = Modifier.size(68.dp))
                        } else if (key == "DEL") {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = keypadEnabled) {
                                        if (enteredPin.isNotEmpty()) {
                                            enteredPin = enteredPin.dropLast(1)
                                            isError = false
                                        }
                                    }
                                    .testTag("pin_key_del"),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = if (isBangla) "মুছুন" else "Delete",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = keypadEnabled) {
                                        if (enteredPin.length < 4) {
                                            val newPin = enteredPin + key
                                            enteredPin = newPin
                                            isError = false
                                            if (newPin.length == 4) {
                                                isVerifying = true
                                                onVerifyPin(newPin) { result ->
                                                    isVerifying = false
                                                    when (result) {
                                                        is PinVerificationResult.Success -> {
                                                            enteredPin = ""
                                                            isError = false
                                                            remainingAttempts = null
                                                            onSuccess()
                                                        }
                                                        is PinVerificationResult.Invalid -> {
                                                            isError = true
                                                            remainingAttempts = result.remainingAttempts
                                                            enteredPin = ""
                                                        }
                                                        is PinVerificationResult.LockedOut -> {
                                                            isError = true
                                                            activeLockoutUntil = result.lockoutUntilMs
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("pin_key_$key"),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isBangla) BanglaUtils.toBanglaDigits(key) else key,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canUseBiometric) {
            Spacer(modifier = Modifier.height(26.dp))
            FilledTonalButton(
                onClick = { triggerBiometricPrompt() },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pin_biometric_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBangla) "ফিঙ্গারপ্রিন্ট / বায়োমেট্রিক দিয়ে খুলুন" else "Unlock with Biometric",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
