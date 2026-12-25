package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class TallyExtendedColors(
    val credit: Color,
    val onCredit: Color,
    val creditContainer: Color,
    val creditBorder: Color,
    val onCreditContainer: Color,
    val payment: Color,
    val onPayment: Color,
    val paymentContainer: Color,
    val paymentBorder: Color,
    val onPaymentContainer: Color,
    val settled: Color,
    val settledContainer: Color,
    val settledBorder: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningBorder: Color,
    val onWarningContainer: Color,
    val mutedText: Color,
    val divider: Color,
    val isDark: Boolean
)

private val LightTallyColors = TallyExtendedColors(
    credit = CreditGreen,
    onCredit = Color.White,
    creditContainer = CreditGreenContainer,
    creditBorder = CreditGreenBorder,
    onCreditContainer = OnCreditGreenContainer,
    payment = PaymentRed,
    onPayment = Color.White,
    paymentContainer = PaymentRedContainer,
    paymentBorder = PaymentRedBorder,
    onPaymentContainer = OnPaymentRedContainer,
    settled = Slate600,
    settledContainer = Slate100,
    settledBorder = Slate200,
    warning = AmberSecondary,
    warningContainer = AmberContainer,
    warningBorder = AmberBorder,
    onWarningContainer = OnAmberContainer,
    mutedText = Slate500,
    divider = Slate200,
    isDark = false
)

private val DarkTallyColors = TallyExtendedColors(
    credit = DarkCreditGreen,
    onCredit = DarkOnCredit,
    creditContainer = DarkCreditGreenContainer,
    creditBorder = DarkCreditGreenBorder,
    onCreditContainer = DarkOnCreditGreenContainer,
    payment = DarkPaymentRed,
    onPayment = DarkOnPayment,
    paymentContainer = DarkPaymentRedContainer,
    paymentBorder = DarkPaymentRedBorder,
    onPaymentContainer = DarkOnPaymentRedContainer,
    settled = Slate300,
    settledContainer = Slate800,
    settledBorder = Slate700,
    warning = DarkAmber,
    warningContainer = DarkAmberContainer,
    warningBorder = DarkAmberBorder,
    onWarningContainer = DarkOnAmberContainer,
    mutedText = Slate400,
    divider = Slate700,
    isDark = true
)

val LocalTallyColors = staticCompositionLocalOf { LightTallyColors }

val TallyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF003731),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFF99F6E4),
    background = DarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Slate300,
    outline = Slate600,
    outlineVariant = Slate700
)

private val LightColorScheme = lightColorScheme(
    primary = SleekTeal,
    onPrimary = Color.White,
    primaryContainer = SleekTealContainer,
    onPrimaryContainer = OnSleekTealContainer,
    secondary = SleekTealLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2F1),
    onSecondaryContainer = OnSleekTealContainer,
    background = SleekBackground,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate50,
    onSurfaceVariant = Slate600,
    outline = Slate300,
    outlineVariant = Slate200
)

object TallyTheme {
    val colors: TallyExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTallyColors.current
}

@Composable
fun TallyKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val extendedColors = if (darkTheme) DarkTallyColors else LightTallyColors

    CompositionLocalProvider(LocalTallyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = TallyShapes,
            content = content
        )
    }
}
